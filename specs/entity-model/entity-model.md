# Entity Model — Book Quest

## 1. Overview

The Entity Model defines the main persistent entities used by Book Quest, their attributes, and relationships.

This model focuses on data that needs to be stored in the database. Temporary UI states and dynamically generated AI quiz questions are excluded.

The model is still a draft. Some entities and attributes may be adjusted as the project develops.

---

## 2. Entities

### 2.1 User

Stores user account information, reading preferences, and current account statistics.

| Attribute            | Description                                                         | Constraints              |
|----------------------|---------------------------------------------------------------------|--------------------------|
| userId               | Unique identifier of the user                                       | Primary Key              |
| username             | User's username                                                     | Unique, Not Null         |
| email                | User's email address                                                | Unique, Not Null         |
| passwordHash         | Hashed user password                                                | Not Null                 |
| coinBalance          | User's current coin balance                                         | Not Null, Default: 0     |
| currentStreak        | User's currently maintained reading streak                          | Not Null, Default: 0     |
| longestStreak        | User's longest recorded reading streak                              | Not Null, Default: 0     |
| lastDayStreakClaimed | Last calendar date on which the user fulfilled the streak condition | Nullable                 |
| createdAt            | Date and time the account was created                               | Not Null                 |
| englishLevel         | User's English proficiency level (A1–C2)                            | Not Null                 |
| timezone             | User's timezone for calendar-day calculations and reminders         | Not Null                 |
| accountRole          | User's account role (e.g. USER, ADMIN)                              | Not Null, Default: USER  |
| habit21dEnabled      | Whether 21-Day Habit Formation Mode is enabled                      | Not Null, Default: true  |
| reminderTime         | User's preferred daily reminder time                                | Not Null, Default: 17:00 |

### 2.2 Book

Stores information about books available in the Book Quest library.

| Attribute       | Description                                             | Constraints |
|-----------------|---------------------------------------------------------|-------------|
| bookId          | Unique identifier of the book                           | Primary Key |
| title           | Book title                                              | Not Null    |
| authorName      | Name of the book's author                               | Not Null    |
| description     | Description or summary of the book                      | Nullable    |
| englishLevel    | English proficiency level required for the book (A1–C2) | Not Null    |
| wordCount       | Total number of words in the book                       | Not Null    |
| coverImageUrl   | Location of the book's cover image                      | Nullable    |
| publicationDate | Original publication date of the book                   | Nullable    |
| createdAt       | Date and time the book record was created               | Not Null    |

### 2.3 Genre

Stores the available book genres used for categorization and user reading preferences.

| Attribute | Description                                                | Constraints      |
|-----------|------------------------------------------------------------|------------------|
| genreId   | Unique identifier of the genre                             | Primary Key      |
| genreName | Name of the genre (e.g. Fantasy, Mystery, Science Fiction) | Unique, Not Null |

### 2.4 BookGenre

Associates books with their corresponding genres.

This entity resolves the many-to-many relationship between Book and Genre.

| Attribute | Description                        | Constraints                              |
|-----------|------------------------------------|------------------------------------------|
| bookId    | Identifier of the associated book  | Primary Key, Foreign Key → Book.bookId   |
| genreId   | Identifier of the associated genre | Primary Key, Foreign Key → Genre.genreId |

Composite Primary Key: (bookId, genreId)

### 2.5 UserGenre

Stores the genres selected by users as their reading preferences.

This entity resolves the many-to-many relationship between User and Genre.

| Attribute | Description                       | Constraints                              |
|-----------|-----------------------------------|------------------------------------------|
| userId    | Identifier of the associated user | Primary Key, Foreign Key → User.userId   |
| genreId   | Identifier of the selected genre  | Primary Key, Foreign Key → Genre.genreId |

Composite Primary Key: (userId, genreId)

### 2.6 BookFile

Stores information about the files associated with each book.

| Attribute  | Description                             | Constraints               |
|------------|-----------------------------------------|---------------------------|
| fileId     | Unique identifier of the book file      | Primary Key               |
| bookId     | Identifier of the associated book       | Foreign Key → Book.bookId |
| format     | File format (currently EPUB)            | Not Null                  |
| filePath   | Local location or path of the book file | Not Null                  |
| fileSize   | Size of the book file                   | Not Null                  |
| uploadedAt | Date and time the file was added        | Not Null                  |

One Book can have multiple associated BookFile records.

### 2.7 ReadingProgress

Stores the latest saved reading position of a user for each book.

| Attribute        | Description                                                 | Constraints               |
|------------------|-------------------------------------------------------------|---------------------------|
| progressId       | Unique identifier of the reading progress record            | Primary Key               |
| userId           | Identifier of the associated user                           | Foreign Key → User.userId |
| bookId           | Identifier of the associated book                           | Foreign Key → Book.bookId |
| chapterIndex     | Index of the current chapter                                | Not Null                  |
| pageIndex        | Index of the current page                                   | Not Null                  |
| charOffset       | Character offset used to restore the exact reading position | Not Null                  |
| textScalePercent | Current text scaling percentage                             | Not Null                  |
| progressPercent  | Overall reading completion percentage                       | Not Null                  |
| lastReadAt       | Date and time the book was last read                        | Not Null                  |

Unique Constraint: (userId, bookId)

### 2.8 ReadingSession

Stores individual reading sessions performed by users.

| Attribute | Description                               | Constraints               |
|-----------|-------------------------------------------|---------------------------|
| sessionId | Unique identifier of the reading session  | Primary Key               |
| userId    | Identifier of the associated user         | Foreign Key → User.userId |
| bookId    | Identifier of the associated book         | Foreign Key → Book.bookId |
| startedAt | Date and time the reading session started | Not Null                  |
| endedAt   | Date and time the reading session ended   | Nullable                  |
| wordsRead | Number of words read during the session   | Not Null                  |

Session duration is calculated using endedAt - startedAt rather than being stored separately.

### 2.9 HabitProgramProgress

Stores the user's current progress in the 21-Day Habit Formation Mode.

| Attribute             | Description                                             | Constraints                       |
|-----------------------|---------------------------------------------------------|-----------------------------------|
| progressId            | Unique identifier of the habit program progress record  | Primary Key                       |
| userId                | Identifier of the associated user                       | Foreign Key → User.userId, Unique |
| currentStage          | Current program stage (Initial, Reading, Normal)        | Not Null                          |
| currentDay            | Current day within the stage (1–7)                      | Not Null                          |
| consecutiveMissedDays | Number of consecutive calendar days the user has missed | Not Null, Default: 0              |
| status                | Current program status (Active, Completed)              | Not Null                          |

### 2.10 DailyActivity

Stores the user's daily activity and whether the applicable streak condition was fulfilled.

| Attribute   | Description                                                      | Constraints               |
|-------------|------------------------------------------------------------------|---------------------------|
| activityId  | Unique identifier of the daily activity record                   | Primary Key               |
| userId      | Identifier of the associated user                                | Foreign Key → User.userId |
| date        | Calendar date of the recorded activity                           | Not Null                  |
| isCompleted | Whether the user fulfilled the applicable daily streak condition | Not Null                  |

Unique Constraint: (userId, date)

### 2.13 CoinTransaction

Stores the history of coins earned and spent by a user.

| Attribute | Description |
|---|---|
| transactionId | Unique transaction ID |
| userId | Associated user ID |
| description | Description of the transaction |
| amount | Coin amount (positive for earned, negative for spent) |
| createdAt | Transaction date and time |

### 2.14 AppSkin

Stores the available application skins in the shop.

| Attribute | Description |
|---|---|
| skinId | Unique skin ID |
| name | Skin name |
| description | Skin description |
| previewImage | Image used to preview the skin |
| coinPrice | Purchase price in coins |

### 2.15 UserAppSkin

Tracks the skins owned by each user and their currently active skin.

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| skinId | Associated skin ID |
| isActive | Whether the skin is currently applied |

**Primary Key:** (userId, skinId)

### 2.16 StreakSaver

Stores information about the Streak Saver item available in the shop.

| Attribute | Description |
|---|---|
| streakSaverId | Unique item ID |
| name | Item name |
| description | Item description |
| coinPrice | Purchase price in coins (currently 100) |

### 2.17 UserStreakSaver

Tracks the quantity of Streak Savers owned by each user.

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| quantity | Number of available Streak Savers |

### 2.18 Achievement

Stores the available achievements in the application.

| Attribute | Description |
|---|---|
| achievementId | Unique achievement ID |
| name | Achievement name |
| description | Description of how the achievement is earned |
| coinReward | Number of coins awarded |

### 2.19 UserAchievement

Tracks the achievements earned by each user.

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| achievementId | Associated achievement ID |
| unlockedAt | Date and time the achievement was unlocked |

### 2.20 DailyChallenge

Stores the available daily challenges.

| Attribute | Description |
|---|---|
| challengeId | Unique challenge ID |
| name | Challenge name |
| description | Description of the challenge |
| coinReward | Number of coins awarded |

### 2.21 UserDailyChallenge

Tracks the daily challenges assigned to each user.

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| challengeId | Associated challenge ID |
| date | Date the challenge was assigned |
| isCompleted | Whether the challenge was completed |

### 2.22 UserBook

Tracks books unlocked by each user.

| Attribute | Description        |
|-----------|--------------------|
| userId    | Associated user ID |
| bookId    | Associated book ID |

**Primary Key:** (userId, bookId)

---

## 3. Entity Relationships

| Relationship | Cardinality | Description |
|---|---|---|
| User - ReadingProgress | 1:N | A user can have reading progress records for multiple books. |
| Book - ReadingProgress | 1:N | A book can have reading progress records from multiple users. |
| User - ReadingSession | 1:N | A user can have multiple reading sessions. |
| Book - ReadingSession | 1:N | A book can appear in multiple reading sessions. |
| Book - Chapter | 1:N | A book contains multiple chapters. |
| Book - BookFile | 1:N | A book can have multiple associated files. |
| Book - Genre | M:N | A book can belong to multiple genres, and a genre can belong to multiple books. |
| User - Genre | M:N | A user can select multiple preferred genres. |
| User - HabitProgramProgress | 1:0..1 | A user has at most one habit program progress record. |
| User - HabitDayRecord | 1:N | A user can have multiple daily habit records. |
| User - DailyActivity | 1:N | A user can have multiple daily activity records. |
| User - CoinTransaction | 1:N | A user can have multiple coin transactions. |
| User - AppSkin | M:N | A user can own multiple skins, and a skin can be owned by multiple users. |
| User - StreakSaver | 1:1 | A user has one record tracking their available Streak Saver quantity. |
| User - Achievement | M:N | A user can earn multiple achievements, and an achievement can be earned by multiple users. |
| User - DailyChallenge | M:N | A user can participate in multiple daily challenges, and a challenge can be assigned to multiple users. |
| User - Book | M:N | A user can unlock multiple books, and a book can be unlocked by multiple users. |

The many-to-many relationships are implemented through junction entities:

- BookGenre
- UserGenre
- UserAppSkin
- UserAchievement
- UserDailyChallenge
- UserBook

---

## 4. Design Notes

### 4.1 Reading Progress and Reading Sessions

ReadingProgress and ReadingSession serve different purposes:

- ReadingProgress stores the latest saved reading position for each user and book.
- ReadingSession stores individual reading sessions and their statistics.

ReadingProgress is updated as the user reads, while ReadingSession creates a separate record for each session.

### 4.2 HabitDayRecord and DailyActivity

These entities serve different purposes:

- HabitDayRecord tracks daily outcomes within the 21-Day Habit Formation Program.
- DailyActivity tracks whether the user fulfilled the daily streak condition across both Normal Mode and 21-Day Mode.

### 4.3 Reading Statistics

A separate ReadingStatistics entity is not required for now.

Statistics such as total words read, total reading time, session count, longest session, and average reading time can be calculated from existing records, particularly ReadingSession.

### 4.4 AI-Generated Quiz Questions

AI-generated quiz questions and answers are not included in the Entity Model because they are generated dynamically while the user reads and are not persisted in the database.

### 4.5 Future Refinement

Some entities have intentionally limited attributes because their requirements have not been fully finalized.

These include:

- Achievement and UserAchievement
- DailyChallenge and UserDailyChallenge
- StreakSaver and UserStreakSaver

Their detailed business rules and additional attributes can be defined in future development sprints.