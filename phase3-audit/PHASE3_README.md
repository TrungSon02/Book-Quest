# Book-Quest UC-003 — audited Phase 3 local handoff

## Scope and version

Read-only repository review, November 30, 2026. Old master: `35d60b640796ab286072cdb994ad426c5ef18bd7`. New master: `578d7e56303d0f9c6ceb83cb39184bd46a24cd9e` (Splitting into viewmodel). The new master moved `HomePage.kt` to `ui/home/` and added its own `HomeViewModel`. This patch supports both reviewed layouts; on the new one it extends that existing ViewModel instead of adding a competing one. It preserves the existing UI, navigation, search/filter API and error states. It also treats `%` and `_` as literal search text instead of LIKE wildcards. No schema changes, no existing Phase 2 engine changes, no replacement of teammates' authentication, preference, reading, quiz or habit features. No commit, push or merge performed.

**Status:** implementation and offline audit complete for the UC-003 component; Android build/device verification and actual authenticated integration remain unverified. No Android SDK/emulator or direct network access in the audit environment. GitHub connection can read text sources, but refused the SQLite binary. Real 20-book MiniLM generation and the Kotlin catalog preview were previously demonstrated on the user's laptop. The database asset Git blob (`4f9dc73b31a771c366b73ab7a7657c38785dbae5`) is identical in both inspected master revisions, so the existing generated embedding asset should still match if the installed Room catalog and Phase 2 files have not changed.

## Install locally (only when ready)

Extract the archive into `D:\BookQuest-Dev\Book-Quest-phase2`, not your original project. It creates a `phase3-audit` folder. Keep your existing `app/src/main/assets/recommendation/book_embeddings.bin`.

```powershell
cd 'D:\BookQuest-Dev\Book-Quest-phase2'
```

If you applied the original Phase 3 package previously, and have not changed the installed files, restore it first:

```powershell
.\ai-recommendation\.venv\Scripts\python.exe .\phase3-package\apply_phase3.py --restore
```

Do not run restore if the first package was never applied. If the restore refuses due to later edits, keep those edits and reconcile manually; do not force overwrite. Then:

```powershell
.\ai-recommendation\.venv\Scripts\python.exe .\phase3-audit\apply_phase3.py --check
.\ai-recommendation\.venv\Scripts\python.exe .\phase3-audit\apply_phase3.py --apply
```

Expected `--check`: 11 files planned; no source files changed. The installer detects the reviewed layout, guards every modified source block, rejects conflicting new files, and creates byte-for-byte backups. Do not run apply twice. Do not commit the installer/backup, generated caches, virtual environments or mock fixtures indiscriminately. If `--check` fails, stop; the local source has changed. No destructive git command is used.

Optional local checks:

```powershell
$env:Path = 'C:\Program Files\Android\Android Studio\plugins\Kotlin\kotlinc\bin;' + $env:Path
powershell -NoProfile -ExecutionPolicy Bypass -File .\phase3-audit\tests\Run-Phase3Tests.ps1
.\gradlew.bat :app:assembleDebug
```

The first command script runs 4 SQLite tests and 8 pure Kotlin checks; the Gradle build is a separate pending real Android check. If an Android device is unavailable, a successful assembleDebug still provides compile/Room processing evidence but not runtime evidence. Use an emulator or physical device for eventual acceptance testing. Do not clear app data on a device with real user records.

To undo this package before editing installed files further:

```powershell
.\ai-recommendation\.venv\Scripts\python.exe .\phase3-audit\apply_phase3.py --restore
```

## Implementation behavior

- Full Room catalog is used for scoring and validating embedding IDs/metadata. Search/filter results are a subset ordered by the full ranking. No books are removed merely because they have already been read.
- AI defaults to on. With a valid user ID, preferred genre IDs, English level, user library and reading activity produce personalized rankings. With no history, available signals are reweighted. Guest and invalid/missing user profiles use alphabetical ordering. AI off gives the same matching books in alphabetical order.
- Queries are scoped to the current user; preference, library, session and progress changes flow into ranking. Only `user_library.status = COMPLETED` represents explicit whole-book completion; positive session or progress data indicates reading. A chapter at 100% is not a completed book.
- Missing/corrupt/stale embeddings cause alphabetical fallback, without hiding books. Database retrieval errors display an error and Retry. No results display the existing no-books message on the latest Home Page or equivalent message on the legacy layout.
- Existing book click callback opens the existing reader. Existing query/filter state stays per account while browsing and returning from the reader. The debug account panel uses explicitly created synthetic Room rows only in debug builds, never impersonates actual users, and is not authentication. No release demo functionality.

## Team merge contract (do not replace teammates' code)

- **UC-001 Register/Login:** `feat/register-login` has AuthRoute and `currentUserId`. On merge, preserve that branch's authentication and AccountTab and pass `userId = currentUserId` to the new HomePage. Do not introduce a second authentication state or use the demo route in real login. Update imports to `ui.home.HomePage` on the newer baseline. Keep reader navigation and per-user Home state; the login branch already owns login, logout and account routing. Do not simply overwrite its MainActivity with this demo integration.
- **UC-002 Preferences:** `feat/user-preferences` saves genres and level but has divergent `reading_goal`/`preferences_completed` schema fields. Agree on final UserEntity/Room migration before combining. UC-003 consumes `user_genres.genre_id` and `users.english_level`; don't add duplicate preferences tables. The habit setting is UC-002/008's responsibility.
- **UC-004 Read Ebook / UC-005 Continue Reading:** their reading route and Continue Your Quest section should remain owned by those features. Persist user-specific sessions/progress and explicit whole-book completion to existing Room tables. UC-003 observes them and does not write reading completion. The `if(1==2)` continue-reading placeholder is outside UC-003 and intentionally preserved.
- **UC-006 statistics / UC-008 habit formation:** share reading data; do not duplicate streak or daily goal calculations in the recommender.
- **UC-007 AI questions:** `feat/ai-quiz-research` documents Gemma/llama.cpp quiz research. Keep its content-generation model independent of MiniLM embeddings. No recommendation calls to that model.
- **UC-009–013 coins/rewards/reminders/account/history:** separate features; preserve account/settings navigation. UC-010 locked-book purchases require a future agreed book click policy when that feature is integrated, rather than silently bypassing its purchase requirement. UC-003 currently follows its specified direct reader navigation.

These are responsibilities documented by the use-case specifications and branch contents, not verified person-by-person sprint assignments. The visible GitHub issues did not supply a task roster.

## Actual audit evidence

- 4 Python generator tests and 13 Kotlin Phase 2 checks passed (using the corrected Windows-safe fixture; no MiniLM download in this run).
- 4 SQLite query checks passed against both installer layouts; 8 Phase 3 JVM checks passed using artificial embeddings.
- New master ViewModel source was reconstructed from fetched text and verified against Git blob `b37d69cf545190911b89a93916817ff97858e223`; after applying the audited patch it compiled with the actual Phase 2 engine and new repository against mocked Android/Room/lifecycle APIs and real JVM coroutines. 11 reactive checks passed: default AI, different accounts, guest, filter subset, AI off, empty search, preference change, history change, database retry, stale catalog fallback, missing asset fallback. The first history assertion had an incorrect expected order; recalculation from the defined weighted scoring corrected the test expectation; no ranking algorithm change was required.
- Installer check/apply/restore and restore conflict protection tested on minimal source-anchor fixtures for both layouts; not on a cloned complete Android repository. The user's local `--check` is still needed before applying. No real Android framework, generated Room DAO or Compose test execution occurred.

For the team's final acceptance: build debug and release, launch Home after real login, verify two real users' preferences and real reading events, toggle AI, search by title and author, apply both filters, verify no results and database error states, select a book and return preserving browsing state, and test missing embeddings in an isolated build. Confirm Room asset schema validation and that release contains no debug demo creation. Check performance on a real device with a larger catalog. Until these pass, do not mark end-to-end UC-003 as fully verified.
