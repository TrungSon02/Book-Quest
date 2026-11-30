"""Offline checks with artificial vectors. No pretrained model is downloaded."""
import importlib.util
import sqlite3
import sys
import tempfile
import unittest
from pathlib import Path
from contextlib import closing

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("generator", ROOT / "ai-recommendation/generate_embeddings.py")
g = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = g
spec.loader.exec_module(g)


def fixture(path):
    with closing(sqlite3.connect(path)) as db:
        db.executescript('''
        CREATE TABLE books (
            book_id INTEGER PRIMARY KEY,
            title TEXT,
            author_name TEXT,
            description TEXT
        );

        CREATE TABLE genres (
            genre_id INTEGER PRIMARY KEY,
            genre_name TEXT
        );

        CREATE TABLE book_genres (
            book_id INTEGER,
            genre_id INTEGER
        );

        INSERT INTO books VALUES
            (1,'Zeta Fantasy','A','Dragon quest'),
            (2,'Alpha Fantasy','B','Magic quest'),
            (3,'Beta Science','C','Physics experiment'),
            (4,'Delta Mixed','D','Dragon experiment');

        INSERT INTO genres VALUES
            (1,'Fantasy'),
            (2,'Science');

        INSERT INTO book_genres VALUES
            (1,1),(2,1),(3,2),(4,2),(4,1);
        ''')

        db.commit()

def vectors():
    v = np.zeros((4, g.DIM), dtype=np.float32)
    v[0,0] = 1
    v[1,0] = .8; v[1,1] = .6
    v[2,0] = -1
    v[3,1] = 1
    return v


def make_fixture(output):
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / 'fixture.db'
        fixture(path)
        books = g.load_catalog(path)
        g.write_embeddings(books, vectors(), output)


class Tests(unittest.TestCase):
    def test_read_only_and_canonical_genres(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'catalog.db'; fixture(p); before = p.read_bytes()
            books = g.load_catalog(p)
            self.assertEqual([b.id for b in books], [1,2,3,4])
            self.assertIn('Genres: Fantasy, Science.', books[3].text())
            self.assertEqual(p.read_bytes(), before)

    def test_output_size_magic_and_repeatability(self):
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp)/'out.bin'; make_fixture(p); first=p.read_bytes()
            self.assertEqual(first[:4], b'BQEM')
            self.assertEqual(len(first), 20 + len(g.MODEL.encode()) + 4*(8+32+384*4))
            make_fixture(p); self.assertEqual(p.read_bytes(), first)

    def test_bad_vectors_leave_existing_asset_intact(self):
        with tempfile.TemporaryDirectory() as tmp:
            p=Path(tmp)/'catalog.db'; fixture(p); books=g.load_catalog(p)
            out=Path(tmp)/'out.bin'; out.write_bytes(b'old')
            for bad in (np.zeros((4,384)), np.ones((4,2)), np.full((4,384), np.nan)):
                with self.assertRaises(ValueError): g.write_embeddings(books,bad,out)
            self.assertEqual(out.read_bytes(),b'old')

    def test_missing_database(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(FileNotFoundError): g.load_catalog(Path(tmp)/'missing.db')


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == '--fixture':
        make_fixture(Path(sys.argv[2]))
    else:
        unittest.main()
