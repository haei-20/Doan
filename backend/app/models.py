from datetime import datetime

from sqlalchemy import BigInteger, DateTime, Float, Numeric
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