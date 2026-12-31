# Book Quest — Traceability Matrix

## 1. Purpose

This document connects Book Quest's Business Requirements (BR), Use Cases (UC), and Acceptance Criteria (AC).

The traceability chain is:

**Business Requirement (BR) ↔ Use Case (UC) ↔ Acceptance Criteria (AC)**

- Each BR identifies the use cases that implement its business goals and rules.
- Each UC identifies the BRs that justify its behavior.
- Each AC provides a verifiable condition for the behavior described by its UC.

AC references use the format `UC-XXX / AC-N`.

## 2. Business Requirement to Use Case Traceability

### BR-001: Book Quest Application

BR-001 defines the overall product scope and goals. Its requirements are realized through the following use cases.

| Business Requirement Area            | Related Use Cases                                                                                                                                                 | Relevant Acceptance Criteria                                                                     |
|--------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------|
| User accounts                        | UC-001: Register / Log in; UC-012: Manage Account Settings                                                                                                        | UC-001 / AC-1–AC-10; UC-012 / AC-1–AC-5, AC-17                                                   |
| Reading preferences and settings     | UC-002: Manage Reading Preferences; UC-012: Manage Account Settings                                                                                               | UC-002 / AC-1–AC-6; UC-012 / AC-7–AC-12                                                          |
| eBook library and browsing           | UC-003: Browse Books                                                                                                                                              | UC-003 / AC-1–AC-8                                                                               |
| eBook reading                        | UC-004: Read eBook                                                                                                                                                | UC-004 / AC-1–AC-8                                                                               |
| Reading progress and continuation    | UC-005: Continue Reading; UC-006: View Reading Progress                                                                                                           | UC-005 / AC-1–AC-9; UC-006 / AC-1–AC-4                                                           |
| AI-generated comprehension questions | UC-007: Answer AI-Generated Questions                                                                                                                             | UC-007 / AC-1–AC-13                                                                               |
| 21-Day Habit Formation Mode          | UC-002: Manage Reading Preferences; UC-008: Participate in 21-Day Habit Formation Mode; UC-012: Manage Account Settings                                           | UC-002 / AC-2–AC-4; UC-008 / AC-1–AC-9; UC-012 / AC-7–AC-12                                      |
| Coin rewards and redemption          | UC-009: Earn Coins; UC-010: Redeem Rewards; UC-013: View Coin Transaction History; UC-014: Complete Daily Challenge                                               | UC-009 / AC-1–AC-8; UC-010 / AC-1–AC-16; UC-013 / AC-1–AC-5; UC-014 / AC-1–AC-11                 |
| AI book recommendations              | UC-002: Manage Reading Preferences; UC-003: Browse Books                                                                                                          | UC-002 / AC-1–AC-4; UC-003 / AC-1–AC-8                                                           |
| Reading reminders                    | UC-011: Manage Reading Reminders                                                                                                                                  | UC-011 / AC-1–AC-10                                                                              |
| Reading streak tracking              | UC-008: Participate in 21-Day Habit Formation Mode; UC-009: Earn Coins; UC-010: Redeem Rewards; UC-011: Manage Reading Reminders; UC-012: Manage Account Settings | UC-008 / AC-1–AC-9; UC-009 / AC-1–AC-8; UC-010 / AC-9–AC-11; UC-011 / AC-4–AC-10; UC-012 / AC-11 |

BR-001 is the high-level product requirement. More specific business rules are traced through BR-002, BR-003, and BR-004 below.

### BR-002: Reading Streak Qualification

| Business Rule                                       | Related Use Cases                                                                                             | Relevant Acceptance Criteria                               |
|-----------------------------------------------------|---------------------------------------------------------------------------------------------------------------|------------------------------------------------------------|
| Daily qualification in Normal Mode and 21-Day Mode  | UC-004: Read eBook; UC-007: Answer AI-Generated Questions; UC-008: Participate in 21-Day Habit Formation Mode | UC-004 / AC-1–AC-8; UC-007 / AC-1–AC-13; UC-008 / AC-1–AC-9 |
| Current and longest streak calculation              | UC-006: View Reading Progress; UC-008: Participate in 21-Day Habit Formation Mode                             | UC-006 / AC-1–AC-2; UC-008 / AC-1–AC-9                     |
| Streak Saver purchase and availability              | UC-010: Redeem Rewards                                                                                        | UC-010 / AC-9, AC-12–AC-15                                 |
| Automatic Streak Saver consumption and notification | UC-010: Redeem Rewards; UC-011: Manage Reading Reminders                                                      | UC-010 / AC-10–AC-11; UC-011 / AC-4–AC-8                   |

### BR-003: Coin Reward Rules

| Business Rule                        | Related Use Cases                                                                                                  | Relevant Acceptance Criteria                                                                   |
|--------------------------------------|--------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------|
| Reading streak rewards               | UC-008: Participate in 21-Day Habit Formation Mode; UC-009: Earn Coins                                             | UC-008 / AC-1–AC-9; UC-009 / AC-1–AC-8                                                         |
| Correct-answer rewards               | UC-007: Answer AI-Generated Questions; UC-009: Earn Coins                                                          | UC-007 / AC-7–AC-8; UC-009 / AC-1–AC-8                                                         |
| 21-Day program completion reward     | UC-008: Participate in 21-Day Habit Formation Mode; UC-009: Earn Coins                                             | UC-008 / AC-8–AC-9; UC-009 / AC-1–AC-8                                                         |
| Daily Challenge rewards              | UC-014: Complete Daily Challenge; UC-009: Earn Coins                                                               | UC-014 / AC-1–AC-11; UC-009 / AC-1–AC-8                                                        |
| Reward accumulation and coin balance | UC-009: Earn Coins; UC-010: Redeem Rewards; UC-012: Manage Account Settings                                        | UC-009 / AC-1–AC-8; UC-010 / AC-1–AC-16; UC-012 / AC-1                                         |
| Coin transaction history             | UC-009: Earn Coins; UC-010: Redeem Rewards; UC-013: View Coin Transaction History; UC-012: Manage Account Settings | UC-009 / AC-2–AC-3; UC-010 / AC-2, AC-4, AC-9, AC-13–AC-15; UC-013 / AC-1–AC-5; UC-012 / AC-15 |
| Reward notifications                 | UC-009: Earn Coins                                                                                                 | UC-009 / AC-4–AC-5                                                                             |

### BR-004: Reading Statistics

| Statistic / Requirement                 | Related Use Cases                                                                                                                            | Relevant Acceptance Criteria                                         |
|-----------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------|
| Total books started and completed       | UC-004: Read eBook; UC-005: Continue Reading; UC-006: View Reading Progress                                                                  | UC-004 / AC-1–AC-8; UC-005 / AC-1–AC-9; UC-006 / AC-1                |
| Total reading time and reading sessions | UC-004: Read eBook; UC-006: View Reading Progress                                                                                            | UC-004 / AC-1, AC-8; UC-006 / AC-1                             |
| Total words read                        | UC-004: Read eBook; UC-007: Answer AI-Generated Questions; UC-008: Participate in 21-Day Habit Formation Mode; UC-006: View Reading Progress | UC-004 / AC-1–AC-8; UC-007 / AC-1–AC-4; UC-008 / AC-3; UC-006 / AC-1 |
| Current and longest reading streak      | UC-008: Participate in 21-Day Habit Formation Mode; UC-006: View Reading Progress                                                            | UC-008 / AC-1–AC-9; UC-006 / AC-1–AC-2                               |
| Longest reading session                 | UC-004: Read eBook; UC-006: View Reading Progress                                                                                            | UC-004 / AC-1, AC-8; UC-006 / AC-1                                   |
| Current-week reading activity           | UC-004: Read eBook; UC-006: View Reading Progress                                                                                            | UC-004 / AC-1–AC-8; UC-006 / AC-2                                    |
| Access to reading statistics            | UC-012: Manage Account Settings; UC-006: View Reading Progress                                                                               | UC-012 / AC-13; UC-006 / AC-1–AC-4                                   |

## 3. Use Case to Business Requirement Traceability

This table provides the reverse lookup: starting from a use case, identify the business requirements it supports.

| Use Case | Related Business Requirements |
|---|---|
| UC-001: Register / Log in | BR-001 |
| UC-002: Manage Reading Preferences | BR-001 |
| UC-003: Browse Books | BR-001 |
| UC-004: Read eBook | BR-001, BR-002, BR-004 |
| UC-005: Continue Reading | BR-001, BR-004 |
| UC-006: View Reading Progress | BR-001, BR-002, BR-004 |
| UC-007: Answer AI-Generated Questions | BR-001, BR-002, BR-003, BR-004 |
| UC-008: Participate in 21-Day Habit Formation Mode | BR-001, BR-002, BR-003, BR-004 |
| UC-009: Earn Coins | BR-001, BR-002, BR-003 |
| UC-010: Redeem Rewards | BR-001, BR-002, BR-003 |
| UC-011: Manage Reading Reminders | BR-001, BR-002 |
| UC-012: Manage Account Settings | BR-001, BR-002, BR-003, BR-004 |
| UC-013: View Coin Transaction History | BR-001, BR-003 |
| UC-014: Complete Daily Challenge | BR-001, BR-003, BR-004 |

## 4. Acceptance Criteria Traceability Convention

Acceptance Criteria are maintained inside their corresponding Use Case documents. Their unique references are formed by combining the Use Case ID and AC number.

Examples:

- `UC-001 / AC-1` — Successful Login
- `UC-007 / AC-7` — Submit Answer and Display Result
- `UC-014 / AC-8` — Prevent Duplicate Challenge Rewards

Use these references when creating implementation tasks, test cases, bug reports, and code review descriptions.

Recommended test naming convention:

`UC-XXX-AC-N_<short_test_description>`

Example:

`UC-007-AC-7_submit_correct_answer_awards_coins`

Each Acceptance Criterion should eventually have at least one corresponding test. A test should identify the AC it verifies, and an implementation task or code change should identify the relevant UC.

## 5. Maintenance Rules

1. When a new BR is added or an existing BR changes, update its Related Use Cases mapping in this document.
2. When a UC is added or its behavior changes, update both Sections 2 and 3.
3. When an AC is added, removed, or renumbered, update the affected AC references in this document.
4. Do not create duplicate copies of AC descriptions here. The UC document remains the source of truth for the full AC text.
5. If an AC supports more than one BR, list it under each applicable BR.
6. Keep this matrix synchronized with the approved BR and UC documents.
