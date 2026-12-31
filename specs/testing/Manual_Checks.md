# Manual checks

ACs with no automated test yet. Run these on a device before merging a change that affects them.
When an AC gets an automated test, delete its line here.

- UC-001/AC-2: Log in with a new account (Preference Page opens), then with a configured one (Home opens).
- UC-002/AC-1: Open Preferences. Genres, levels A1 to C2 and the habit toggle are shown.
- UC-002/AC-2: Register a new user. The habit toggle starts on.
- UC-002/AC-5: Submit with no genre, then with no level. An error shows and nothing is saved.
- UC-002/AC-6: With a debugger, make saving preferences throw. An error shows, old values remain, retry works.
- UC-003/AC-1: Open Home. Books are shown and AI Recommendations is on.
- UC-003/AC-5: Search by title and by author, then for nonsense (empty message).
- UC-003/AC-6: Filter by genre, level and both. Check the empty message.
- UC-003/AC-7: Combine a search with filters.
- UC-003/AC-8: Open an unlocked book (reader) and a locked one (purchase dialog).
- UC-004/AC-1: Open a new book (loading, then first page) and a started one (saved page).
- UC-004/AC-2: Pick another chapter. Its first page opens.
- UC-005/AC-3: With a new account, Home has no Continue Your Quest section.
- UC-005/AC-4: Change page and text size, leave, reopen from Continue Your Quest. Both are restored.
- UC-005/AC-5: Change page or text size, wait a second, close the app, reopen. The change is kept.
- UC-005/AC-6: Turn a page and press Back at once. Reopen: the latest page is there.
- UC-005/AC-9: Clear a book's progress and reopen it. It starts at Chapter 1, Page 1, default size.
- UC-007/AC-3: Skip part of a passage. Its question does not appear.
- UC-007/AC-4: Turn a new page too quickly. The passage and its question are discarded.
- UC-007/AC-5: Trigger several questions. Each has four options and one correct answer.
- UC-007/AC-12: Complete a passage, do not answer, skip a later page. The question stays.
- UC-008/AC-1: With habit mode on, open Account. Stage and day are shown.
- UC-009/AC-4: Earn coins. A notification shows the amount and reason.
- UC-009/AC-5: The notification disappears after a few seconds.
- UC-011/AC-1: Open reminder settings. A new user sees 17:00.
- UC-011/AC-3: Try to enter an invalid time. The picker does not allow it.
- UC-011/AC-5: Claim today's streak, set a reminder two minutes ahead. No notification.
- UC-011/AC-6: With streak 0 and above 0, compare the reminder messages.
- UC-011/AC-7: Deny notification permission. No notification.
- UC-011/AC-8: Grant it in Android Settings. Reminders resume at the saved time.
- UC-011/AC-9: Tap a reminder with the app open, then closed. The app opens.
- UC-011/AC-10: Repeat UC-011/AC-4 in habit mode.
- UC-012/AC-2: Open Account information with the correct password. Username and email show.
- UC-012/AC-3: Change each field and save. Success shows and you stay logged in.
- UC-012/AC-4: Enter a wrong password. Access is denied with an error.
- UC-012/AC-7: Open Reading preferences. Saved values are shown.
- UC-012/AC-9: Remove all genres and continue. An error shows and old values remain.
- UC-012/AC-10: Continue without changes. Nothing is updated.
- UC-013/AC-2: Each transaction shows its details as listed in UC-013.
- UC-013/AC-3: A new account sees the empty history message.
- UC-013/AC-4: With a debugger, make loading history throw. An error shows.
