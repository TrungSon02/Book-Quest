
# UC-014: Complete Daily Challenge

## 1. Overview

| Field         | Description                                                                                    |
|---------------|------------------------------------------------------------------------------------------------|
| Use Case ID   | UC-014                                                                                         |
| Use Case Name | Complete Daily Challenge                                                                       |
| Primary Actor | User                                                                                           |
| Goal          | Allow users to complete daily challenges and earn additional coins through reading activities. |
| Priority      | High                                                                                           |

## 2. Preconditions

- The user has successfully logged in.
- The user has an existing coin balance.

## 3. Trigger

The system assigns a daily challenge for the user, or the user performs an activity that contributes to the assigned challenge.

## 4. Main Flow

1. The system checks whether the user has an assigned challenge for the current local calendar date.
2. If no challenge has been assigned for the current date, the system randomly selects one challenge from the available challenge pool and assigns it to the user.
3. The system displays the assigned challenge on the Account Page, directly below the user's coin balance.
4. The challenge display includes:
    - Challenge name.
    - Current progress and required target.
    - Coin reward upon completion.
5. The user performs an activity related to the assigned challenge.
6. The system tracks the user's progress toward the challenge requirement.
7. The system updates the displayed challenge progress.
8. When the user fulfills the challenge requirement, the system marks the challenge as completed.
9. The system awards the assigned coin reward according to BR-003: Coin Reward Rules.
10. The system updates the user's coin balance and records the transaction.
11. The system displays a temporary reward notification.

## 5. Alternative Flows

- **Challenge Already Assigned:** If the user already has a challenge assigned for the current local calendar date, the system retrieves and displays the existing challenge instead of assigning another one.
- **Challenge Not Completed:** If the user does not fulfill the challenge requirement before the end of the assigned calendar date, the challenge expires without granting its reward.
- **Challenge Already Completed:** If the user has already completed the assigned challenge, the system keeps its completed status and prevents further progress or duplicate rewards.
- **Coin Reward Failure:** If the system cannot successfully process the challenge reward, it displays an appropriate error message and prevents duplicate transactions when retrying.

## 6. Postconditions

### Successful Challenge Completion
- The daily challenge is marked as completed.
- The user's coin balance is increased by the assigned reward.
- A transaction record is added to the user's coin transaction history.

### Uncompleted Challenge
- The challenge remains incomplete until the end of its assigned date.
- The challenge expires when the next local calendar date begins.
- No challenge reward is granted.

## 7. Business Rules

- Each user shall receive exactly one randomly selected daily challenge per local calendar date.
- The assigned challenge shall be displayed on the Account Page directly below the coin balance.
- The system shall track progress according to the assigned challenge's requirement.
- The available daily challenges include:
    - **Answer 3 Questions Correctly:** Correctly answer 3 comprehension questions.
    - **Continue Reading:** Start a reading session for a book the user had previously started reading before the challenge was assigned.
    - **Complete a 15-Minute Reading Session:** Complete one individual reading session lasting at least 15 minutes.
    - **Read at Least 500 Words:** Read at least 500 words that satisfy the minimum reading-time requirement.
- The same challenge may be randomly assigned to a user again on a later date.
- An incomplete challenge expires when the user's next local calendar date begins.
- A new challenge shall be assigned for the new local calendar date.
- Challenge rewards and coin transactions follow BR-003: Coin Reward Rules.

## 8. Acceptance Criteria

### AC-1: Assign One Daily Challenge
- **Given** the user has no challenge assigned for the current local calendar date
- **When** the system checks the user's daily challenge assignment
- **Then** the system randomly selects and assigns exactly one challenge from the available challenge pool.

### AC-2: Display Today's Challenge
- **Given** the user has an assigned daily challenge
- **When** the user opens the Account Page
- **Then** the system displays the challenge directly below the coin balance, including its name, current progress, required target, and coin reward.

### AC-3: Track Correctly Answered Questions
- **Given** the assigned challenge is Answer 3 Questions Correctly
- **When** the user correctly answers a comprehension question
- **Then** the system increases the challenge progress by one.
- **And** incorrect answers do not increase the progress.

### AC-4: Track Continued Reading
- **Given** the assigned challenge is Continue Reading
- **When** the user starts a reading session for a previously started book
- **Then** the system marks the challenge as completed.

### AC-5: Track a 15-Minute Reading Session
- **Given** the assigned challenge is Complete a 15-Minute Reading Session
- **When** the user completes an individual reading session lasting at least 15 minutes
- **Then** the system marks the challenge as completed.
- **And** time from multiple shorter sessions shall not be combined to fulfill this requirement.

### AC-6: Track Words Read
- **Given** the assigned challenge is Read at Least 500 Words
- **When** the user reads pages that satisfy the minimum reading-time requirement
- **Then** the system increases the challenge progress by the number of words read.
- **And** the challenge is completed when the progress reaches at least 500 words.

### AC-7: Award Challenge Reward
- **Given** the user has fulfilled the assigned daily challenge requirement
- **When** the system marks the challenge as completed
- **Then** the system awards the assigned coin reward according to BR-003.

### AC-8: Prevent Duplicate Challenge Rewards
- **Given** the user has already completed the assigned daily challenge
- **When** the same challenge completion is processed again
- **Then** the system prevents the reward from being credited again.

### AC-9: Expire Uncompleted Challenge
- **Given** the user has an incomplete daily challenge
- **When** the system checks the user's daily challenge assignment after the local calendar date changes
- **Then** the previous challenge is no longer active and expires without granting a reward.
- **And** the system assigns a new challenge for the current local calendar date.

### AC-10: Retrieve Existing Daily Challenge
- **Given** the user already has a challenge assigned for the current local calendar date
- **When** the user opens the Account Page or the system checks the daily assignment
- **Then** the system retrieves the existing challenge instead of assigning another one.

### AC-11: Handle Challenge Reward Failure
- **Given** the user has completed a daily challenge
- **When** the system fails to process the corresponding coin reward
- **Then** the system displays an appropriate error message and prevents duplicate transactions if the operation is retried.
