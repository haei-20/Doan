import logging

from fastapi import FastAPI

from app.config import APP_ENV
from app.database import test_database_connection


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