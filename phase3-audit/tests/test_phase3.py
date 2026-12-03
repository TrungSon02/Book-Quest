"""Offline tests of actual installed Room SQL, using a synthetic database (not user data)."""
from pathlib import Path
from contextlib import closing
import re
import sqlite3
import unittest

ROOT = Path(__file__).resolve().parents[2]
DAOS = ROOT / 'app/src/main/java/data/dao'


def query_for(file, method):
    text = (DAOS / file).read_text(encoding='utf-8')
    # Nearest @Query preceding the method, not an earlier annotation.
    before = text.split('fun ' + method + '(', 1)[0]
    if len(before) == len(text): raise AssertionError('Install Phase 3 first')
    return re.findall(r'@Query\s*\(\s*(?:"""(.*?)"""|"([^"\n]*)")\s*\)', before, re.S)[-1]


class Tests(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        self.db.executescript('''
        CREATE TABLE books(book_id INTEGER, title TEXT, author_name TEXT, english_level TEXT);
        CREATE TABLE genres(genre_id INTEGER, genre_name TEXT);
        CREATE TABLE book_genres(book_id INTEGER, genre_id INTEGER);
        INSERT INTO books VALUES (1,'100% Focus','Alice','A1'),(2,'Alpha Quest','Bob','B1'),(3,'Under_score','ALICE','B1'),(4,'Science','Carol','C1');
        INSERT INTO genres VALUES (1,'Fantasy'),(2,'Science');
        INSERT INTO book_genres VALUES (1,1),(2,1),(3,2),(4,2);
        CREATE TABLE user_genres(user_id INTEGER, genre_id INTEGER);
        CREATE TABLE reading_sessions(user_id INTEGER, book_id INTEGER, duration_seconds INTEGER, words_read INTEGER);
        CREATE TABLE chapters(chapter_id INTEGER, book_id INTEGER);
        CREATE TABLE reading_progress(user_id INTEGER, chapter_id INTEGER, page_index INTEGER, progress_percent REAL);
        INSERT INTO user_genres VALUES (1,5),(1,2),(2,4);
        INSERT INTO chapters VALUES (10,7),(11,7),(12,8),(13,9),(14,10);
        INSERT INTO reading_sessions VALUES (1,7,12,0),(1,7,0,30),(1,11,0,4),(1,8,0,0),(2,99,8,10);
        INSERT INTO reading_progress VALUES (1,10,0,25),(1,11,1,0),(1,12,0,0),(1,13,0,100),(2,14,1,2),(1,NULL,5,20);
        ''')

    def rows(self, file, method, user):
        sql = next(s for s in query_for(file, method) if s)
        return [r[0] for r in self.db.execute(sql, {'userId':user})]

    def test_genres_are_user_scoped_and_sorted(self):
        self.assertEqual(self.rows('UserDao.kt','observeUserGenreIds',1),[2,5])
        self.assertEqual(self.rows('UserDao.kt','observeUserGenreIds',2),[4])
        self.assertEqual(self.rows('UserDao.kt','observeUserGenreIds',3),[])

    def test_activity_joins_deduplicates_and_is_user_scoped(self):
        self.assertEqual(self.rows('ReadingDao.kt','observeActiveReadingBookIds',1),[7,9,11])
        self.assertEqual(self.rows('ReadingDao.kt','observeActiveReadingBookIds',2),[10,99])
        self.assertEqual(self.rows('ReadingDao.kt','observeActiveReadingBookIds',3),[])

    def test_changes_are_reflected_in_queries(self):
        self.db.execute('INSERT INTO user_genres VALUES (1,8)')
        self.db.execute('INSERT INTO reading_sessions VALUES (1,15,9,0)')
        self.assertEqual(self.rows('UserDao.kt','observeUserGenreIds',1),[2,5,8])
        self.assertEqual(self.rows('ReadingDao.kt','observeActiveReadingBookIds',1),[7,9,11,15])

    def test_search_and_filters_and_literal_wildcards(self):
        sql = next(s for s in query_for('BookDao.kt','searchBooks') if s)
        def ids(search='', level=None, genre=None):
            return [r[0] for r in self.db.execute(sql, {'searchText':search,'level':level,'genreName':genre})]
        self.assertEqual(ids('alice'),[1,3])
        self.assertEqual(ids('QUEST'),[2])
        self.assertEqual(ids('%'),[1])
        self.assertEqual(ids('_'),[3])
        self.assertEqual(ids('alice','B1','Science'),[3])
        self.assertEqual(ids('alice','A1','Science'),[])
        self.assertEqual(ids(),[1,2,4,3])

if __name__ == '__main__': unittest.main(verbosity=2)
