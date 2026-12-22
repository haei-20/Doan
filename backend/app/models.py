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
    UniqueConstraint,
    func,
)
from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy.orm import Mapped, mapped_column, relationship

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


class Vehicle(Base):
    """
    Xe của người dùng kèm cấu hình camera khi lái xe đó. Mã xe do app tạo (UUID) để thêm xe
    được cả khi mất mạng. Xoá xe là xoá luôn hành trình và cảnh báo của xe.
    """

    __tablename__ = "vehicles"

    # 1 người không có 2 xe trùng tên; khác người thì được
    __table_args__ = (
        UniqueConstraint(
            "user_id",
            "name",
            name="vehicles_user_id_name_key"
        ),
    )

    id: Mapped[str] = mapped_column(
        String(64),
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

    name: Mapped[str] = mapped_column(
        String(40),
        nullable=False
    )

    # Khoảng cách ngang từ camera tới mũi xe (m)
    bumper_offset_m: Mapped[float] = mapped_column(
        Float,
        nullable=False
    )

    # Các trường dưới do màn Hiệu chỉnh ghi; NULL = chưa có
    camera_height_m: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    reference_height_m: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    horizon_offset_px: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    horizon_landscape: Mapped[bool | None] = mapped_column(
        Boolean,
        nullable=True
    )

    calibrated_focal_px: Mapped[float | None] = mapped_column(
        Float,
        nullable=True
    )

    # Điện thoại đã hiệu chỉnh: đường chân trời và tiêu cự chỉ đúng với camera của máy đó
    calibrated_device_id: Mapped[str | None] = mapped_column(
        String(64),
        nullable=True
    )

    # Giữ thứ tự xe giống nhau trên mọi điện thoại
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False,
        server_default=func.now()
    )


class Trip(Base):
    __tablename__ = "trips"

    id: Mapped[int] = mapped_column(
        BigInteger,
        primary_key=True
    )

    # Hành trình thuộc xe, xe thuộc người dùng: chủ hành trình = vehicle.user_id
    vehicle_id: Mapped[str] = mapped_column(
        String(64),
        ForeignKey(
            "vehicles.id",
            ondelete="CASCADE"
        ),
        nullable=False
    )

    vehicle: Mapped[Vehicle] = relationship(lazy="joined", innerjoin=True)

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

    max_speed_kmh: Mapped[float | None] = mapped_column(
        Numeric(6, 2),
        nullable=True
    )

    @property
    def vehicle_name(self) -> str:
        """Tên xe hiện tại (đổi tên xe thì hành trình cũ cũng hiện tên mới)."""
        return self.vehicle.name

    @property
    def average_speed_kmh(self) -> float | None:
        """Không lưu trong CSDL: tính từ quãng đường và thời gian của hành trình."""
        if self.ended_at is None or not self.distance_km:
            return None

        hours = (self.ended_at - self.started_at).total_seconds() / 3600

        if hours <= 0:
            return None

        return round(float(self.distance_km) / hours, 2)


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

    details: Mapped[dict | None] = mapped_column(
        JSONB,
        nullable=True
    )

    occurred_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        nullable=False
    )