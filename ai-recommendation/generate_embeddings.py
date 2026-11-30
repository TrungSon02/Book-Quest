"""Generate versioned MiniLM book embeddings from the actual Android SQLite asset.

Read-only database access. Writes only the requested output asset, atomically.
"""
from __future__ import annotations

import argparse
import hashlib
import os
from pathlib import Path
import sqlite3
import struct
import tempfile
from dataclasses import dataclass

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
MODEL = "sentence-transformers/all-MiniLM-L6-v2"
DIM = 384
VERSION = 1


@dataclass(frozen=True)
class Book:
    id: int
    title: str
    author: str
    description: str
    genres: tuple[str, ...]

    def text(self) -> str:
        # UTF-8 byte order is explicitly shared with the Kotlin loader.
        names = sorted(set(self.genres), key=lambda s: s.encode("utf-8"))
        return (f"Title: {self.title}. Author: {self.author}. "
                f"Genres: {', '.join(names) or 'Unknown'}. Description: {self.description}")


def load_catalog(path: Path) -> list[Book]:
    path = path.resolve()
    if not path.is_file():
        raise FileNotFoundError(f"Database not found: {path}. Use the actual Android catalog asset.")
    con = sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)
    try:
        rows = con.execute("SELECT book_id, title, author_name, description FROM books ORDER BY book_id").fetchall()
        genre_rows = con.execute("""SELECT bg.book_id, g.genre_name FROM book_genres bg
            JOIN genres g ON g.genre_id = bg.genre_id""").fetchall()
    finally:
        con.close()
    genres: dict[int, list[str]] = {}
    for book_id, genre in genre_rows:
        if not isinstance(genre, str):
            raise ValueError(f"Missing genre name for book {book_id}")
        genres.setdefault(book_id, []).append(genre)
    books = []
    for book_id, title, author, description in rows:
        if not isinstance(book_id, int) or book_id <= 0 or not all(isinstance(x, str) for x in (title, author, description)):
            raise ValueError(f"Invalid metadata for book {book_id}")
        books.append(Book(book_id, title, author, description, tuple(genres.get(book_id, []))))
    if not books:
        raise ValueError("Catalog contains no books")
    if len(books) > 100_000:
        raise ValueError("Catalog exceeds version 1 safety limit of 100,000 books")
    return books


def write_embeddings(books: list[Book], vectors, output: Path) -> None:
    matrix = np.asarray(vectors, dtype=np.float32)
    if matrix.shape != (len(books), DIM) or not np.isfinite(matrix).all():
        raise ValueError(f"Expected finite embeddings with shape ({len(books)}, {DIM})")
    norms = np.linalg.norm(matrix, axis=1)
    if np.any(~np.isfinite(norms)) or np.any(norms <= 0):
        raise ValueError("Invalid embedding norm")
    matrix = matrix / norms[:, None]
    ids = [book.id for book in books]
    if len(set(ids)) != len(ids) or any(i <= 0 for i in ids):
        raise ValueError("Book IDs must be unique and positive")
    model_bytes = MODEL.encode("utf-8")
    output = output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    tmp = None
    try:
        with tempfile.NamedTemporaryFile(dir=output.parent, delete=False) as f:
            tmp = Path(f.name)
            f.write(b"BQEM")
            f.write(struct.pack(">ii", VERSION, len(model_bytes)))
            f.write(model_bytes)
            f.write(struct.pack(">ii", DIM, len(books)))
            for book, vector in zip(books, matrix):
                f.write(struct.pack(">q", book.id))
                f.write(hashlib.sha256(book.text().encode("utf-8")).digest())
                f.write(vector.astype(">f4").tobytes())
        os.replace(tmp, output)
    finally:
        if tmp is not None and tmp.exists():
            tmp.unlink()


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db", type=Path, default=ROOT / "app/src/main/assets/database/bookquest.db")
    parser.add_argument("--output", type=Path, default=ROOT / "app/src/main/assets/recommendation/book_embeddings.bin")
    parser.add_argument("--batch-size", type=int, default=32)
    parser.add_argument("--device", default="cpu")
    parser.add_argument("--revision", default=None, help="Optional Hugging Face model commit SHA for reproducibility")
    args = parser.parse_args()
    if args.batch_size <= 0:
        parser.error("--batch-size must be positive")
    if args.db.resolve() == args.output.resolve():
        parser.error("Output must not be the input database")
    books = load_catalog(args.db)
    print(f"Loaded {len(books)} books from {args.db.resolve()}")
    from sentence_transformers import SentenceTransformer
    kwargs = {"device": args.device}
    if args.revision:
        kwargs["revision"] = args.revision
    model = SentenceTransformer(MODEL, **kwargs)
    vectors = model.encode([b.text() for b in books], batch_size=args.batch_size,
                           convert_to_numpy=True, normalize_embeddings=True, show_progress_bar=True)
    write_embeddings(books, vectors, args.output)
    print(f"Wrote {len(books)} embeddings ({DIM} dimensions) to {args.output.resolve()}")


if __name__ == "__main__":
    main()
