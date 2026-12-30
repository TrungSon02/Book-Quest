# UC-011: Manage Reading Reminders

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-011 |
| Use Case Name | Manage Reading Reminders |
| Primary Actor | User |
| Goal | Remind users to maintain their reading habits through scheduled notifications. |
| Priority | Low |

## 2. Preconditions

- The user has successfully logged in.
- The user has granted notification permission for the application to deliver reminders.

## 3. Trigger

- The user accesses the reminder settings through Account Settings.
- The system reaches the user's scheduled reminder time.

## 4. Main Flows

### 4.1 Configure Reminder Time

1. The user accesses the reminder settings through Account Settings.
2. The system displays the current reminder time (default: 5:00 PM).
3. The user selects a new reminder time.
4. The system saves the selected time.
5. The new reminder time takes effect from the next scheduled reminder.

### 4.2 Send Scheduled Reminder

1. The system reaches the user's scheduled reminder time.
2. The system checks whether the user has already claimed their streak during the current calendar day.
3. If the user has already claimed their streak, the system skips that day's reminder.
4. Otherwise, the system checks the user's current reading streak.
5. The system randomly selects exactly one message from the corresponding predefined message list:
    - **Active Streak:** If the current streak is greater than zero, select a streak-related reminder.
    - **No Active Streak:** If the current streak is zero, select an encouraging message inviting the user to start a new reading quest.
6. The system sends the selected message as a standard Android notification.

### 4.3 Handle Reminder Notification

1. The user receives a reading reminder notification.
2. The user taps the notification.
3. The system opens the application directly to the Home Page.

## 5. Alternative Flows

- **User Has Already Claimed Their Streak:** If the user has already claimed their streak during the current calendar day, the system skips that day's reminder.
- **Notification Permission Denied:** If the user denies notification permission, the system does not send reminders.
- **Notification Permission Granted Later:** If the user later grants notification permission through Android Settings, reminders automatically resume using the previously selected reminder time.
- **User Changes Reminder Time:** The newly selected time takes effect from the next scheduled reminder. No immediate notification is sent.

## 6. Postconditions

### Successful Reminder Delivery

- A reminder notification is delivered at the scheduled time.
- The notification contains one randomly selected message from the appropriate message category.

### Reminder Skipped

- No notification is sent if the user has already claimed their streak that day or notification permission has not been granted.

### Reminder Time Updated

- The newly selected reminder time is saved and used for subsequent scheduled reminders.

## 7. Business Rules

- Reading reminders are enabled by default and cannot be disabled through the application.
- The default reminder time is 5:00 PM.
- Users can change the scheduled reminder time through Account Settings.
- Reminders are scheduled daily at the user's selected time.
- A reminder is skipped if the user has already claimed their streak during the current calendar day.
- The reminder behavior applies to both Normal Mode and 21-Day Habit Formation Mode.
- The reminder message is selected based on the user's current reading streak at the scheduled time.
- Exactly one message is randomly selected from the applicable predefined message list for each reminder.
- Notification permission is requested when the user first launches the application.
- Reminders are only delivered when notification permission is granted.
- Tapping a reminder notification opens the application directly to the Home Page.


## 8. Acceptance Criteria

### AC-1: Display Current Reminder Time
- **Given** the user accesses the reminder settings
- **When** the system displays the reminder configuration
- **Then** it shows the currently saved reminder time.
- **And** new users are assigned the default reminder time of 5:00 PM.

### AC-2: Update Reminder Time
- **Given** the user accesses the reminder settings
- **When** the user selects a valid new reminder time and saves it
- **Then** the system saves the selected time.
- **And** the new time takes effect from the next scheduled reminder without sending an immediate notification.

### AC-3: Prevent Invalid Reminder Time
- **Given** the user selects an invalid reminder time
- **When** the user attempts to save it
- **Then** the system prevents the invalid time from being saved.

### AC-4: Send a Reminder at the Scheduled Time
- **Given** notification permission is granted and the user has not claimed their streak during the current calendar day
- **When** the scheduled reminder time is reached
- **Then** the system sends one standard Android notification containing exactly one randomly selected message from the applicable predefined message list.

### AC-5: Skip Reminder After Streak Claim
- **Given** the user has already claimed their streak during the current calendar day
- **When** the scheduled reminder time is reached
- **Then** the system does not send a reminder notification.

### AC-6: Select Reminder Message Based on Current Streak
- **Given** the user has not claimed their streak during the current calendar day
- **When** the system prepares the scheduled reminder
- **Then** it selects a streak-related message if the current streak is greater than zero.
- **And** it selects an encouraging message if the current streak is zero.

### AC-7: Respect Notification Permission
- **Given** notification permission has not been granted
- **When** the scheduled reminder time is reached
- **Then** the system does not send a reminder notification.

### AC-8: Resume Reminders After Permission Is Granted
- **Given** notification permission was previously denied
- **When** the user grants permission through Android Settings
- **Then** reminders automatically resume using the previously saved reminder time.

### AC-9: Open Home Page from Reminder Notification
- **Given** the user receives a reading reminder notification
- **When** the user taps the notification
- **Then** the application opens or returns to the Home Page, regardless of whether the application was already running or closed.

### AC-10: Apply Reminders in Both Reading Modes
- **Given** the user is using either Normal Mode or 21-Day Habit Formation Mode
- **When** the scheduled reminder time is reached
- **Then** the system applies the same reminder rules regardless of the active mode.