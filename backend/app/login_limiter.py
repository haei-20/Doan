"""
Giới hạn số lần đăng nhập sai theo email, chống dò mật khẩu.

Lưu trong bộ nhớ của tiến trình: khởi động lại server thì đếm lại từ đầu,
chạy nhiều worker thì mỗi worker đếm riêng. Đủ cho quy mô đồ án.
"""

import threading
import time


class LoginLimiter:

    def __init__(
        self,
        max_failures: int = 5,
        window_seconds: int = 15 * 60,
        block_seconds: int = 15 * 60
    ):
        self.max_failures = max_failures
        self.window_seconds = window_seconds
        self.block_seconds = block_seconds

        # email -> thời điểm các lần sai gần đây
        self._failures: dict[str, list[float]] = {}

        # email -> thời điểm hết khoá
        self._blocked_until: dict[str, float] = {}

        self._lock = threading.Lock()

    @staticmethod
    def _key(email: str) -> str:
        return email.strip().lower()

    def seconds_blocked(self, email: str) -> int:
        """Số giây còn bị khoá; 0 nếu được đăng nhập."""
        key = self._key(email)
        now = time.monotonic()

        with self._lock:
            until = self._blocked_until.get(key)

            if until is None:
                return 0

            if until <= now:
                del self._blocked_until[key]
                return 0

            return int(until - now) + 1

    def record_failure(self, email: str) -> None:
        key = self._key(email)
        now = time.monotonic()

        with self._lock:
            recent = [
                t for t in self._failures.get(key, [])
                if now - t < self.window_seconds
            ]
            recent.append(now)

            if len(recent) >= self.max_failures:
                self._blocked_until[key] = now + self.block_seconds
                self._failures.pop(key, None)
            else:
                self._failures[key] = recent

    def reset(self, email: str) -> None:
        key = self._key(email)

        with self._lock:
            self._failures.pop(key, None)
            self._blocked_until.pop(key, None)
