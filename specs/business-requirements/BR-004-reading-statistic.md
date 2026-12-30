
# BR-004: Reading Statistics

## 1. Overview

| Field                     | Description        |
|---------------------------|--------------------|
| Business Requirement ID   | BR-004             |
| Business Requirement Name | Reading Statistics |
| Priority                  | Medium             |
| Scope                     | All users          |

## 2. Description

The system shall track and display users' reading statistics to help them monitor their reading activity, progress, and consistency.

## 3. Business Rules

1. **Total Books Started:**
    - The system shall count the number of distinct books for which the user has a reading progress record.
    - Each book shall only be counted once, regardless of how many times the user reads it.

2. **Total Books Completed:**
    - The system shall count the number of distinct books whose reading progress is currently at 100%.
    - Each book shall only be counted once.

3. **Total Reading Time:**
    - The system shall track the duration of each reading session using its start and end timestamps.
    - A reading session starts when the user opens a book and ends when the user leaves the Reading Page.
    - The system shall periodically update the session's end timestamp every 5 minutes to preserve the latest recorded reading time.
    - The system shall update the end timestamp one final time when the user leaves the Reading Page.
    - Time spent while the application is in the background shall be included in the reading session duration.
    - Total Reading Time is calculated by summing the durations of all recorded reading sessions.

4. **Total Reading Sessions:**
    - The system shall count the total number of reading session records belonging to the user.
    - Each time the user starts reading a book, a new reading session shall be created.

5. **Total Words Read:**
    - The system shall count words from reading pages that satisfy the minimum reading-time requirement.
    - The minimum reading time of a page depends on the number of words on it: **10 seconds per 100 words**, in proportion, with a **minimum of 3 seconds**. For example, 20 words require 3 seconds, 100 words require 10 seconds and 250 words require 25 seconds.
    - The words are those currently on screen, so the requirement follows the selected text size.
    - Time counts only while the page is visible in the foreground.
    - The same rule is used by the AI question system (UC-007), word counting, the 200-word habit requirement (UC-008) and the 500-word daily challenge (UC-014).
    - Words from a previously read page may be counted again if the user revisits the page and satisfies the minimum reading-time requirement.
    - The system shall accumulate the counted words in the corresponding reading session.

6. **Current Reading Streak:**
    - The system shall display the number of consecutive calendar days on which the user has fulfilled the applicable streak qualification requirement.
    - Streak qualification shall follow BR-002: Reading Streak Qualification.

7. **Longest Reading Streak:**
    - The system shall track the highest number of consecutive qualifying days achieved by the user.
    - The value shall be updated whenever the current reading streak exceeds the previously recorded longest streak.
    - Streak qualification shall follow BR-002: Reading Streak Qualification.

8. **Longest Reading Session:**
    - The system shall identify the longest individual reading session recorded for the user.
    - The value shall be calculated by retrieving the maximum session duration from the user's reading session records.
    - Session duration is calculated using the difference between the session's end and start timestamps.

## 4. Related Use Cases

- UC-004: Read eBook
- UC-005: Continue Reading
- UC-006: View Reading Progress
- UC-007: Answer AI-Generated Questions
- UC-008: Participate in 21-Day Habit Formation Mode
