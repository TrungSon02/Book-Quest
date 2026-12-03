# Book-Quest — Phase 2 local test package

UC-003: Browse Books | Personalized AI recommendation engine

This package is additive. It does not change HomePage, MainActivity, Room entities/DAOs, Gradle, the original Python prototype, or any GitHub branch. Phase 3 will connect the tested engine to Room and Compose. The actual MiniLM vectors are generated on your computer, not included in this package.

## 1. Safe workspace (Windows PowerShell)

Use the newer Android code on `master` as the test baseline. Keep your existing `feat/ai-recommendation` working directory untouched. From your existing local repository (replace the example path as needed):

```powershell
cd D:\Book-Quest
git status
git fetch origin
git worktree add -b test/ai-recommendation-phase2 D:\Book-Quest-phase2 origin/master
cd D:\Book-Quest-phase2
git restore --source origin/feat/ai-recommendation --worktree -- ai-recommendation
```

The last command restores the original Python prototype folder into the test worktree without committing it. If that test branch or directory already exists, use a new name/path or reuse the existing test worktree after checking its status. `git fetch` downloads references but does not push. No commit or push is needed. You can also use an existing local checkout of master, but do not overwrite unrelated work.

Extract the ZIP into `D:\Book-Quest-phase2` so `PHASE2_README.md`, `ai-recommendation/`, `app/` and `phase2-tests/` sit alongside `gradlew.bat`. There is no enclosing folder in the ZIP. Merge directories, do not replace directories. Check that `app/src/main/assets/database/bookquest.db` exists and that no same-name files would be overwritten.

## 2. Python environment and real model output

From the test repository root:

```powershell
py -3.12 -m venv ai-recommendation\.venv
.\ai-recommendation\.venv\Scripts\python.exe -m pip install -r ai-recommendation\requirements-phase2.txt
.\ai-recommendation\.venv\Scripts\python.exe ai-recommendation\generate_embeddings.py
```

The generator uses the actual Android database asset in read-only mode, downloads `sentence-transformers/all-MiniLM-L6-v2` if necessary (internet needed on first run), embeds title, author, description and genres, normalizes the vectors, then writes `app/src/main/assets/recommendation/book_embeddings.bin` atomically. The database is not modified. The output replaces only the existing generated embedding asset if present. First-run dependency and model downloads can be large. CPU is the default. To regenerate, rerun the last command. Optional `--db`, `--output`, `--batch-size`, `--device` and `--revision` flags are available. `--revision` lets you select a particular upstream model commit; the v1 asset records the model identifier, not the exact revision, so document that revision separately if using it.

## 3. Local tests (no Android emulator required)

Python unit tests, using synthetic SQLite data and vectors:

```powershell
.\ai-recommendation\.venv\Scripts\python.exe phase2-tests\test_generator.py
```

Expected: 4 tests, OK. Kotlin JVM checks require `java` and `kotlinc` (Kotlin CLI) on PATH. Check with `java -version` and `kotlinc -version`. Android Studio's Kotlin plugin does not necessarily install the standalone CLI. Official installation instructions: https://kotlinlang.org/docs/command-line.html

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\phase2-tests\Run-Phase2Tests.ps1
```

Expected: four Python tests and thirteen Kotlin checks. The script creates only temporary test artifacts outside the project and cleans them up. This is not a Gradle or Android build.

## 4. Preview actual recommendations locally

After generating the actual model embeddings and installing the Kotlin CLI, run:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\phase2-tests\Run-CatalogPreview.ps1
```

The preview reads the actual book/genre IDs and displays them. It asks for preferred genre IDs, CEFR level, completed book IDs, and whether AI is enabled. Use the displayed IDs, not assumed IDs from the prototype. Blank reading history simulates a new user. Enter `q` at the genre prompt to quit. Try different profiles and switch AI off; every book remains available. No actual user records are read or written. The preview shows semantic, genre, English-level and final scores for debugging. These are relevance scores, not probabilities. Test model quality manually with several distinct genres and histories; semantic similarity does not prove a user will like a book.

## 5. Implementation details

- `generate_embeddings.py`: Python + MiniLM, input is the Android SQLite asset, not the old SQL seed.
- `RecommendationModels.kt`: pure Kotlin domain data classes, independent of the eventual Room adapter.
- `EmbeddingStore.kt`: loads binary vectors, validates version, dimension, finite values, unit norm, IDs, and per-book SHA-256 of canonical embedded text. If the catalog changes, regenerate the asset. The hash covers title, author, description and genre names; English level is separately scored live and does not require re-embedding.
- `RecommendationEngine.kt`: 50% semantic, 30% genres, 20% English-level; missing user signals redistribute weights. With no history, genre/level become 60%/40%. Semantic = weighted mean cosine similarity, mapped from [-1,1] to [0,1]. Favorite=3, completed=2, reading=1, other=0 (favorite overrides status); duplicate book signals use maximum. Exclude a candidate's own history vector from its score; if it is the only historical book, score the candidate using the other available factors. Finished books are not removed from browse. Genre score = matching distinct genre IDs / candidate's genre count. Level compatibility = 1, .7, .3, or 0 depending on level distance. Unknown candidate metadata gets no credit when the corresponding user preference exists. Scores tie-break by case-insensitive title, then title and ID. Missing or mismatched embeddings fall back alphabetically. No signals with a valid store also sort alphabetically. Proposed weights and choices are not trained or empirically optimized.
- Binary format v1: `BQEM`, int32 version, int32 model identifier byte length, UTF-8 model name, int32 dimension, int32 count, then int64 book ID, 32-byte SHA-256, 384 float32 values for each book; big-endian. No runtime JSON or Android-specific dependencies. The maximum accepted count is 100,000; performance/memory at that scale have not been benchmarked. For the planned catalog of thousands, rank once on profile/catalog changes outside the main UI thread and reuse order on search/filter changes. Android should load `EmbeddingStore.load(context.assets.open("recommendation/book_embeddings.bin"))` inside error handling; a failed load passes null to the engine. Do not pass only filtered books as the full catalog; rank all catalog entries, then intersect with Room's search/filter results while preserving rank.

## 6. Verification status

Executed in the development environment: Python generator tests (4/4), Kotlin JVM tests (13/13), and the standalone catalog preview against a synthetic four-book database. Real model inference and the actual Android database binary were not run here. The GitHub connector exposed the database path/schema via source, not a locally materialized binary. The model dependency and weights were not available in this environment. The Windows PowerShell scripts were reviewed but not executed on Windows here. Android app compilation, login/reading-history integration, and real recommendation quality remain unverified. No GitHub write operation was performed.

Next: run the above local tests, generate actual embeddings, review sample results, then approve Phase 3. Keep test outputs local; no commit or push until you explicitly approve. When integrating, confirm canonical user/reading statuses with the team, use authenticated user IDs, and preserve existing Room search/filter logic.
