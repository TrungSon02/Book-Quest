# UC-012: Manage Account Settings

## 1. Overview

| Field | Description |
|---|---|
| Use Case ID | UC-012 |
| Use Case Name | Manage Account Settings |
| Primary Actor | User |
| Goal | Allow users to manage their account information, reading preferences, and access other account-related features. |
| Priority | Low |

## 2. Preconditions

- The user has successfully logged in.

## 3. Trigger

The user selects the Account icon from the bottom navigation bar.

## 4. Main Flows

### 4.1 View Account Page

1. The user selects the Account icon from the bottom navigation bar.
2. The system displays the Account Page containing:
   - Current coin balance at the top.
   - Account Information entry.
   - Reading Preferences entry.
   - Reading Statistics entry.
   - Shop entry.
   - Coin Transaction History entry.
   - Reading Reminder Settings entry.
   - Sign Out button at the bottom.

### 4.2 Update Basic Account Information

1. The user selects the Account Information entry on the Account Page.
2. The system asks the user to enter their current password.
3. The system verifies the password, then displays the Account Information page with the user's current username and email address.
4. The user edits one or more of the following fields:
   - Username.
   - Email.
   - Password.
5. The user selects the Save Changes button.
6. The system validates the updated information:
   - Username must be unique.
   - Email must have a valid format and be unique.
   - Password must contain at least 4 characters.
7. The system saves the updated account information.
8. The system displays a temporary success notification at the top of the screen.

### 4.3 Update Reading Preferences

1. The user selects the Reading Preferences entry, and the system displays the user's previously saved reading preferences:
   - Preferred genres.
   - English proficiency level.
   - 21-Day Habit Formation Mode status.
2. The user modifies one or more preferences.
3. The user selects the Continue button.
4. The system validates the updated preferences.
5. The system saves the updated preferences.
6. If the 21-Day Habit Formation Mode status changes:
   - **Disabled:** The system discards the user's current 21-Day program progress.
   - **Enabled:** The system starts a new 21-Day program from Day 1 of the Initial Stage.
7. The system displays a temporary success notification at the top of the screen.

### 4.4 Access Reading Statistics

1. The user selects the Reading Statistics entry.
2. The system opens the Reading Statistics page according to **UC-006: View Reading Progress**.

### 4.5 Access Shop

1. The user selects the Shop entry on the Account Page.
2. The system opens the Shop.
3. The Shop displays two categories:
   - App Skins.
   - Streak Savers.
4. The user can browse and purchase available items according to **UC-010: Redeem Rewards**.

### 4.6 Access Coin Transaction History

1. The user selects the Coin Transaction History entry.
2. The system opens the Coin Transaction History page according to **UC-013: View Coin Transaction History**.

### 4.7 Access Reading Reminder Settings

1. The user selects the Reading Reminder Settings entry.
2. The system opens the reminder settings according to **UC-011: Manage Reading Reminders**.

### 4.8 Sign Out

1. The user selects the Sign Out button at the bottom of the Account Page.
2. The system signs the user out of their account.
3. The system redirects the user to the Login Page.

## 5. Alternative Flows

- **Incorrect Current Password:** If the user enters an incorrect current password, the system displays an error message and does not open the Account Information page.
- **Duplicate Username:** If the updated username is already used by another account, the system displays an appropriate error message and does not save the changes.
- **Duplicate Email:** If the updated email is already used by another account, the system displays an appropriate error message and does not save the changes.
- **Invalid Email Format:** If the updated email format is invalid, the system displays an appropriate error message and does not save the changes.
- **Invalid Password:** If the new password contains fewer than 4 characters, the system displays an appropriate error message and does not save the changes.
- **No Account Information Changes:** If the user selects Save Changes without modifying any account information, the system does not perform an unnecessary update.
- **No Reading Preference Changes:** If the user selects Save Changes without modifying any reading preferences, the system does not perform an unnecessary update.
- **No Preferred Genre Selected:** If the user removes all selected genres, the system displays an appropriate error message and does not save the changes.
- **Account Update Failure:** If saving the updated account information fails, the system displays an error message and retains the previously saved information.
- **Reading Preference Update Failure:** If saving the updated reading preferences fails, the system displays an error message and retains the previously saved preferences.

## 6. Postconditions

### Successful Account Information Update

- The updated username, email, and/or password are saved in the database.
- The user remains logged in.
- A temporary success notification is displayed.

### Successful Reading Preference Update

- The updated reading preferences are saved in the database.
- Any changes to 21-Day Habit Formation Mode are handled according to UC-008.
- A temporary success notification is displayed.

### Successful Sign Out

- The user's session is terminated.
- The system redirects the user to the Login Page.

### Accessing Other Account Features

- The user is redirected to the corresponding page when selecting Reading Statistics, Shop, Coin Transaction History, or Reading Reminder Settings.

## 7. Business Rules

- Account information validation follows the constraints defined in **UC-001: Register/Login**.
- Changing the username, email, or password requires the user's current password for confirmation.
- Username and email must remain unique across all accounts.
- The new password must contain at least 4 characters.
- The user remains logged in after successfully changing their password.
- Reading preferences follow the rules defined in **UC-002: Manage Reading Preferences**.
- Users must select at least one preferred genre.
- Users must select one English proficiency level from A1, A2, B1, B2, C1, or C2.
- Changes to 21-Day Habit Formation Mode follow the rules defined in **UC-008: Participate in 21-Day Habit Formation Mode**.
- The current coin balance is displayed at the top of the Account Page.
- Reading Statistics are accessed through **UC-006: View Reading Progress**.
- The Shop contains App Skins and Streak Savers. Purchasing and applying these items follow **UC-010: Redeem Rewards**.
- Coin Transaction History is accessed through **UC-013: View Coin Transaction History**.
- Reading Reminder configuration follows **UC-011: Manage Reading Reminders**.
- The Sign Out button must be displayed at the bottom of the Account Page.

## 8. Acceptance Criteria

### AC-1: Display Account Page
- **Given** the user is logged in
- **When** the user selects the Account icon from the bottom navigation bar
- **Then** the system displays the Account Page with the current coin balance, Account Information, Reading Preferences, Reading Statistics, Shop, Coin Transaction History, Reading Reminder Settings, and Sign Out button.
- **And** the Sign Out button is displayed at the bottom of the page.

### AC-2: Display Basic Account Information
- **Given** the user is on the Account Page
- **When** the user selects Account Information and enters the correct current password
- **Then** the system displays the user's current username and email address.

### AC-3: Successfully Update Basic Account Information
- **Given** the user modifies their username, email, or password and has confirmed their current password
- **When** the user selects Save Changes and all updated information is valid
- **Then** the system saves the changes and displays a temporary success notification.
- **And** the user remains logged in.

### AC-4: Require Current Password for Account Changes
- **Given** the user is on the Account Page
- **When** the user selects Account Information
- **Then** the system requires the user's current password before showing the editable information.
- **And** if the password is incorrect, the system denies access and displays an error message.

### AC-5: Validate Updated Account Information
- **Given** the user submits modified basic account information
- **When** the updated information is invalid or conflicts with another account
- **Then** the system rejects the update and displays an appropriate error message.
- **And** the previously saved account information remains unchanged.
- **This includes:**
   - Username already used by another account.
   - Email already registered or in an invalid format.
   - New password containing fewer than 4 characters.

### AC-6: Avoid Unnecessary Account Updates
- **Given** the user has not modified any basic account information
- **When** the user selects Save Changes
- **Then** the system does not perform an unnecessary update.

### AC-7: Display Existing Reading Preferences
- **Given** the user is on the Account Page
- **When** the user selects Reading Preferences
- **Then** the system displays the user's saved preferred genres, English proficiency level, and 21-Day Habit Formation Mode status.

### AC-8: Successfully Update Reading Preferences
- **Given** the user modifies one or more reading preferences with valid values
- **When** the user selects Continue
- **Then** the system saves the updated preferences and displays a temporary success notification.

### AC-9: Validate Updated Reading Preferences
- **Given** the user submits modified reading preferences
- **When** no preferred genre is selected or the English proficiency level is invalid
- **Then** the system rejects the update, displays an appropriate error message, and retains the previously saved preferences.

### AC-10: Avoid Unnecessary Preference Updates
- **Given** the user has not modified any reading preferences
- **When** the user selects Continue
- **Then** the system does not perform an unnecessary update.

### AC-11: Handle 21-Day Mode Changes
- **Given** the user changes the 21-Day Habit Formation Mode setting
- **When** the updated preferences are successfully saved
- **Then** disabling the mode discards the current program progress.
- **And** enabling the mode starts a new program from Day 1 of the Initial Stage, according to UC-008.

### AC-12: Handle Update Failures
- **Given** the user submits valid changes to account information or reading preferences
- **When** the system fails to save the changes
- **Then** it displays an appropriate error message and retains the previously saved information.

### AC-13: Access Reading Statistics
- **Given** the user is on the Account Page
- **When** the user selects Reading Statistics
- **Then** the system opens the Reading Statistics page according to UC-006.

### AC-14: Access the Shop
- **Given** the user is on the Account Page
- **When** the user selects Shop
- **Then** the system opens the Shop displaying the App Skins and Streak Savers categories.

### AC-15: Access Coin Transaction History
- **Given** the user is on the Account Page
- **When** the user selects Coin Transaction History
- **Then** the system opens the transaction history page according to UC-013.

### AC-16: Access Reading Reminder Settings
- **Given** the user is on the Account Page
- **When** the user selects Reading Reminder Settings
- **Then** the system opens the reminder settings according to UC-011.

### AC-17: Successfully Sign Out
- **Given** the user is logged in and on the Account Page
- **When** the user selects Sign Out
- **Then** the system terminates the user's session and redirects to the Login Page.