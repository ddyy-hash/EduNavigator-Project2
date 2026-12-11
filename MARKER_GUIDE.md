# EduNavigator - Marker Quick Start

Yu Ding, 26365808, Canvas Group 18. COMP603 / ENSE600 Project 1.

You only need **JDK 17 or later**. No database, Docker, API key or setup is needed. The program is in English by default; type `l` in the menu or `/lang` at any prompt for Chinese (中文).

## 1. Start

| How | Steps |
|---|---|
| Windows | Double-click `run.bat` |
| macOS / Linux | `sh run.sh` |
| Maven | `mvn clean package` then `java -jar target/edunavigator.jar` |
| IDE | Open the folder as a Maven project and run `edu.navigator.ui.Main` |

The first start builds the program once (Maven downloads Gson and PDFBox; about one minute). The included Maven wrapper is used if Maven is not installed.

## 2. Demonstration accounts (for marking only)

| Screen | Username | Password | What it gives |
|---|---|---|---|
| Sign in to EduNavigator | `student` | `Group18-Demo` | Learner menu (press Enter three times) |
| Sign in to EduNavigator | `teacher` | `Group18-Demo` | Learner menu plus teaching tools |
| Connect the AI tutor | `marker` | `Group18-Demo` | Bundled DeepSeek 4.1 Flash key (press Enter three times) |

Option 4 on the AI screen continues offline; everything except the three AI options works without internet.

## 3. Suggested five-minute check

As the **student** (Enter x3, then Enter x3):

| Enter | What you should see |
|---|---|
| `2`, Enter (COMP603), answer, `y` a few times | Adaptive practice: the weakest point first, difficulty matched to mastery, feedback and the new mastery % |
| `3` | Accuracy and recency-weighted mastery for every knowledge point |
| `4`, Enter | Learning path from the knowledge graph: `[DONE] [NEXT] [LOCKED] [WEAK]`, with the root cause of a weak point |
| `9`, Enter, `Liskov substitution` | BM25 search over the bundled lecture notes, with scores |
| `6`, Enter, `What is the dependency inversion principle?` | AI answer that cites the notes as `[1]`, followed by the numbered sources |
| `l`, `2`, then `1` | Everything, including course titles, now in Chinese |

Then `u` to switch user and sign in as the **teacher** (`1`, `teacher`, `Group18-Demo`):

| Enter | What you should see |
|---|---|
| `11`, Enter, a path to any .txt/.md/.pdf file | "Imported ...: n passages indexed"; it is now searchable with `9` |
| `15`, Enter, `1`, `SOLID`, `OOP` | Rejected: it would create a cycle (OOP is already before SOLID) |
| `16` | Write a multiple-choice, true/false or short-answer question |
| `17` | The AI writes a question; malformed replies are rejected, not saved |
| `18`, Enter | Class overview: each learner's average mastery and the class's weakest point |

Error handling to try: wrong password, unknown course ID, `Z` as a multiple-choice answer (not counted), `2026-13-40` as a date, `abc` as minutes, a missing file path. Each shows a message in the current language and returns to the menu. `/back` cancels a form, `/quit` exits from any prompt.

## 4. Tests

```text
mvn clean test
```

83 JUnit 5 tests, including ten scripted runs of the real menu (student and teacher flows, RAG answer with citations against a local fake AI server, wrong passwords, offline mode, Chinese, invalid input, restart persistence) and a PDF created and imported inside a test.

## 5. About the demo key and accounts

- The DeepSeek key is AES-256-GCM encrypted in `src/main/resources/demo-account.properties` and unlocked only with the published password. It is never printed or written to disk. It has a small prepaid balance and will be revoked after marking.
- The two platform accounts are created on first start in `data/users.json` with PBKDF2 password hashes; the plain password is never stored.
- Delete the `data/` folder to start again from the bundled sample data.
