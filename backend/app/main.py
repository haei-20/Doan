import logging
from datetime import datetime, timezone

from fastapi import Depends, FastAPI, HTTPException, Path, Response
from sqlalchemy import case, delete, func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.auth import (
    ResetCodeTooSoon,
    consume_reset_code,
    create_reset_code,
    get_current_token,
    get_current_user,
    hash_password,
    issue_token,
    revoke_all_tokens,
    revoke_token,
    verify_password,
)
from app.config import APP_ENV
from app.login_limiter import LoginLimiter
from app.database import get_db, test_database_connection
from app.mailer import send_email
from app.models import AuthToken, PasswordResetCode, Trip, User, Vehicle, WarningEvent
from app.schemas import (
    AccountDelete,
    ForgotPasswordRequest,
    MessageResponse,
    PasswordChange,
    ResetPasswordRequest,
    TokenResponse,
    TripCreate,
    TripDetailResponse,
    TripEnd,
    TripResponse,
    UserLogin,
    UserRegister,
    UserResponse,
    UserUpdate,
    VehicleResponse,
    VehicleWrite,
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


# Chặn dò mật khẩu: sai 5 lần trong 15 phút thì khoá đăng nhập email đó 15 phút
login_limiter = LoginLimiter()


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


# ======================== Người dùng / đăng nhập ========================

@app.post(
    "/auth/register",
    response_model=TokenResponse,
    status_code=201
)
def register(
    data: UserRegister,
    db: Session = Depends(get_db)
):
    existing = db.scalar(
        select(User).where(User.email == data.email)
    )

    if existing is not None:
        raise HTTPException(
            status_code=409,
            detail="Email này đã được đăng ký"
        )

    user = User(
        email=data.email,
        password_hash=hash_password(data.password),
        full_name=data.full_name
    )

    db.add(user)
    db.flush()

    token = issue_token(db, user)

    db.commit()
    db.refresh(user)

    logger.info("Đăng ký tài khoản mới: %s", user.email)

    return TokenResponse(
        access_token=token,
        user=UserResponse.model_validate(user)
    )


@app.post(
    "/auth/login",
    response_model=TokenResponse
)
def login(
    data: UserLogin,
    db: Session = Depends(get_db)
):
    wait_seconds = login_limiter.seconds_blocked(data.email)

    if wait_seconds > 0:
        raise HTTPException(
            status_code=429,
            detail=f"Đăng nhập sai quá nhiều lần, vui lòng thử lại sau "
                   f"{(wait_seconds + 59) // 60} phút"
        )

    user = db.scalar(
        select(User).where(User.email == data.email)
    )

    if user is None or not verify_password(data.password, user.password_hash):
        login_limiter.record_failure(data.email)
        raise HTTPException(
            status_code=401,
            detail="Sai email hoặc mật khẩu"
        )

    login_limiter.reset(data.email)

    token = issue_token(db, user)
    db.commit()

    return TokenResponse(
        access_token=token,
        user=UserResponse.model_validate(user)
    )


@app.post(
    "/auth/logout",
    status_code=204
)
def logout(
    token: str = Depends(get_current_token),
    db: Session = Depends(get_db)
):
    revoke_token(db, token)
    db.commit()

    return Response(status_code=204)


@app.get(
    "/auth/me",
    response_model=UserResponse
)
def get_me(
    current_user: User = Depends(get_current_user)
):
    return current_user


@app.patch(
    "/auth/me",
    response_model=UserResponse
)
def update_me(
    data: UserUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    current_user.full_name = data.full_name

    db.commit()
    db.refresh(current_user)

    return current_user


@app.delete(
    "/auth/me",
    status_code=204
)
def delete_me(
    data: AccountDelete,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Xoá tài khoản và toàn bộ dữ liệu của người dùng (yêu cầu của Google Play):
    cảnh báo, hành trình, xe, token, mã khôi phục, rồi tới tài khoản.
    Xoá tường minh từng bảng, không dựa vào ON DELETE CASCADE của CSDL.
    """
    if not verify_password(data.password, current_user.password_hash):
        raise HTTPException(
            status_code=400,
            detail="Mật khẩu không đúng"
        )

    user_id = current_user.id

    user_vehicle_ids = select(Vehicle.id).where(Vehicle.user_id == user_id)
    user_trip_ids = select(Trip.id).where(Trip.vehicle_id.in_(user_vehicle_ids))

    db.execute(
        delete(WarningEvent).where(WarningEvent.trip_id.in_(user_trip_ids))
    )
    db.execute(delete(Trip).where(Trip.vehicle_id.in_(user_vehicle_ids)))
    db.execute(delete(Vehicle).where(Vehicle.user_id == user_id))
    db.execute(delete(AuthToken).where(AuthToken.user_id == user_id))
    db.execute(
        delete(PasswordResetCode).where(PasswordResetCode.user_id == user_id)
    )
    db.execute(delete(User).where(User.id == user_id))

    db.commit()

    logger.info("Deleted account user_id=%s", user_id)

    return Response(status_code=204)


@app.post(
    "/auth/change-password",
    status_code=204
)
def change_password(
    data: PasswordChange,
    token: str = Depends(get_current_token),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    if not verify_password(data.current_password, current_user.password_hash):
        raise HTTPException(
            status_code=400,
            detail="Mật khẩu hiện tại không đúng"
        )

    current_user.password_hash = hash_password(data.new_password)

    # Đăng xuất các thiết bị khác, giữ phiên hiện tại
    revoke_all_tokens(db, current_user.id, keep_token=token)

    db.commit()

    return Response(status_code=204)


@app.post(
    "/auth/forgot-password",
    response_model=MessageResponse
)
def forgot_password(
    data: ForgotPasswordRequest,
    db: Session = Depends(get_db)
):
    """
    Gửi mã 6 số tới email. Email chưa đăng ký cũng trả cùng câu trả lời
    để người khác không dò được email nào có tài khoản.
    """
    reply = MessageResponse(
        message="Nếu email đã đăng ký, mã khôi phục đã được gửi tới hộp thư. "
                "Mã có hiệu lực trong 15 phút."
    )

    user = db.scalar(
        select(User).where(User.email == data.email)
    )

    if user is None:
        return reply

    try:
        code = create_reset_code(db, user)
    except ResetCodeTooSoon as e:
        raise HTTPException(
            status_code=429,
            detail=f"Vui lòng chờ {e.seconds_left} giây rồi gửi lại mã"
        )

    try:
        send_email(
            to=user.email,
            subject="Mã khôi phục mật khẩu Driving Assistant",
            body=(
                f"Xin chào {user.full_name},\n\n"
                f"Mã khôi phục mật khẩu của bạn là: {code}\n\n"
                "Mã có hiệu lực trong 15 phút. Nếu bạn không yêu cầu đổi mật khẩu, "
                "hãy bỏ qua email này.\n\n"
                "Driving Assistant"
            )
        )
    except Exception:
        db.rollback()
        logger.exception("Không gửi được email khôi phục tới %s", user.email)
        raise HTTPException(
            status_code=503,
            detail="Không gửi được email, vui lòng thử lại sau"
        )

    db.commit()

    return reply


@app.post(
    "/auth/reset-password",
    status_code=204
)
def reset_password(
    data: ResetPasswordRequest,
    db: Session = Depends(get_db)
):
    user = db.scalar(
        select(User).where(User.email == data.email)
    )

    if user is None or not consume_reset_code(db, user, data.code):
        # Lưu lại số lần nhập sai
        db.commit()
        raise HTTPException(
            status_code=400,
            detail="Mã không đúng hoặc đã hết hạn"
        )

    user.password_hash = hash_password(data.new_password)

    # Đăng xuất mọi thiết bị đang dùng mật khẩu cũ
    revoke_all_tokens(db, user.id)

    db.commit()

    return Response(status_code=204)


def get_own_vehicle(
    db: Session,
    vehicle_id: str,
    user: User
) -> Vehicle:
    """
    Lấy xe của chính người dùng; xe của người khác cũng trả 404 để không lộ là có tồn tại.
    """
    vehicle = db.get(Vehicle, vehicle_id)

    if vehicle is None or vehicle.user_id != user.id:
        raise HTTPException(
            status_code=404,
            detail="Không tìm thấy xe"
        )

    return vehicle


def get_own_trip(
    db: Session,
    trip_id: int,
    user: User
) -> Trip:
    """
    Lấy hành trình của chính người dùng; hành trình của người khác
    cũng trả 404 để không lộ là hành trình đó có tồn tại.
    """
    trip = db.get(Trip, trip_id)

    if trip is None or trip.vehicle.user_id != user.id:
        raise HTTPException(
            status_code=404,
            detail="Trip not found"
        )

    return trip


# ======================== Xe ========================


@app.get(
    "/vehicles",
    response_model=list[VehicleResponse]
)
def get_vehicles(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    return db.scalars(
        select(Vehicle)
        .where(Vehicle.user_id == current_user.id)
        .order_by(Vehicle.created_at, Vehicle.id)
    ).all()


@app.put(
    "/vehicles/{vehicle_id}",
    response_model=VehicleResponse
)
def save_vehicle(
    data: VehicleWrite,
    vehicle_id: str = Path(min_length=1, max_length=64),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Thêm xe (mã xe do app tạo) hoặc ghi đè xe đã có. Gửi lại nhiều lần cho cùng kết quả,
    nên app gửi lại được sau khi mất mạng.
    """
    vehicle = db.get(Vehicle, vehicle_id)

    if vehicle is None:
        vehicle = Vehicle(id=vehicle_id, user_id=current_user.id)
        db.add(vehicle)

    elif vehicle.user_id != current_user.id:
        # 403, không phải 404: app nhận 403 thì tạo mã khác cho xe rồi gửi lại
        raise HTTPException(
            status_code=403,
            detail="Mã xe đã thuộc tài khoản khác"
        )

    for field, value in data.model_dump().items():
        setattr(vehicle, field, value)

    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise HTTPException(
            status_code=409,
            detail="Bạn đã có xe tên này"
        )

    db.refresh(vehicle)

    return vehicle


@app.delete(
    "/vehicles/{vehicle_id}",
    status_code=204
)
def delete_vehicle(
    vehicle_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """Xoá xe cùng toàn bộ hành trình và cảnh báo của xe; không hoàn tác được."""
    vehicle = get_own_vehicle(db, vehicle_id, current_user)

    vehicle_trip_ids = select(Trip.id).where(Trip.vehicle_id == vehicle.id)

    db.execute(
        delete(WarningEvent).where(WarningEvent.trip_id.in_(vehicle_trip_ids))
    )
    db.execute(delete(Trip).where(Trip.vehicle_id == vehicle.id))
    db.execute(delete(Vehicle).where(Vehicle.id == vehicle.id))

    db.commit()

    return Response(status_code=204)


# ======================== Hành trình ========================


@app.post(
    "/trips",
    response_model=TripResponse,
    status_code=201
)
def create_trip(
    trip_data: TripCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    vehicle = get_own_vehicle(db, trip_data.vehicle_id, current_user)

    trip = Trip(
        vehicle_id=vehicle.id,
        started_at=trip_data.started_at,
        start_latitude=trip_data.start_latitude,
        start_longitude=trip_data.start_longitude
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
    vehicle_id: str | None = None,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """vehicle_id: chỉ lấy hành trình của 1 xe; bỏ trống = tất cả xe."""
    statement = (
        select(Trip)
        .join(Vehicle, Vehicle.id == Trip.vehicle_id)
        .where(Vehicle.user_id == current_user.id)
        .order_by(Trip.started_at.desc())
    )

    if vehicle_id is not None:
        statement = statement.where(Trip.vehicle_id == vehicle_id)

    trips = db.scalars(statement).all()

    return trips


@app.patch(
    "/trips/{trip_id}/end",
    response_model=TripResponse
)
def end_trip(
    trip_id: int,
    trip_data: TripEnd,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    trip = get_own_trip(db, trip_id, current_user)

    if trip.ended_at is not None:
        raise HTTPException(
            status_code=400,
            detail="Trip already ended"
        )

    ended_at = trip_data.ended_at
    started_at = trip.started_at

    # Thời gian không kèm múi giờ thì coi là UTC, tránh lỗi so sánh
    if ended_at.tzinfo is None:
        ended_at = ended_at.replace(tzinfo=timezone.utc)

    if started_at.tzinfo is None:
        started_at = started_at.replace(tzinfo=timezone.utc)

    if ended_at < started_at:
        raise HTTPException(
            status_code=400,
            detail="ended_at must not be before started_at"
        )

    trip.ended_at = trip_data.ended_at
    trip.end_latitude = trip_data.end_latitude
    trip.end_longitude = trip_data.end_longitude
    trip.distance_km = trip_data.distance_km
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
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    trip = get_own_trip(db, trip_id, current_user)

    warning = WarningEvent(
        trip_id=trip_id,
        warning_type=warning_data.warning_type,
        severity=warning_data.severity,
        message=warning_data.message,
        speed_kmh=warning_data.speed_kmh,
        latitude=warning_data.latitude,
        longitude=warning_data.longitude,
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
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    trip = get_own_trip(db, trip_id, current_user)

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
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    trip = get_own_trip(db, trip_id, current_user)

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
    vehicle_id: str | None = None,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db)
):
    """
    Thống kê cảnh báo theo loại trên các hành trình của người dùng
    (COLLISION, DISTANCE, ...), kèm số mức chú ý / nguy hiểm.
    vehicle_id: chỉ tính hành trình của 1 xe; bỏ trống = tất cả xe.
    """
    trip_filter = [Vehicle.user_id == current_user.id]

    if vehicle_id is not None:
        trip_filter.append(Trip.vehicle_id == vehicle_id)

    total_trips = db.scalar(
        select(func.count(Trip.id))
        .join(Vehicle, Vehicle.id == Trip.vehicle_id)
        .where(*trip_filter)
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
        .join(Trip, Trip.id == WarningEvent.trip_id)
        .join(Vehicle, Vehicle.id == Trip.vehicle_id)
        .where(*trip_filter)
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
