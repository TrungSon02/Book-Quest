# Reading statistics: shared integration contract (Phase 5)

Baseline: master 9066b64, database v6; requires statistics phases 1–4.

## UC-006 weekly activity

- `ReadingStatisticsViewModel.state` continues to expose the eight all-time metrics.
- `weeklyState` independently exposes Loading, Success(WeeklyReadingActivity), or Error. Use `retryWeeklyActivity()` for calendar failures.
- The calendar is Monday–Sunday in the user's stored timezone, with a device-zone fallback for invalid timezone IDs (as in StreakRules). It refreshes when observed, when Room data changes, or when the local date changes (15-second polling while collected).
- In schema v7, the calendar counts `daily_activity` rows with `is_completed = 1`. The normal-mode RewardDao writes a completed row after a successful claim. Missing or incomplete days remain unqualified; today is pending until qualified, and future days are not missed. A protected streak day is not necessarily a qualified day.
- Do not claim or reset streaks or grant coins when the statistics screen is opened. Streak values are read from users; the shared streak owner must refresh state on app entry/resume and apply habit/streak-saver rules. Current master only implements normal-mode correct-answer qualification, so full BR-002 behavior is blocked on those features.

## Shared activity contract for UC-008 and UC-014 (proposed, not wired)

The tracker persists cumulative words and UTC start and end timestamps to `reading_sessions`. Statistics and recommendations derive elapsed duration from those timestamps. Word credits have no individual timestamps. The session has no durable finalization flag because `ended_at` also records periodic checkpoints.

Agree with feature owners on a transactional handoff before implementing the following:

| Event | Required payload | Consumer |
|---|---|---|
| Session started | unique session ID, user ID, book ID, UTC start instant, prior reading-progress existence/time before opening | Continue Reading daily challenge (previously started before assignment) |
| Qualified words | unique credit ID, session ID, user ID, book ID, word delta, UTC qualification instant, user's local qualification date | Habit stage 2 (200/day), word challenge (500/day) |
| Session completed | unique session ID, user ID, book ID, UTC end instant, final duration in seconds | 15-minute session challenge; checkpoints must NOT be treated as completion |

- Persist a word-credit ledger or atomically apply each credit to the shared daily-progress store together with session updates. Idempotency must survive write retries/process restart; cumulative session totals are not per-day deltas. If a session crosses midnight, attribute each credit to the user's local date at qualification, not to the session start day.
- Apply event updates only once. Do not grant streaks or coins directly from the statistics subsystem. Correct-answer qualification continues to belong to the existing reward/streak logic; initial habit-stage app-open events belong to app entry.
- Coordinate a Room migration and bundled database update if adding columns/tables. Do not rely on destructive migration. Do not fabricate old dated word events from aggregate session history.
- No schema changes or placeholder event callbacks were added in Phase 5. These cross-feature integrations require agreement and implementation by the shared feature owners; they are not complete merely because the calendar works.
