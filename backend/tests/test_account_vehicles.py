"""
Test xe theo tài khoản và migration 005, chạy trên PostgreSQL thật nhưng trong một schema
tạm (tạo trước, xoá sau mỗi test), không đụng tới dữ liệu ở schema public.

    cd backend
    python -m unittest discover -s tests -t .
"""

import contextlib
import io
import unittest
import uuid
from datetime import datetime, timedelta, timezone

from fastapi import HTTPException
from sqlalchemy import create_engine, inspect, text
from sqlalchemy.orm import Session

from app import main as api
from app import migrate
from app.auth import hash_password
from app.database import DATABASE_URL, Base, engine
from app.models import Trip, User, Vehicle, WarningEvent
from app.schemas import AccountDelete, TripCreate, TripEnd, TripResponse, VehicleWrite, WarningCreate

NOW = datetime(2026, 12, 1, 8, 0, tzinfo=timezone.utc)


class SchemaTestCase(unittest.TestCase):

    def setUp(self):
        self.schema = f"test_{uuid.uuid4().hex[:12]}"

        with engine.begin() as connection:
            connection.exec_driver_sql(f"CREATE SCHEMA {self.schema}")

        self.engine = create_engine(
            DATABASE_URL,
            connect_args={"options": f"-csearch_path={self.schema}"}
        )

        self.addCleanup(self._drop_schema)

    def _drop_schema(self):
        self.engine.dispose()

        with engine.begin() as connection:
            connection.exec_driver_sql(f"DROP SCHEMA {self.schema} CASCADE")

    def migrate(self, files=None):
        with contextlib.redirect_stdout(io.StringIO()):
            with self.engine.begin() as connection:
                migrate.run(connection, files)


class VehicleApiTest(SchemaTestCase):

    def setUp(self):
        super().setUp()
        self.migrate()

        self.db = Session(self.engine)
        self.addCleanup(self.db.close)

        self.an = self.add_user("an@example.com")
        self.binh = self.add_user("binh@example.com")

    def add_user(self, email):
        user = User(email=email, password_hash=hash_password("matkhau"), full_name=email)
        self.db.add(user)
        self.db.commit()
        return user

    def save(self, user, vehicle_id, name="Vios", **fields):
        return api.save_vehicle(
            VehicleWrite(name=name, bumper_offset_m=1.8, **fields), vehicle_id, user, self.db
        )

    def add_trip(self, user, vehicle_id):
        trip = api.create_trip(
            TripCreate(started_at=NOW, vehicle_id=vehicle_id), user, self.db
        )
        api.create_warning(
            trip.id, WarningCreate(warning_type="COLLISION", severity="DANGER"), user, self.db
        )
        return trip.id

    def assert_status(self, status, function, *args):
        with self.assertRaises(HTTPException) as caught:
            function(*args)
        self.assertEqual(status, caught.exception.status_code)

    def test_same_name_for_two_users_is_kept_apart(self):
        self.save(self.an, "xe-an")
        self.save(self.binh, "xe-binh")
        trip_id = self.add_trip(self.an, "xe-an")

        self.assertEqual(["xe-an"], [v.id for v in api.get_vehicles(self.an, self.db)])
        self.assertEqual(["xe-binh"], [v.id for v in api.get_vehicles(self.binh, self.db)])
        self.assertEqual([trip_id], [t.id for t in api.get_trips(None, self.an, self.db)])
        self.assertEqual([], api.get_trips(None, self.binh, self.db))
        self.assertEqual(1, api.get_warning_stats(None, self.an, self.db).total_warnings)
        self.assertEqual(0, api.get_warning_stats(None, self.binh, self.db).total_trips)

    def test_same_name_twice_for_one_user_is_rejected(self):
        self.save(self.an, "xe-1")

        self.assert_status(409, self.save, self.an, "xe-2")
        self.assertEqual(["xe-1"], [v.id for v in api.get_vehicles(self.an, self.db)])

    def test_saving_again_overwrites_calibration(self):
        self.save(self.an, "xe-1", horizon_offset_px=12.5, horizon_landscape=True,
                  camera_height_m=1.3, calibrated_device_id="may-a")
        self.save(self.an, "xe-1", name="Vios trắng")

        vehicle = self.db.get(Vehicle, "xe-1")
        self.assertEqual("Vios trắng", vehicle.name)
        self.assertIsNone(vehicle.horizon_offset_px)
        self.assertIsNone(vehicle.calibrated_device_id)

    def test_vehicle_and_trip_of_another_user_are_not_accessible(self):
        self.save(self.an, "xe-an")
        trip_id = self.add_trip(self.an, "xe-an")

        self.assert_status(403, self.save, self.binh, "xe-an")
        self.assert_status(404, api.delete_vehicle, "xe-an", self.binh, self.db)
        self.assert_status(404, api.create_trip,
                           TripCreate(started_at=NOW, vehicle_id="xe-an"), self.binh, self.db)
        self.assert_status(404, api.get_trip_detail, trip_id, self.binh, self.db)
        self.assert_status(404, api.end_trip, trip_id,
                           TripEnd(ended_at=NOW + timedelta(hours=1)), self.binh, self.db)
        self.assertEqual("Vios", self.db.get(Vehicle, "xe-an").name)

    def test_average_speed_is_computed_not_stored(self):
        self.save(self.an, "xe-an")
        trip = api.create_trip(
            TripCreate(started_at=NOW, vehicle_id="xe-an"), self.an, self.db)
        self.assertIsNone(TripResponse.model_validate(trip).average_speed_kmh)

        # App cũ vẫn gửi average_speed_kmh: bỏ qua, không báo lỗi
        end = TripEnd.model_validate({
            "ended_at": NOW + timedelta(minutes=30),
            "distance_km": 20,
            "average_speed_kmh": 99,
            "max_speed_kmh": 60
        })
        api.end_trip(trip.id, end, self.an, self.db)

        self.assertEqual(40.0, TripResponse.model_validate(trip).average_speed_kmh)
        self.assertEqual(
            40.0, api.get_trip_detail(trip.id, self.an, self.db).average_speed_kmh)

        columns = {c["name"] for c in inspect(self.engine).get_columns("trips", schema=self.schema)}
        self.assertNotIn("average_speed_kmh", columns)

    def test_average_speed_is_empty_without_distance_or_duration(self):
        hour = timedelta(hours=1)
        self.assertIsNone(Trip(started_at=NOW, ended_at=NOW + hour).average_speed_kmh)
        self.assertIsNone(
            Trip(started_at=NOW, ended_at=NOW + hour, distance_km=0).average_speed_kmh)
        self.assertIsNone(Trip(started_at=NOW, ended_at=NOW, distance_km=5).average_speed_kmh)

    def test_coordinates_are_saved_and_survive_rerunning_migrations(self):
        self.save(self.an, "xe-an")
        trip = api.create_trip(
            TripCreate(started_at=NOW, vehicle_id="xe-an",
                       start_latitude=21.0, start_longitude=105.8), self.an, self.db)
        api.create_warning(
            trip.id, WarningCreate(warning_type="COLLISION", severity="DANGER",
                                   latitude=21.1, longitude=105.7), self.an, self.db)
        api.end_trip(
            trip.id, TripEnd(ended_at=NOW + timedelta(hours=1),
                             end_latitude=21.2, end_longitude=105.6), self.an, self.db)
        trip_id = trip.id
        self.db.commit()

        # app.migrate chạy lại mọi file mỗi lần, không được xoá toạ độ
        self.migrate()
        self.db.expire_all()

        saved = api.get_trip_detail(trip_id, self.an, self.db)
        self.assertEqual(
            (21.0, 105.8, 21.2, 105.6),
            (saved.start_latitude, saved.start_longitude, saved.end_latitude, saved.end_longitude))

        warning = self.db.query(WarningEvent).filter_by(trip_id=trip_id).one()
        self.assertEqual((21.1, 105.7), (warning.latitude, warning.longitude))

    def test_deleting_vehicle_deletes_only_its_history(self):
        self.save(self.an, "xe-1")
        self.save(self.an, "xe-2", name="Xe công ty")
        self.add_trip(self.an, "xe-1")
        kept = self.add_trip(self.an, "xe-2")

        api.delete_vehicle("xe-1", self.an, self.db)

        self.assertEqual([kept], [t.id for t in self.db.query(Trip)])
        self.assertEqual([kept], [w.trip_id for w in self.db.query(WarningEvent)])

    def test_trip_shows_current_vehicle_name(self):
        self.save(self.an, "xe-1")
        trip_id = self.add_trip(self.an, "xe-1")
        self.save(self.an, "xe-1", name="Tên mới")

        self.assertEqual("Tên mới", api.get_trip_detail(trip_id, self.an, self.db).vehicle_name)

    def test_deleting_account_deletes_vehicles_and_trips(self):
        self.save(self.an, "xe-an")
        self.save(self.binh, "xe-binh")
        self.add_trip(self.an, "xe-an")
        self.add_trip(self.binh, "xe-binh")

        api.delete_me(AccountDelete(password="matkhau"), self.an, self.db)

        self.assertEqual(["xe-binh"], [v.id for v in self.db.query(Vehicle)])
        self.assertEqual(["xe-binh"], [t.vehicle_id for t in self.db.query(Trip)])


class MigrationTest(SchemaTestCase):

    def test_empty_database_matches_models(self):
        self.migrate()
        self.assert_matches_models()

    def test_old_data_moves_to_vehicles_and_rerun_keeps_it(self):
        old_files = [
            path for path in sorted(migrate.SQL_DIR.glob("*.sql")) if path.name < "005"
        ]
        self.migrate(old_files)

        with self.engine.begin() as connection:
            for email in ("a@x.vn", "b@x.vn"):
                connection.execute(
                    text("INSERT INTO users (email, password_hash, full_name) "
                         "VALUES (:email, 'x', 'x')"),
                    {"email": email}
                )

            # (tài khoản, mã xe, tên xe)
            for user_id, vehicle_id, name in [
                (1, "v1", "Vios"),
                (1, "v2", "Vios"),
                (1, None, None),
                (2, "v1", "Vios"),
                (None, "v9", "Không chủ"),
            ]:
                connection.execute(
                    text("INSERT INTO trips (user_id, vehicle_id, vehicle_name, started_at) "
                         "VALUES (:user_id, :vehicle_id, :name, now())"),
                    {"user_id": user_id, "vehicle_id": vehicle_id, "name": name}
                )

            connection.exec_driver_sql(
                "INSERT INTO warning_events (trip_id, warning_type, severity, occurred_at) "
                "SELECT id, 'COLLISION', 'DANGER', now() FROM trips"
            )

        self.migrate()
        first = self.trips_by_owner()

        # Chạy lại mọi file (001, 003 thêm lại cột cũ) không được làm mất hành trình
        self.migrate()

        self.assertEqual(first, self.trips_by_owner())
        self.assertEqual([1, 1, 1, 2], [user_id for _, user_id, _ in first])
        self.assertEqual("v1", first[0][2])
        self.assertNotEqual("v1", first[3][2])
        self.assert_matches_models()

        with self.engine.connect() as connection:
            self.assertEqual(
                4, connection.scalar(text("SELECT count(*) FROM warning_events"))
            )

    def trips_by_owner(self):
        with self.engine.connect() as connection:
            return [
                tuple(row) for row in connection.execute(text(
                    "SELECT t.id, v.user_id, t.vehicle_id FROM trips t "
                    "JOIN vehicles v ON v.id = t.vehicle_id ORDER BY t.id"
                ))
            ]

    def assert_matches_models(self):
        inspector = inspect(self.engine)

        for table in Base.metadata.sorted_tables:
            self.assertEqual(
                {column.name: column.nullable for column in table.columns},
                {c["name"]: c["nullable"] for c in inspector.get_columns(table.name)},
                table.name
            )


if __name__ == "__main__":
    unittest.main()
