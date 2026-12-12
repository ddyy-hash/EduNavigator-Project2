# Marking walkthrough

1. Open `run.bat` or run `sh run.sh`. Use JDK 17 or newer.
2. Select **Use student**, then **Sign in**. Leave **COMP603** active.
3. Open **Adaptive practice**. Try submitting an empty choice, then select an answer and submit. The first action gives feedback without counting an attempt. Open **Overview** to confirm the valid attempt appears.
4. Open **Learning path**. Select a topic and click **Show prerequisite gaps**. On **Materials & tutor**, search `dependency` to display passages with their source labels.
5. Sign out, then use the **teacher** account. In **Teaching workspace**, open **Class progress** to view the student's attempt. Open **Manage materials** to see course notes. The **Edit prerequisites** action will reject a reverse edge that would produce a cycle.
6. Close and restart the app. In the student overview, confirm the recorded attempt is still present.

In the **Question bank**, select **Add question** and change the question type. Multiple choice accepts one option per line and a one-based answer number. True/false shows a choice of truth values. Short answer accepts one keyword per line. An invalid choice number keeps the draft available for correction. Select an existing row and choose **Edit selected** to correct it; the question id stays the same, so recorded practice stays attached to it.

**Database evidence.** `DatabaseManager` starts an embedded Derby database directly through JDBC. `CourseDao`, `UserDao`, `PracticeDao`, `PlanDao`, `QuestionDao`, `PrerequisiteDao`, `DocumentDao`, `ChunkDao` and `HistoryDao` implement the Part 1 repository ports. See `DesktopServices.open` for composition and automatic initialization.

**Defect and regression.** The first Derby integration inferred an uninitialized database from empty tables. After a teacher deleted all sample notes, restarting the app restored them. The fix uses `bootstrap_state` and commits the seed together with its marker. Run:

```text
mvn -Dtest=DesktopWorkflowTest#deletedSampleMaterialsStayDeletedAfterRestart test
git log --oneline
```

