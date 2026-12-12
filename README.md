# EduNavigator · Project 2

EduNavigator is a cross-course learning assistant for COMP603 / ENSE600. Project 2 continues the submitted Java console version with a Swing desktop workspace and embedded Apache Derby storage accessed through JDBC.

## Run

Use JDK 17 or newer. Open `run.bat` on Windows or run `sh run.sh` on macOS/Linux. The first build downloads dependencies through Maven or the included Maven Wrapper.

```text
mvn clean package
java -jar target/edunavigator.jar
```

Derby automatically creates the database under `data/edunavigator`. The first launch installs the demonstration catalog, question bank, prerequisites, course notes and accounts. Data persists when you close and reopen the app.

| Role | Username | Password |
|---|---|---|
| Student | student | Group18-Demo |
| Teacher | teacher | Group18-Demo |

The demo buttons fill in these credentials. New desktop registrations create a student account. The GUI starts in English. The inherited bilingual console remains available through `java -jar target/edunavigator.jar --console`; it continues to use the Project 1 JSON repositories. The desktop starts with Derby demo data and maintains its own records.

## Main workflows

- Select a course and view attempts, accuracy, mastery and prerequisite gaps.
- Work through adaptive multiple-choice, true/false and short-answer practice with inline feedback.
- Create or complete a shared course study plan.
- Search course notes offline. Tutor settings let you configure a session key for DeepSeek or Kimi. With a key, the app supports cited answers, study suggestions, tutor history and teacher question generation. Account, practice, plan, graph and material functions run offline.
- Sign in as a teacher to add courses and topics, maintain prerequisite links, author all three question types, correct an authored question in place, import TXT/Markdown/PDF materials and view class progress.

## Architecture and tests

`DesktopMain` starts Swing. `DesktopWindow`, `LearningViews` and `TeachingViews` coordinate screen events. `DesktopServices` wires the Part 1 services to repository interfaces implemented by JDBC DAOs in `persistence`. `DatabaseManager` manages resource lifetime and transactions. Adaptive practice, mastery, question grading, graph validation and BM25 search reuse Part 1 logic.

```text
mvn test
mvn -Dtest=DerbyRepositoryTest,DesktopWorkflowTest,QuestionEditorTest test
```

The second command runs the Project 2 JUnit 4 tests. The full suite also runs the retained JUnit Jupiter tests. See [MARKER_GUIDE.md](MARKER_GUIDE.md) for a short walkthrough.

