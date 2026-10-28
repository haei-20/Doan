from typing import Literal
from datetime import datetime

from pydantic import BaseModel, ConfigDict


class TripCreate(BaseModel):
    started_at: datetime

    start_latitude: float | None = None
    start_longitude: float | None = None

class TripEnd(BaseModel):
    ended_at: datetime

    end_latitude: float | None = None
    end_longitude: float | None = None

    distance_km: float | None = None
    average_speed_kmh: float | None = None
    max_speed_kmh: float | None = None


class TripResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    started_at: datetime
    ended_at: datetime | None

    start_latitude: float | None
    start_longitude: float | None

    end_latitude: float | None
    end_longitude: float | None

    distance_km: float | None
    average_speed_kmh: float | None
    max_speed_kmh: float | None

    created_at: datetime

class TripDetailResponse(TripResponse):
    total_warnings: int
    attention_warnings: int
    danger_warnings: int

    # Số cảnh báo theo loại, ví dụ {"RED_LIGHT": 2, "OVER_SPEED": 1}
    warnings_by_type: dict[str, int] = {}


class WarningTypeStat(BaseModel):
    warning_type: str
    total: int
    attention: int
    danger: int


class WarningStatsResponse(BaseModel):
    total_trips: int
    total_warnings: int
    by_type: list[WarningTypeStat]

class WarningCreate(BaseModel):
    warning_type: str

    severity: Literal[
        "ATTENTION",
        "DANGER"
    ]

    message: str | None = None

    speed_kmh: float | None = None

    latitude: float | None = None
    longitude: float | None = None

    confidence: float | None = None

    details: dict | None = None

    occurred_at: datetime | None = None


class WarningResponse(BaseModel):
    model_config = ConfigDict(
        from_attributes=True
    )

    id: int
    trip_id: int

    warning_type: str
    severity: str
    message: str | None

    speed_kmh: float | None

    latitude: float | None
    longitude: float | None

    confidence: float | None

    details: dict | None

    occurred_at: datetime