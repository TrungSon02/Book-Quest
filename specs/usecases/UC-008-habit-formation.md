# UC-008: Participate in 21-Day Habit Formation Mode

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-008 |
| Use Case Name | Participate in 21-Day Habit Formation Mode |
| Primary Actor | User |
| Goal | Help users gradually develop consistent reading habits through a structured 21-day program. |
| Priority | High |

## 2. Preconditions

- The user has successfully logged in.
- The 21-Day Habit Formation Mode is enabled in the user's reading preferences.

## 3. Trigger

The user opens the application while the 21-Day Habit Formation Mode is enabled and the program is active.

## 4. Main Flow

1. The system retrieves the user's current stage, progress, and daily activity status from the database.
2. The system determines the applicable daily requirement based on the user's current stage:
    - **Stage 1 – Initial Stage (Days 1–7):** The user must open the application.
    - **Stage 2 – Reading Stage (Days 1–7):** The user must read at least 200 words.
    - **Stage 3 – Normal Stage (Days 1–7):** The user must answer at least one comprehension question correctly.
3. The system displays the user's current stage and progress, with each stage presented as a separate Day 1–7 progression.
4. The user performs the required daily activity.
5. The system checks whether the user has fulfilled the applicable daily requirement.
6. If the requirement is fulfilled:
    - The system marks the current day as completed.
    - The system advances the user to the next day.
    - If the user completes Day 7 of a stage, the system advances them to Day 1 of the next stage.
7. After completing Day 7 of Stage 3:
    - The system marks the 21-Day Habit Formation Mode as completed.
    - The user automatically transitions to Normal Mode.

## 5. Alternative Flows

- **Daily Requirement Not Fulfilled:** If the user does not satisfy the daily requirement, the system records the day as missed.
- **One Consecutive Missed Day:** The user remains on the current day and must repeat its requirement on the next calendar day.
- **Two Consecutive Missed Days:** The system resets the user's progress within the current stage to Day 1.
- **Five Consecutive Missed Days:** The system resets the entire program to Day 1 of Stage 1, regardless of the user's current stage. This rule takes priority over the two-day stage reset.
- **Program Completed:** After completing all three stages, the system marks the program as completed and transitions the user to Normal Mode.
- **Program Restarted:** If the user manually enables the mode again after disabling it or completing it, the system starts a new program from Day 1 of Stage 1.

## 6. Postconditions

### Successful Daily Progress
- The user's daily activity is recorded.
- The user's stage and day progress are updated accordingly.

### Stage Reset
- The user's progress within the current stage is reset to Day 1.

### Full Program Reset
- The user's progress is reset to Day 1 of Stage 1.

### Program Completion
- The 21-Day Habit Formation Mode is marked as completed.
- The user transitions to Normal Mode.

## 7. Business Rules

- The program consists of three consecutive stages, each containing seven successful days.
- The daily requirements are:
    - **Initial Stage:** Open the application.
    - **Reading Stage:** Read at least 200 words.
    - **Normal Stage:** Answer at least one comprehension question correctly.
- A missed day does not advance the user's progress.
- One consecutive missed day is tolerated; the user repeats the same day.
- Two consecutive missed days reset the current stage.
- Five consecutive missed days reset the entire program, taking priority over the stage reset.
- The program uses calendar days to determine daily progress.
- Only words from pages that satisfy the minimum reading time in **BR-004: Reading Statistics** count towards the 200 words.
- Reading streak qualification follows **BR-002: Reading Streak Qualification**.
- Enabling or disabling the mode, including confirmation and restart interactions, is handled by **UC-012: Manage Account Settings**.

## 8. Acceptance Criteria

### AC-1: Display Current Program Progress

Given the user has enabled the 21-Day Habit Formation Mode,
When the user opens the application,
Then the system retrieves and displays the user's current stage and progress
And displays the current day within that stage using a Day 1–7 progression.

### AC-2: Fulfill Initial Stage Requirement

Given the user is in the Initial Stage,
When the user opens the application,
Then the system marks the current day as completed
And advances the user's progress according to the program rules.

### AC-3: Fulfill Reading Stage Requirement

Given the user is in the Reading Stage,
When the user reads at least 200 words,
Then the system marks the current day as completed
And advances the user's progress according to the program rules.

### AC-4: Fulfill Normal Stage Requirement

Given the user is in the Normal Stage,
When the user answers at least one comprehension question correctly,
Then the system marks the current day as completed
And advances the user's progress according to the program rules.

### AC-5: Advance Between Stages

Given the user has completed Day 7 of the current stage,
When the system updates the user's program progress,
Then the system advances the user to Day 1 of the next stage.

### AC-6: Handle Missed Days

Given the user does not fulfill the daily requirement,
When the calendar day ends,
Then the system records the day as missed
And retains the user's current day for the next attempt.

Given the user misses two consecutive days,
When the system updates the program progress,
Then the system resets the user's progress within the current stage to Day 1.

### AC-7: Reset Entire Program After Five Consecutive Missed Days

Given the user misses five consecutive calendar days,
When the system updates the program progress,
Then the system resets the entire program to Day 1 of the Initial Stage
And applies this reset instead of the two-day stage reset.

### AC-8: Complete the 21-Day Program

Given the user has completed Day 7 of the Normal Stage,
When the system updates the program progress,
Then the system marks the 21-Day Habit Formation Mode as completed
And automatically transitions the user to Normal Mode.

### AC-9: Restart the Program

Given the user has previously disabled or completed the 21-Day Habit Formation Mode,
When the user enables the mode again through Account Settings,
Then the system starts a new program from Day 1 of the Initial Stage.