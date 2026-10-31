"""
Gửi email qua SMTP (mặc định Gmail).

Cấu hình trong backend/.env:
    SMTP_HOST=smtp.gmail.com
    SMTP_PORT=587
    SMTP_USER=tai_khoan@gmail.com
    SMTP_PASSWORD=<mật khẩu ứng dụng 16 ký tự của Google, KHÔNG phải mật khẩu Gmail>
    SMTP_FROM=Driving Assistant <tai_khoan@gmail.com>   (không bắt buộc)

Chưa cấu hình SMTP và APP_ENV=development thì không gửi mà ghi nội dung ra log
của backend, để vẫn thử được luồng quên mật khẩu trên máy.
"""

import logging
import smtplib
import ssl
from email.message import EmailMessage

from app.config import (
    APP_ENV,
    SMTP_FROM,
    SMTP_HOST,
    SMTP_PASSWORD,
    SMTP_PORT,
    SMTP_USER,
)


logger = logging.getLogger("driving-assistant-api")


class MailNotConfigured(Exception):
    pass


def is_configured() -> bool:
    return bool(SMTP_HOST and SMTP_USER and SMTP_PASSWORD)


def send_email(to: str, subject: str, body: str) -> None:
    if not is_configured():
        if APP_ENV == "development":
            logger.warning(
                "SMTP chưa cấu hình, không gửi email. Nội dung gửi tới %s:\n%s\n%s",
                to,
                subject,
                body
            )
            return

        raise MailNotConfigured("SMTP chưa được cấu hình")

    message = EmailMessage()
    message["From"] = SMTP_FROM or SMTP_USER
    message["To"] = to
    message["Subject"] = subject
    message.set_content(body)

    context = ssl.create_default_context()

    if SMTP_PORT == 465:
        with smtplib.SMTP_SSL(SMTP_HOST, SMTP_PORT, context=context, timeout=15) as smtp:
            smtp.login(SMTP_USER, SMTP_PASSWORD)
            smtp.send_message(message)
    else:
        with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=15) as smtp:
            smtp.starttls(context=context)
            smtp.login(SMTP_USER, SMTP_PASSWORD)
            smtp.send_message(message)
