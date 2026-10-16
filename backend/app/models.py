from datetime import datetime

from sqlalchemy import (
    BigInteger,
    DateTime,
    Float,
    ForeignKey,
    Numeric,
    String,
    Text,
)
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.orm import Mapped, mapped_column

from app.database import Base


class Trip(Base):
    __tablename__ = "trips"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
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

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )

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