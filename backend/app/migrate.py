"""
Chạy các file SQL trong thư mục backend/sql theo thứ tự tên.
Các file đều viết kiểu IF NOT EXISTS nên chạy lại không sao.

    cd backend
    python -m app.migrate
"""

from pathlib import Path

from app.database import engine


SQL_DIR = Path(__file__).resolve().parent.parent / "sql"


def main() -> None:
    files = sorted(SQL_DIR.glob("*.sql"))

    with engine.begin() as connection:
        for path in files:
            print(f"Running {path.name}")
            connection.exec_driver_sql(path.read_text(encoding="utf-8"))

    print("Done.")


if __name__ == "__main__":
    main()
