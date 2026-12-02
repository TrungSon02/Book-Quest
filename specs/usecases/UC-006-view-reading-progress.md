# UC-006: View Reading Progress

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-006 |
| Use Case Name | View Reading Progress |
| Primary Actor | User |
| Goal | Allow users to track their overall reading statistics and monitor their reading consistency. |
| Priority | Medium |

## 2. Preconditions

- The user has successfully logged in.
- The user is on the Account Settings page.

## 3. Trigger

The user selects the Reading Statistics option from the Account Settings page.

## 4. Main Flow

1. The user selects Reading Statistics from the Account Settings page.
2. The system retrieves the user's reading statistics and daily streak activity from the database.
3. The system displays the following all-time reading statistics:
    - **Total Books Started:** Number of distinct books the user has started reading.
    - **Total Books Completed:** Number of books the user has fully completed.
    - **Total Pages Read:** Cumulative number of pages read.
    - **Total Reading Time:** Cumulative time spent reading.
    - **Total Reading Sessions:** Total number of reading sessions.
    - **Total Words Read:** Cumulative number of words read.
    - **Current Reading Streak:** Number of consecutive days on which the user has fulfilled the streak claim condition.
    - **Longest Reading Streak:** Highest number of consecutive qualifying days achieved by the user.
    - **Longest Reading Session:** Duration of the user's longest individual reading session.
    - **Average Reading Time per Session:** Average duration of the user's reading sessions.
4. The system displays a Daily Reading Activity calendar showing whether the user fulfilled the streak claim condition on each day of the current week.
5. The user reviews their reading statistics and weekly activity.

## 5. Alternative Flows

- **No Reading Activity:** If the user has not started reading any books, the system displays zero values for applicable statistics and an activity calendar with no fulfilled days.
- **View Weekly Activity:** The user can review their activity throughout the current week.

## 6. Postconditions

### Successful Viewing
- The user's reading statistics are displayed.
- The user's daily streak activity for the current week is displayed.
- No reading data is modified.

## 7. Business Rules

- The system calculates current and longest reading streaks according to **BR-004: Reading Streak Qualification**.
- The Daily Reading Activity calendar uses the same qualification rules defined in BR-004.
- Average Reading Time per Session is calculated by dividing total reading time by total reading sessions. If no sessions exist, the displayed value is zero.

## 8. Acceptance Criteria

### AC-1: Display All-Time Reading Statistics

Given the user has accessed the Reading Statistics page,
When the system successfully retrieves the user's reading data,
Then the system displays all-time reading statistics, including:
- Total Books Started.
- Total Books Completed.
- Total Pages Read.
- Total Reading Time.
- Total Reading Sessions.
- Total Words Read.
- Current Reading Streak.
- Longest Reading Streak.
- Longest Reading Session.
- Average Reading Time per Session.

### AC-2: Display Daily Reading Activity

Given the user has accessed the Reading Statistics page,
When the system retrieves the user's daily streak activity,
Then the system displays a calendar showing whether the user fulfilled the streak claim condition on each day of the current week
And determines fulfilled days according to BR-004: Reading Streak Qualification.

### AC-3: Handle Users with No Reading Activity

Given the user has no reading history or reading sessions,
When the Reading Statistics page is displayed,
Then the system displays zero for all applicable reading statistics
And displays a weekly activity calendar with no fulfilled days.

### AC-4: Calculate Average Reading Time per Session

Given the user has completed one or more reading sessions,
When the system calculates the average reading time per session,
Then the system divides the total reading time by the total number of reading sessions
And displays the calculated average.

Given the user has no reading sessions,
When the system calculates the average reading time per session,
Then the system displays zero.

### AC-5: Handle Reading Statistics Retrieval Failure

Given the system cannot retrieve the user's reading statistics or daily activity data,
When the user opens the Reading Statistics page,
Then the system displays an appropriate error message for the data that could not be retrieved.