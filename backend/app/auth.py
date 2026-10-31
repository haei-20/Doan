"""
Đăng nhập bằng token ngẫu nhiên lưu trong bảng auth_tokens.

- Mật khẩu băm bằng PBKDF2-SHA256 (thư viện chuẩn hashlib), có salt riêng.
- Token gửi cho app chỉ trả về 1 lần; CSDL chỉ lưu SHA-256 của token,
  lộ CSDL cũng không dùng lại được token.
- Đăng xuất = xoá token đó khỏi bảng.
"""

import hashlib
import hmac
import secrets
from datetime import datetime, timedelta, timezone

from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.database import get_db
from app.models import AuthToken, User


PBKDF2_ITERATIONS = 200_000

TOKEN_LIFETIME = timedelta(days=30)

bearer_scheme = HTTPBearer(auto_error=False)


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(16)

    digest = hashlib.pbkdf2_hmac(
        "sha256",
        password.encode("utf-8"),
        salt,
        PBKDF2_ITERATIONS
    )

    return f"pbkdf2_sha256${PBKDF2_ITERATIONS}${salt.hex()}${digest.hex()}"


def verify_password(password: str, stored_hash: str) -> bool:
    try:
        algorithm, iterations, salt_hex, digest_hex = stored_hash.split("$")
    except ValueError:
        return False

    if algorithm != "pbkdf2_sha256":
        return False

    digest = hashlib.pbkdf2_hmac(
        "sha256",
        password.encode("utf-8"),
        bytes.fromhex(salt_hex),
        int(iterations)
    )

    return hmac.compare_digest(digest.hex(), digest_hex)


def _hash_token(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def issue_token(db: Session, user: User) -> str:
    """
    Tạo token mới cho user, đồng thời dọn các token đã hết hạn của user đó.
    Caller tự commit.
    """
    now = datetime.now(timezone.utc)

    db.execute(
        delete(AuthToken).where(
            AuthToken.user_id == user.id,
            AuthToken.expires_at < now
        )
    )

    token = secrets.token_urlsafe(32)

    db.add(
        AuthToken(
            user_id=user.id,
            token_hash=_hash_token(token),
            created_at=now,
            expires_at=now + TOKEN_LIFETIME
        )
    )

    return token


def revoke_token(db: Session, token: str) -> None:
    db.execute(
        delete(AuthToken).where(
            AuthToken.token_hash == _hash_token(token)
        )
    )


def revoke_all_tokens(db: Session, user_id: int, keep_token: str | None = None) -> None:
    statement = delete(AuthToken).where(AuthToken.user_id == user_id)

    if keep_token is not None:
        statement = statement.where(
            AuthToken.token_hash != _hash_token(keep_token)
        )

    db.execute(statement)


def _unauthorized(detail: str) -> HTTPException:
    return HTTPException(
        status_code=401,
        detail=detail,
        headers={"WWW-Authenticate": "Bearer"}
    )


def get_current_token(
    credentials: HTTPAuthorizationCredentials | None = Depends(bearer_scheme)
) -> str:
    if credentials is None or not credentials.credentials:
        raise _unauthorized("Bạn chưa đăng nhập")

    return credentials.credentials


def get_current_user(
    token: str = Depends(get_current_token),
    db: Session = Depends(get_db)
) -> User:
    now = datetime.now(timezone.utc)

    row = db.execute(
        select(User, AuthToken)
        .join(AuthToken, AuthToken.user_id == User.id)
        .where(AuthToken.token_hash == _hash_token(token))
    ).first()

    if row is None:
        raise _unauthorized("Phiên đăng nhập không hợp lệ, hãy đăng nhập lại")

    user, auth_token = row

    if auth_token.expires_at < now:
        db.delete(auth_token)
        db.commit()
        raise _unauthorized("Phiên đăng nhập đã hết hạn, hãy đăng nhập lại")

    if not user.is_active:
        raise _unauthorized("Tài khoản đã bị khoá")

    return user
