import logging

from fastapi import FastAPI

from app.config import APP_ENV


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
    logger.info(
        "Driving Assistant API started. Environment: %s",
        APP_ENV
    )


@app.get("/health")
def health_check():
    return {
        "status": "ok",
        "environment": APP_ENV
    }