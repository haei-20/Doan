"""
Chạy các file SQL trong thư mục backend/sql theo thứ tự tên.
Các file đều viết kiểu IF NOT EXISTS nên chạy lại không sao.

    cd backend
    python -m app.migrate
"""

from pathlib import Path

from sqlalchemy import Connection

from app.database import engine


SQL_DIR = Path(__file__).resolve().parent.parent / "sql"


def run(connection: Connection, files: list[Path] | None = None) -> None:
    for path in files or sorted(SQL_DIR.glob("*.sql")):
        print(f"Running {path.name}")
        connection.exec_driver_sql(path.read_text(encoding="utf-8"))


def main() -> None:
    # 1 giao dịch cho tất cả: lỗi giữa chừng thì CSDL giữ nguyên như cũ
    with engine.begin() as connection:
        run(connection)

    print("Done.")


if __name__ == "__main__":
    main()
