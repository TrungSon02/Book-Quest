# Entity Model — Book Quest

## 1. Overview

The Entity Model defines the main persistent entities used by Book Quest, their attributes, and relationships.

This model focuses on data that needs to be stored in the database. Temporary UI states and dynamically generated AI quiz questions are excluded.

The model is still a draft. Some entities and attributes may be adjusted as the project develops.

---

## 2. Entities

### 2.1 User

Stores user account information, reading preferences, and general account progress.

| Attribute | Description |
|---|---|
| userId | Unique user ID |
| username | User's username |
| email | User's email address |
| passwordHash | Hashed password |
| coinBalance | Current coin balance |
| currentStreak | Current reading streak |
| longestStreak | Longest reading streak achieved |
| createdAt | Account creation date |
| lastLoginAt | Date and time of the user's last login |
| englishLevel | User's English proficiency level (A1–C2) |
| timezone | User's timezone |
| accountRole | User's account role |
| lastDayStreakClaimed | Last date on which the user claimed their streak |
| habit21dEnabled | Whether 21-Day Mode is enabled |
| reminderTime | User's preferred daily reminder time |

### 2.2 Book

Stores information about books available in the application.

| Attribute | Description |
|---|---|
| bookId | Unique book ID |
| title | Book title |
| authorName | Author's name |
| description | Book description |
| englishLevel | Required English level (A1–C2) |
| wordCount | Total number of words |
| coverImageUrl | Book cover image location |
| publicationDate | Original publication date |
| createdAt | Date the book was added to the database |

### 2.3 Chapter

Stores chapter information belonging to a book.

| Attribute | Description |
|---|---|
| chapterId | Unique chapter ID |
| bookId | Associated book ID |
| chapterNumber | Chapter's position in the book |
| title | Chapter title |
| wordCount | Number of words in the chapter |
| epubChapterRef | Reference to the chapter in the EPUB file |

### 2.4 Genre

Stores the available book genres.

| Attribute | Description |
|---|---|
| genreId | Unique genre ID |
| genreName | Genre name |

### 2.5 BookGenre

Connects books with their associated genres.

| Attribute | Description |
|---|---|
| bookId | Associated book ID |
| genreId | Associated genre ID |

**Primary Key:** (bookId, genreId)

### 2.6 UserGenre

Stores the genres preferred by each user.

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| genreId | Preferred genre ID |

**Primary Key:** (userId, genreId)

### 2.7 BookFile

Stores the files associated with a book.

| Attribute | Description |
|---|---|
| fileId | Unique file ID |
| bookId | Associated book ID |
| format | File format (EPUB or PDF) |
| fileUrl | File location or path |
| fileSize | File size |
| uploadedAt | Date and time the file was added |

### 2.8 ReadingProgress

Stores the latest saved reading position for a user in a particular book.

| Attribute | Description |
|---|---|
| progressId | Unique progress record ID |
| userId | Associated user ID |
| bookId | Associated book ID |
| chapterNumber | Last-read chapter number |
| pageNumber | Last-read page number |
| textSize | Saved reading text size |
| lastReadAt | Date and time the progress was last updated |

**Constraint:** Each user can have only one ReadingProgress record per book.

**Unique Constraint:** (userId, bookId)

### 2.9 ReadingSession

Stores individual reading sessions.

| Attribute | Description |
|---|---|
| sessionId | Unique session ID |
| userId | Associated user ID |
| bookId | Associated book ID |
| startedAt | Session start time |
| endedAt | Session end time |
| durationSeconds | Total session duration |
| wordsRead | Number of words read during the session |
| startPosition | Reading position at the beginning of the session |
| endPosition | Reading position at the end of the session |

### 2.10 HabitProgramProgress

Stores the overall progress of a user's 21-Day Habit Formation Program.

| Attribute | Description |
|---|---|
| progressId | Unique progress record ID |
| userId | Associated user ID |
| currentStage | Current program stage (Initial, Reading, or Normal) |
| currentDay | Current day within the stage (1–7) |
| consecutiveMissedDays | Number of consecutive missed days |
| status | Program status (Active or Completed) |

**Relationship:** One user has at most one HabitProgramProgress record.

### 2.11 HabitDayRecord

Stores the daily outcome of a user's 21-Day Habit Formation Program.

| Attribute | Description |
|---|---|
| recordId | Unique record ID |
| userId | Associated user ID |
| date | Calendar date |
| stage | Program stage associated with the record |
| dayNumber | Day within the stage (1–7) |
| status | Daily outcome (Completed or Missed) |

**Constraint:** Each user can have only one HabitDayRecord per calendar date.

**Unique Constraint:** (userId, date)

### 2.12 DailyActivity

Stores daily activity and streak fulfillment information across both Normal Mode and 21-Day Mode.

| Attribute | Description |
|---|---|
| activityId | Unique activity record ID |
| userId | Associated user ID |
| date | Calendar date |
| isCompleted | Whether the user fulfilled the daily streak condition |

**Constraint:** Each user can have only one DailyActivity record per calendar date.

**Unique Constraint:** (userId, date)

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

| Attribute | Description |
|---|---|
| userId | Associated user ID |
| bookId | Associated book ID |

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