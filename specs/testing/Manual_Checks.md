# Manual checks

ACs with no automated test yet. Run these on a device before merging a change that affects them.
When an AC gets an automated test, delete its line here.

- UC-005/AC-5: Change page or text size, wait a second, close the app, reopen. The change is kept.
- UC-007/AC-5: Trigger several questions. Each has four options and one correct answer.
- UC-009/AC-4: Earn coins. A notification shows the amount and reason.
- UC-011/AC-3: Try to enter an invalid time. The picker does not allow it.
- UC-011/AC-7: Deny notification permission. No notification.
- UC-011/AC-8: Grant it in Android Settings. Reminders resume at the saved time.
- UC-011/AC-9: Tap a reminder with the app open, then closed. The app opens.
- UC-012/AC-3: Change each field and save. Success shows and you stay logged in.
- UC-013/AC-2: Each transaction shows its details as listed in UC-013.
- UC-013/AC-4: With a debugger, make loading history throw. An error shows.
