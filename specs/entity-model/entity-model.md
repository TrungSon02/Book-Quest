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

| Attribute       | Description                                             | Constraints         |
|-----------------|---------------------------------------------------------|---------------------|
| bookId          | Unique identifier of the book                           | Primary Key         |
| title           | Book title                                              | Not Null            |
| authorName      | Name of the book's author                               | Not Null            |
| description     | Description or summary of the book                      | Nullable            |
| englishLevel    | English proficiency level required for the book (A1–C2) | Not Null            |
| wordCount       | Total number of words in the book                       | Not Null            |
| coverImageUrl   | Location of the book's cover image                      | Nullable            |
| publicationDate | Original publication date of the book                   | Nullable            |
| createdAt       | Date and time the book record was created               | Not Null            |
| price           | Number of coins required to unlock the book             | Not Null, Default 0 |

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

### 2.11 CoinTransaction

Stores the history of coins earned and spent by a user.

| Attribute       | Description                                                                       |
|-----------------|-----------------------------------------------------------------------------------|
| `transactionId` | Unique identifier for the transaction.                                            |
| `userId`        | Identifies the user associated with the transaction.                              |
| `description`   | Describes why the coins were earned or spent.                                     |
| `amount`        | Number of coins involved. Positive for earned coins and negative for spent coins. |
| `transactionAt` | Date and time when the transaction occurred.                                      |

### 2.12 AppSkin

Stores the available app skins that users can purchase and apply.

| Attribute         | Description                             |
|-------------------|-----------------------------------------|
| `skinId`          | Unique identifier for the skin.         |
| `skinName`        | Name of the skin.                       |
| `price`           | Coin price required to unlock the skin. |
| `previewImageUrl` | Location of the skin's preview image.   |

### 2.13 UserAppSkin

Stores the app skins owned by users and their active selection.

| Attribute  | Description                                                   |
|------------|---------------------------------------------------------------|
| `userId`   | Identifies the user who owns the skin.                        |
| `skinId`   | Identifies the owned skin.                                    |
| `isActive` | Indicates whether this skin is currently applied by the user. |

**Primary Key:** Composite key (`userId`, `skinId`).

### 2.14 UserStreakSaver

Stores the number of Streak Savers owned by each user.

| Attribute  | Description                                          |
|------------|------------------------------------------------------|
| `userId`   | Identifies the user who owns the Streak Savers.      |
| `quantity` | Number of Streak Savers currently owned by the user. |

**Primary Key:** `userId`.

### 2.15 DailyChallenge

Stores the available daily challenges that users can complete.

| Attribute       | Description                                                   |
|-----------------|---------------------------------------------------------------|
| `challengeId`   | Unique identifier for the challenge.                          |
| `challengeName` | Name of the challenge.                                        |
| `description`   | Explains what the user needs to do to complete the challenge. |
| `requirement`   | Numeric target required to complete the challenge.            |
| `rewardCoins`   | Number of coins awarded upon completion.                      |

The requirement value depends on the challenge type. For example:
- Answer 3 Questions Correctly: 3
- Continue Reading: 1
- Complete a 15-Minute Reading Session: 900 (seconds)
- Read at Least 500 Words: 500

### 2.16 UserDailyChallenge

Tracks the daily challenges assigned to users, their current progress, and completion status.

| Attribute      | Description                                              |
|----------------|----------------------------------------------------------|
| `userId`       | Identifies the user assigned to the challenge.           |
| `challengeId`  | Identifies the assigned challenge.                       |
| `assignedDate` | Calendar date on which the challenge was assigned.       |
| `progress`     | User's current progress toward completing the challenge. |
| `isCompleted`  | Indicates whether the user has completed the challenge.  |

**Primary Key:** Composite key (`userId`, `challengeId`, `assignedDate`).

The progress value uses the same unit as the corresponding challenge requirement.

### 2.17 UserBook

Tracks books unlocked by each user.

| Attribute | Description        |
|-----------|--------------------|
| userId    | Associated user ID |
| bookId    | Associated book ID |

**Primary Key:** (userId, bookId)

---

## 3. Entity Relationships

| Relationship                | Cardinality | Description                                                                                                                                                     |
|-----------------------------|-------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| User - ReadingProgress      | 1:N         | A user can have reading progress records for multiple books.                                                                                                    |
| Book - ReadingProgress      | 1:N         | A book can have reading progress records from multiple users.                                                                                                   |
| User - ReadingSession       | 1:N         | A user can have multiple reading sessions.                                                                                                                      |
| Book - ReadingSession       | 1:N         | A book can appear in multiple reading sessions.                                                                                                                 |
| Book - BookFile             | 1:N         | A book can have multiple associated files.                                                                                                                      |
| Book - Genre                | M:N         | A book can belong to multiple genres, and a genre can belong to multiple books.                                                                                 |
| User - Genre                | M:N         | A user can select multiple preferred genres.                                                                                                                    |
| User - HabitProgramProgress | 1:0..1      | A user has at most one habit program progress record.                                                                                                           |
| User - DailyActivity        | 1:N         | A user can have multiple daily activity records.                                                                                                                |
| User - CoinTransaction      | 1:N         | A user can have multiple coin transactions.                                                                                                                     |
| User - AppSkin              | M:N         | A user can own multiple skins, and a skin can be owned by multiple users.                                                                                       |
| User - UserStreakSaver      | 1:1         | Each user has one record tracking their available Streak Saver quantity.                                                                                        |
| User - DailyChallenge       | M:N         | A user can be assigned multiple daily challenges, and a challenge can be assigned to multiple users.                                                            |
| User - Book                 | M:N         | A user can unlock multiple books, and a book can be unlocked by multiple users. This relationship is reserved for potential future cloud storage functionality. |

The many-to-many relationships are implemented through junction entities:

- BookGenre
- UserGenre
- UserAppSkin
- UserDailyChallenge
- UserBook