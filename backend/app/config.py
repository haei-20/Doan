import os

from dotenv import load_dotenv

load_dotenv()

APP_ENV = os.getenv(
    "APP_ENV",
    "development"
)

DB_HOST = os.getenv(
    "DB_HOST",
    "localhost"
)

DB_PORT = int(
    os.getenv("DB_PORT", "5432")
)

DB_NAME = os.getenv(
    "DB_NAME",
    "driving_assistant"
)

DB_USER = os.getenv(
    "DB_USER",
    "driving_app"
)

DB_PASSWORD = os.getenv(
    "DB_PASSWORD",
    ""
)

# Gửi email (mã khôi phục mật khẩu). Để trống thì xem app/mailer.py
SMTP_HOST = os.getenv(
    "SMTP_HOST",
    "smtp.gmail.com"
)

SMTP_PORT = int(
    os.getenv("SMTP_PORT", "587")
)

SMTP_USER = os.getenv(
    "SMTP_USER",
    ""
)

SMTP_PASSWORD = os.getenv(
    "SMTP_PASSWORD",
    ""
)

SMTP_FROM = os.getenv(
    "SMTP_FROM",
    ""
)
