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