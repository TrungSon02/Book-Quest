
# UC-009: Earn Coins

## 1. Overview

| Field         | Description                                                  |
|---------------|--------------------------------------------------------------|
| Use Case ID   | UC-009                                                       |
| Use Case Name | Earn Coins                                                   |
| Primary Actor | User                                                         |
| Goal          | Allow users to earn coins by completing eligible activities. |
| Priority      | High                                                         |

## 2. Preconditions

- The user has successfully logged in.
- The user has an existing coin balance.

## 3. Trigger

The user successfully completes an activity that qualifies for a coin reward.

## 4. Main Flow

1. The user completes an activity that qualifies for a coin reward.
2. The system identifies the completed activity and determines the corresponding reward according to BR-003: Coin Reward Rules.
3. The system verifies that the user is eligible to receive the reward.
4. The system adds the earned coins to the user's coin balance.
5. The system records the transaction in the user's coin transaction history.
6. The system displays a small reward notification at the top of the screen, showing the number of coins earned and the reason.
7. The notification automatically disappears after a few seconds.

## 5. Alternative Flows

- **Reward Already Claimed:** If the user has already received the corresponding reward, the system prevents duplicate crediting.
- **Reward Requirements Not Fulfilled:** If the user does not satisfy the requirements for a reward, the system does not award coins.
- **Coin Balance Update Failure:** If the system cannot update the user's coin balance, it displays an appropriate error message and prevents duplicate transactions when retrying.

## 6. Postconditions

### Successful Coin Reward
- The user's coin balance is increased by the applicable reward amount.
- A transaction record is added to the user's coin transaction history.
- A temporary reward notification is displayed.

### Unsuccessful Reward
- The user's coin balance remains unchanged.
- No duplicate transaction is recorded.

## 7. Business Rules

- All coin reward amounts, eligibility conditions, reward limits, and transaction policies follow **BR-003: Coin Reward Rules**.

## 8. Acceptance Criteria

### AC-1: Award Coins for Eligible Activities
- **Given** the user has completed an activity that qualifies for a coin reward
- **When** the system verifies that the user is eligible
- **Then** the system awards the applicable number of coins according to BR-003.

### AC-2: Update Coin Balance
- **Given** the user is eligible for a coin reward
- **When** the reward is successfully processed
- **Then** the user's coin balance increases by the applicable reward amount.

### AC-3: Record Coin Transaction
- **Given** the user has successfully earned coins
- **When** the system processes the reward
- **Then** a transaction record containing the reward information is added to the user's coin transaction history.

### AC-4: Display Reward Notification
- **Given** the user has successfully earned coins
- **When** the reward is processed
- **Then** the system displays a temporary notification at the top of the screen showing the number of coins earned and the reason.

### AC-5: Automatically Dismiss Reward Notification
- **Given** a reward notification is displayed
- **When** a few seconds have passed
- **Then** the notification automatically disappears.

### AC-6: Prevent Duplicate Rewards

Given the user has already claimed a limited reward,
When the same reward is triggered again,
Then the system prevents the reward from being credited again.

And allows the user to earn separate rewards for distinct eligible activities according to BR-003.

### AC-7: Reject Ineligible Rewards
- **Given** the user has not fulfilled the requirements for a reward
- **When** the system evaluates the reward eligibility
- **Then** no coins are awarded and the user's coin balance remains unchanged.

### AC-8: Handle Coin Balance Update Failure
- **Given** the system cannot successfully update the user's coin balance
- **When** the reward transaction fails
- **Then** the system displays an appropriate error message, keeps the coin balance unchanged, and prevents duplicate transactions if the operation is retried.
