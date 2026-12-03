"""Export a temporary read-only catalog snapshot for the standalone Kotlin preview."""
from pathlib import Path
import argparse
import base64
import sqlite3

ROOT = Path(__file__).resolve().parent.parent


def enc(value):
    return base64.b64encode((value or '').encode('utf-8')).decode('ascii')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--db', type=Path, default=ROOT/'app/src/main/assets/database/bookquest.db')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    db = args.db.resolve()
    if not db.is_file(): raise FileNotFoundError(db)
    if args.output.resolve() == db: raise ValueError('Output must not be the database')
    con = sqlite3.connect(db.as_uri()+'?mode=ro', uri=True)
    try:
        books = con.execute('SELECT book_id,title,author_name,description,english_level FROM books ORDER BY book_id').fetchall()
        genres = {}
        for bid, gid, name in con.execute('SELECT bg.book_id,g.genre_id,g.genre_name FROM book_genres bg JOIN genres g ON bg.genre_id=g.genre_id'):
            genres.setdefault(bid, []).append(f'{gid}:{enc(name)}')
    finally:
        con.close()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open('w',encoding='utf-8',newline='\n') as out:
        for bid,title,author,description,level in books:
            out.write('\t'.join([str(bid),enc(title),enc(author),enc(description),enc(level),','.join(genres.get(bid,[]))])+'\n')
    print(f'Exported {len(books)} books to {args.output}')

if __name__ == '__main__': main()
