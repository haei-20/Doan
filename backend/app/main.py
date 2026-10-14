import logging
from datetime import datetime, timezone

from fastapi import Depends, FastAPI, HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.config import APP_ENV
from app.database import get_db, test_database_connection
from app.models import Trip
from app.schemas import TripCreate, TripEnd, TripResponse


logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(levelname)s - %(message)s"
)

logger = logging.getLogger(
    "driving-assistant-api"
)


app = FastAPI(
    title="Driving Assistant API",
    version="0.1.0"
)


@app.on_event("startup")
def on_startup():
    try:
        test_database_connection()

        logger.info(
            "Database connection successful."
        )

        logger.info(
            "Driving Assistant API started. Environment: %s",
            APP_ENV
        )

    except Exception:
        logger.exception(
            "Database connection failed."
        )
        raise


@app.get("/health")
def health_check():
    return {
        "status": "ok",
        "environment": APP_ENV
    }


@app.post(
    "/trips",
    response_model=TripResponse,
    status_code=201
)
def create_trip(
    trip_data: TripCreate,
    db: Session = Depends(get_db)
):
    trip = Trip(
        started_at=trip_data.started_at,
        start_latitude=trip_data.start_latitude,
        start_longitude=trip_data.start_longitude,
        created_at=datetime.now(timezone.utc)
    )

    db.add(trip)
    db.commit()
    db.refresh(trip)

    return trip


@app.get(
    "/trips",
    response_model=list[TripResponse]
)
def get_trips(
    db: Session = Depends(get_db)
):
    statement = select(Trip).order_by(
        Trip.started_at.desc()
    )

    trips = db.scalars(statement).all()

    return trips


@app.patch(
    "/trips/{trip_id}/end",
    response_model=TripResponse
)
def end_trip(
    trip_id: int,
    trip_data: TripEnd,
    db: Session = Depends(get_db)
):
    trip = db.get(Trip, trip_id)

    if trip is None:
        raise HTTPException(
            status_code=404,
            detail="Trip not found"
        )

    if trip.ended_at is not None:
        raise HTTPException(
            status_code=400,
            detail="Trip already ended"
        )

    trip.ended_at = trip_data.ended_at
    trip.end_latitude = trip_data.end_latitude
    trip.end_longitude = trip_data.end_longitude
    trip.distance_km = trip_data.distance_km
    trip.average_speed_kmh = trip_data.average_speed_kmh
    trip.max_speed_kmh = trip_data.max_speed_kmh

    db.commit()
    db.refresh(trip)

    return trip