
# UC-006: View Reading Progress

## 1. Overview

| Field         | Description                                                                                  |
|---------------|----------------------------------------------------------------------------------------------|
| Use Case ID   | UC-006                                                                                       |
| Use Case Name | View Reading Progress                                                                        |
| Primary Actor | User                                                                                         |
| Goal          | Allow users to track their overall reading statistics and monitor their reading consistency. |
| Priority      | Medium                                                                                       |

## 2. Preconditions

- The user has successfully logged in.
- The user is on the Account Settings page.

## 3. Trigger

The user selects the Reading Statistics option from the Account Settings page.

## 4. Main Flow

1. The user selects Reading Statistics from the Account Settings page.
2. The system retrieves the user's reading statistics and daily streak activity from the database.
3. The system displays the following all-time reading statistics:
   - **Total Books Started:** Number of distinct books for which the user has a reading progress record.
   - **Total Books Completed:** Number of distinct books whose reading progress is currently at 100%.
   - **Total Reading Time:** Cumulative duration of all recorded reading sessions.
   - **Total Reading Sessions:** Total number of recorded reading sessions.
   - **Total Words Read:** Cumulative number of words read from pages that satisfy the minimum reading-time requirement (BR-004).
   - **Current Reading Streak:** Number of consecutive days on which the user has fulfilled the streak qualification requirement.
   - **Longest Reading Streak:** Highest number of consecutive qualifying days achieved by the user.
   - **Longest Reading Session:** Duration of the user's longest individual reading session.
4. The system displays a Daily Reading Activity calendar showing whether the user fulfilled the streak qualification requirement on each day of the current week.
5. The user reviews their reading statistics and weekly activity.

## 5. Alternative Flows

- **No Reading Activity:** If the user has not started reading any books or has no reading sessions, the system displays zero values for applicable statistics and an activity calendar with no fulfilled days.
- **View Weekly Activity:** The user can review their activity throughout the current week.

## 6. Postconditions

### Successful Viewing
- The user's reading statistics are displayed.
- The user's daily streak activity for the current week is displayed.
- No reading data is modified.

## 7. Business Rules

- Reading statistics shall be calculated according to BR-004: Reading Statistics.
- Current and longest reading streaks shall follow BR-002: Reading Streak Qualification.
- The Daily Reading Activity calendar uses the same streak qualification rules defined in BR-002.
- Reading session duration is calculated using the difference between its end and start timestamps.

## 8. Acceptance Criteria

### AC-1: Display All-Time Reading Statistics

Given the user has accessed the Reading Statistics page,
When the system successfully retrieves the user's reading data,
Then the system displays all-time reading statistics, including:
- Total Books Started.
- Total Books Completed.
- Total Reading Time.
- Total Reading Sessions.
- Total Words Read.
- Current Reading Streak.
- Longest Reading Streak.
- Longest Reading Session.

### AC-2: Display Daily Reading Activity

Given the user has accessed the Reading Statistics page,
When the system retrieves the user's daily streak activity,
Then the system displays a calendar showing whether the user fulfilled the streak qualification requirement on each day of the current week
And determines fulfilled days according to BR-002: Reading Streak Qualification.

### AC-3: Handle Users with No Reading Activity

Given the user has no reading history or reading sessions,
When the Reading Statistics page is displayed,
Then the system displays zero for all applicable reading statistics
And displays a weekly activity calendar with no fulfilled days.

### AC-4: Handle Reading Statistics Retrieval Failure

Given the system cannot retrieve the user's reading statistics or daily activity data,
When the user opens the Reading Statistics page,
Then the system displays an appropriate error message for the data that could not be retrieved.
