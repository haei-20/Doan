from datetime import datetime

from sqlalchemy import (
    BigInteger,
    Boolean,
    DateTime,
    Float,
    ForeignKey,
    Integer,
    Numeric,
    String,
    Text,
)
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.orm import Mapped, mapped_column

from app.database import Base


class User(Base):
    __tablename__ = "users"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    # Email dùng để đăng nhập và khôi phục mật khẩu, luôn lưu chữ thường
    email: Mapped[str] = mapped_column(
        String(255),
        nullable=False,
        unique=True
    )

    password_hash: Mapped[str] = mapped_column(
        String(255),
        nullable=False
    )

    full_name: Mapped[str] = mapped_column(
        String(100),
        nullable=False
    )

    is_active: Mapped[bool] = mapped_column(
        Boolean,
        nullable=False,
        default=True
    )

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )


class AuthToken(Base):
    __tablename__ = "auth_tokens"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    user_id: Mapped[int] = mapped_column(
        BigInteger,
        ForeignKey(
            "users.id",
            ondelete="CASCADE"
        ),
        nullable=False
    )

    # SHA-256 của token, không lưu token gốc
    token_hash: Mapped[str] = mapped_column(
        String(64),
        nullable=False,
        unique=True
    )

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

    expires_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )


class PasswordResetCode(Base):
    __tablename__ = "password_reset_codes"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    user_id: Mapped[int] = mapped_column(
        BigInteger,
        ForeignKey(
            "users.id",
            ondelete="CASCADE"
        ),
        nullable=False
    )

    # SHA-256 của mã 6 số gửi qua email
    code_hash: Mapped[str] = mapped_column(
        String(64),
        nullable=False
    )

    # Số lần nhập sai, quá giới hạn thì mã bị huỷ
    attempts: Mapped[int] = mapped_column(
        Integer,
        nullable=False,
        default=0
    )

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

    expires_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

    used_at: Mapped[datetime | None] = mapped_column(
        DateTime(timezone=True),
        nullable=True
    )


class Trip(Base):
    __tablename__ = "trips"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    # Hành trình cũ tạo trước khi có đăng nhập thì user_id = NULL
    user_id: Mapped[int | None] = mapped_column(
        BigInteger,
        ForeignKey(
            "users.id",
            ondelete="CASCADE"
        ),
        nullable=True
    )

    started_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

    ended_at: Mapped[datetime | None] = mapped_column(
        DateTime(timezone=True),
        nullable=True
    )

    start_latitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    start_longitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    end_latitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    end_longitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    distance_km: Mapped[float | None] = mapped_column(
        Numeric(8, 2),
        nullable=True
    )

    average_speed_kmh: Mapped[float | None] = mapped_column(
        Numeric(6, 2),
        nullable=True
    )

    max_speed_kmh: Mapped[float | None] = mapped_column(
        Numeric(6, 2),
        nullable=True
    )

    # Số phương tiện đếm được; NULL = không đếm (hành trình cũ hoặc model không chạy)
    motorcycle_count: Mapped[int | None] = mapped_column(
        Integer,
        nullable=True
    )

    car_count: Mapped[int | None] = mapped_column(
        Integer,
        nullable=True
    )

    truck_count: Mapped[int | None] = mapped_column(
        Integer,
        nullable=True
    )

    bus_count: Mapped[int | None] = mapped_column(
        Integer,
        nullable=True
    )

    bicycle_count: Mapped[int | None] = mapped_column(
        Integer,
        nullable=True
    )

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

    @property
    def vehicle_counts(self) -> dict[str, int] | None:
        # Tính lúc đọc, không lưu: None nếu cả 5 cột đều NULL
        values = {
            "motorcycle": self.motorcycle_count,
            "car": self.car_count,
            "truck": self.truck_count,
            "bus": self.bus_count,
            "bicycle": self.bicycle_count,
        }

        if all(v is None for v in values.values()):
            return None

        return {k: (v or 0) for k, v in values.items()}


class WarningEvent(Base):
    __tablename__ = "warning_events"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    trip_id: Mapped[int] = mapped_column(
        BigInteger,
        ForeignKey(
            "trips.id",
            ondelete="CASCADE"
        ),
        nullable=False
    )

    warning_type: Mapped[str] = mapped_column(
        String(50),
        nullable=False
    )

    severity: Mapped[str] = mapped_column(
        String(20),
        nullable=False
    )

    message: Mapped[str | None] = mapped_column(
        Text,
        nullable=True
    )

    speed_kmh: Mapped[float | None] = mapped_column(
        Numeric(6, 2),
        nullable=True
    )

    latitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    longitude: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    confidence: Mapped[float | None] = mapped_column(
        Numeric(5, 4),
        nullable=True
    )

    details: Mapped[dict | None] = mapped_column(
        JSONB,
        nullable=True
    )

    occurred_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )