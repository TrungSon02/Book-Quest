# UC-007: Answer AI-Generated Questions

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-007 |
| Use Case Name | Answer AI-Generated Questions |
| Primary Actor | User |
| Goal | Allow users to answer AI-generated comprehension questions about content they have read. |
| Priority | High |

### Terms

- **Passage:** The current page plus as many following eligible pages as needed to reach at least 200 words. It is fixed when created; changing the text size does not change its content.
- **Valid read:** The page was visible for at least its minimum reading time before the user advanced from it.
- **Minimum reading time:** 10 seconds per 100 words on the page, in proportion, and at least 3 seconds (BR-004).
- **Skip:** The user advances past a page that has not been validly read before.
- **Completed passage:** Every part of the passage has been validly read.

## 2. Preconditions

- The user has successfully logged in.
- The user is on the Reading Page.
- The selected book's content is available.

## 3. Trigger

- **Generation:** A new passage begins on the Reading Page.
- **Display:** The user clicks the Next Page button and a question for a completed passage is ready.

## 4. Main Flow

1. The system forms a passage starting from the current page.
2. The system queues the passage for the AI model in the background. Requests are processed one at a time. The user can keep reading while the question is generated.
3. The system tracks how long each page is visible.
4. When the user clicks Next Page after a valid read, the system records that page's part of the passage as read.
5. When the whole passage has been read, the passage is completed, and the next passage begins at the first unread eligible page after it.
6. The AI model generates a multiple-choice comprehension question containing:
   - One question.
   - Four answer options (A, B, C, D).
   - Exactly one correct answer.
7. When the user clicks Next Page and the question of a completed passage is ready, the system displays it in a pop-up in the center of the Reading Page. This is normally the click that leaves the passage's last page.
8. The user selects one answer and submits it.
9. The system evaluates the answer, shows the correct answer, and indicates whether the user's answer was correct or incorrect.
10. The user selects Continue Reading to close the pop-up and resume reading.

## 5. Alternative Flows

- **Last Page of the Book:** There is no next page, so the page is recorded as read after its minimum reading time. If a question is ready, it is shown on that page.
- **Question Not Ready:** If the passage is completed before its question is ready, the user continues reading. The question is shown on the first Next Page click after it becomes ready.
- **Page Skipped:** If the user skips a page of an unfinished passage, the system discards that passage, stops its generation, and begins a new passage from the page the user lands on.
- **Jump Ahead:** Jumping forward past unread parts of the passage, for example with the chapter selector, is treated as a skip.
- **Going Back or Rereading:** Going back, or advancing quickly through pages already validly read, does not reset anything.
- **Completed Passages Are Kept:** A later skip does not discard the question of a completed passage.
- **Not Enough Words:** If fewer than 200 eligible unread words remain in the book, no passage is formed and no question is generated.
- **Question Generation Failure:** The system shows a brief message that does not interrupt reading, keeps the passage, and retries later.
- **Leaving the Reading Page:** While the app stays running, the system keeps reading progress toward the passage and any unanswered questions for when the user returns to the book. A generation that was interrupted starts again.
- **Question Answered:** The user cannot retry the same question.
- **Non-Reading Pages:** Table of Contents, Copyright, Preface and Foreword pages are not included in passages.

## 6. Postconditions

### Successful Question Generation and Submission
- The user has submitted an answer to the question.
- The correct answer and the user's result have been displayed.
- The passage is not used for another question.
- The user can continue reading.

### Page Skipped
- The unfinished passage and its question are discarded.
- A new passage has begun.

### Question Generation Failure
- The user can continue reading.
- The passage and the reading progress toward it are preserved.

## 7. Business Rules

- The minimum reading time is **10 seconds per 100 words** on the page, in proportion, with a **minimum of 3 seconds**, the same rule used by reading statistics (BR-004).
- Reading time counts only while the page is visible in the foreground.
- A question is shown only after its whole passage has been validly read, even if it was generated earlier.
- Content already validly read is not counted or used for a question again during the same app run.
- At most one passage is unfinished at a time. Several completed passages may be waiting for their questions.
- Waiting questions are shown one at a time, oldest first.
- Stopping a generation must cancel it on the question service as well as in the app.
- The app waits at least 5 minutes for a generation before treating it as failed. Generation typically takes about 2 minutes.
- Rewards for correct answers follow BR-003. Streak qualification follows BR-002.

## 8. Acceptance Criteria

### AC-1: Record Eligible Reading Content

Given the user is reading an eligible page of the passage,
When the user selects Next Page after at least the page's minimum reading time,
Then the system records that page's content as read.

### AC-2: Generate Question in Advance

Given a new passage of at least 200 words has begun,
When the passage is formed,
Then the system queues it for the AI model in the background, processing one request at a time
And the user can continue reading without waiting.

### AC-3: Show Question Only After the Passage Is Read

Given the question has been generated but part of its passage has not been validly read,
When the user selects Next Page,
Then the system does not display the question.

### AC-4: Reset After Insufficient Reading Time

Given the passage is unfinished,
When the user advances from a page not previously read before its minimum reading time has passed,
Then the system discards the passage and its question
And stops any generation still running for it
And begins a new passage from the page the user lands on.

### AC-5: Generate a Valid Multiple-Choice Question

Given a passage has been sent to the AI model,
When the model successfully generates a question,
Then the question has exactly four answer options (A, B, C, D)
And exactly one correct answer.

### AC-6: Display Generated Question

Given a passage is completed and its question is ready,
When the user selects Next Page,
Then the system displays the question in a pop-up centered on the Reading Page.

### AC-7: Submit Answer and Display Result

Given a generated question is displayed,
When the user selects one answer and submits it,
Then the system evaluates the answer
And displays the correct answer
And indicates whether the user's answer was correct or incorrect
And prevents the user from answering the same question again.

### AC-8: Continue Reading After Answering

Given the user has submitted an answer and viewed the result,
When the user selects Continue Reading,
Then the system closes the pop-up
And removes the question
And allows the user to continue reading.

### AC-9: Handle Question Generation Failure

Given a passage has been sent to the AI model,
When the model fails to return a valid question,
Then the system displays a brief message that does not interrupt reading
And preserves the passage and the reading progress toward it
And retries generation later.

### AC-10: Show a Late Question

Given a passage was completed before its question was ready,
When the question becomes ready and the user next selects Next Page,
Then the system displays the question.

### AC-11: Do Not Reset on Rereading

Given the passage is unfinished,
When the user goes back, or advances quickly through pages already validly read,
Then the system preserves the passage and its generation.

### AC-12: Keep Questions for Completed Passages

Given a passage is completed and its question has not been answered,
When the user skips a later page,
Then the system keeps the completed passage's question.

### AC-13: Exclude Non-Reading Pages

Given the book contains Table of Contents, Copyright, Preface or Foreword pages,
When the system forms a passage,
Then content from those pages is not included.
