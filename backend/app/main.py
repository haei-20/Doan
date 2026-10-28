import logging
from datetime import datetime, timezone

from fastapi import Depends, FastAPI, HTTPException
from sqlalchemy import case, func, select
from sqlalchemy.orm import Session

from app.config import APP_ENV
from app.database import get_db, test_database_connection
from app.models import Trip, WarningEvent
from app.schemas import (
    TripCreate,
    TripDetailResponse,
    TripEnd,
    TripResponse,
    WarningCreate,
    WarningResponse,
    WarningStatsResponse,
    WarningTypeStat,
)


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

@app.post(
    "/trips/{trip_id}/warnings",
    response_model=WarningResponse,
    status_code=201
)
def create_warning(
    trip_id: int,
    warning_data: WarningCreate,
    db: Session = Depends(get_db)
):
    trip = db.get(Trip, trip_id)

    if trip is None:
        raise HTTPException(
            status_code=404,
            detail="Trip not found"
        )

    warning = WarningEvent(
        trip_id=trip_id,
        warning_type=warning_data.warning_type,
        severity=warning_data.severity,
        message=warning_data.message,
        speed_kmh=warning_data.speed_kmh,
        latitude=warning_data.latitude,
        longitude=warning_data.longitude,
        confidence=warning_data.confidence,
        details=warning_data.details,
        occurred_at=(
            warning_data.occurred_at
            or datetime.now(timezone.utc)
        )
    )

    db.add(warning)
    db.commit()
    db.refresh(warning)

    return warning

@app.get(
    "/trips/{trip_id}/warnings",
    response_model=list[WarningResponse]
)
def get_trip_warnings(
    trip_id: int,
    db: Session = Depends(get_db)
):
    trip = db.get(Trip, trip_id)

    if trip is None:
        raise HTTPException(
            status_code=404,
            detail="Trip not found"
        )

    statement = (
        select(WarningEvent)
        .where(
            WarningEvent.trip_id == trip_id
        )
        .order_by(
            WarningEvent.occurred_at.asc()
        )
    )

    warnings = db.scalars(statement).all()

    return warnings

@app.get(
    "/trips/{trip_id}",
    response_model=TripDetailResponse
)
def get_trip_detail(
    trip_id: int,
    db: Session = Depends(get_db)
):
    trip = db.get(Trip, trip_id)

    if trip is None:
        raise HTTPException(
            status_code=404,
            detail="Trip not found"
        )

    total_warnings = db.scalar(
        select(func.count(WarningEvent.id))
        .where(
            WarningEvent.trip_id == trip_id
        )
    ) or 0

    attention_warnings = db.scalar(
        select(func.count(WarningEvent.id))
        .where(
            WarningEvent.trip_id == trip_id,
            WarningEvent.severity == "ATTENTION"
        )
    ) or 0

    danger_warnings = db.scalar(
        select(func.count(WarningEvent.id))
        .where(
            WarningEvent.trip_id == trip_id,
            WarningEvent.severity == "DANGER"
        )
    ) or 0

    type_rows = db.execute(
        select(
            WarningEvent.warning_type,
            func.count(WarningEvent.id)
        )
        .where(
            WarningEvent.trip_id == trip_id
        )
        .group_by(
            WarningEvent.warning_type
        )
    ).all()

    warnings_by_type = {
        warning_type: count
        for warning_type, count in type_rows
    }

    trip_data = TripResponse.model_validate(
        trip
    )

    return TripDetailResponse(
        **trip_data.model_dump(),
        total_warnings=total_warnings,
        attention_warnings=attention_warnings,
        danger_warnings=danger_warnings,
        warnings_by_type=warnings_by_type
    )


@app.get(
    "/stats/warnings",
    response_model=WarningStatsResponse
)
def get_warning_stats(
    db: Session = Depends(get_db)
):
    """
    Thống kê cảnh báo theo loại trên toàn bộ hành trình
    (RED_LIGHT, OVER_SPEED, ...), kèm số mức chú ý / nguy hiểm.
    """
    total_trips = db.scalar(
        select(func.count(Trip.id))
    ) or 0

    rows = db.execute(
        select(
            WarningEvent.warning_type,
            func.count(WarningEvent.id),
            func.sum(
                case(
                    (WarningEvent.severity == "ATTENTION", 1),
                    else_=0
                )
            ),
            func.sum(
                case(
                    (WarningEvent.severity == "DANGER", 1),
                    else_=0
                )
            )
        )
        .group_by(
            WarningEvent.warning_type
        )
        .order_by(
            func.count(WarningEvent.id).desc()
        )
    ).all()

    by_type = [
        WarningTypeStat(
            warning_type=warning_type,
            total=total,
            attention=attention or 0,
            danger=danger or 0
        )
        for warning_type, total, attention, danger in rows
    ]

    return WarningStatsResponse(
        total_trips=total_trips,
        total_warnings=sum(item.total for item in by_type),
        by_type=by_type
    )