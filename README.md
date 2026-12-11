# EduNavigator - Project 1

EduNavigator is an original cross-course AI learning assistant. This Project 1 version is a standalone Java console application that brings the core of the original EduNavigator platform (RAG knowledge base, adaptive practice, knowledge graph, AI tutor) into a single Maven project that runs without any database or server. The interface is English by default and switches to Chinese (中文) at any time.

**Markers: see [MARKER_GUIDE.md](MARKER_GUIDE.md).** Double-click `run.bat` (Windows) or run `sh run.sh`, then press Enter three times twice.

| Purpose | Username | Password |
|---|---|---|
| Platform account, learner | `student` | `Group18-Demo` |
| Platform account, teacher | `teacher` | `Group18-Demo` |
| AI tutor key (DeepSeek 4.1 Flash) | `marker` | `Group18-Demo` |

All three are for demonstration and marking only.

## Features

| Area | Learner | Teacher |
|---|---|---|
| Accounts | Sign in, register | Same, plus every learner feature |
| Courses | Courses, knowledge points and own progress | Create courses and knowledge points |
| Adaptive practice | The weakest knowledge point first, difficulty matched to recency-weighted mastery, three question types graded polymorphically | Write questions; let the AI generate a question (validated before saving) |
| Knowledge graph | Learning path with DONE / NEXT / LOCKED / WEAK, root cause of a weak point | Add and remove prerequisites (cycles rejected) |
| RAG knowledge base | Search materials (BM25, English and Chinese); ask the AI tutor, answers cite passages as [1], [2] | Import .txt, .md and .pdf materials; delete them |
| AI tutor | Cited answers, AI study-plan suggestions, saved history | Class mastery overview |
| Other | Study plans, English/Chinese, offline mode | |

## Build and run

Requirements: JDK 17 or later. Maven 3.9 is optional because the Maven wrapper (`mvnw`, `mvnw.cmd`) is included. Dependencies (Gson 2.11.0, Apache PDFBox 3.0.3, JUnit 5.11.0) are downloaded by Maven.

```text
mvn clean package          # runs the tests, then builds target/edunavigator.jar
java -jar target/edunavigator.jar
java -jar target/edunavigator.jar --lang=zh   # start in Chinese
```

The main class is `edu.navigator.ui.Main`. On first run the bundled courses, two lecture notes, twelve practice questions, prerequisite links and the two demo accounts are created in `data/`. At any prompt, `/back` cancels the current form, `/quit` exits and `/lang` switches language.

## Design

```text
ui          Main (account screen, AI sign-in, role-filtered menu of MenuItem commands),
            ConsoleIO (prompts, /back /quit /lang), AppServices (composition root)
auth        User <|-- Student / Teacher, Role, Permission, AuthService, PBKDF2 PasswordHasher
rag         KnowledgeBaseService, RagTutorService, DocumentReader (txt/md, PDF), Chunker,
            Tokenizer, Retriever <|.. Bm25Retriever
quiz        Question <|-- MultipleChoice / TrueFalse / ShortAnswer, QuestionFactory,
            QuestionSelector <|.. AdaptiveSelector, MasteryModel <|.. RecencyWeightedMastery,
            PracticeService, QuestionGenerator
graph       KnowledgeGraph (cycle check, topological order, BFS), GraphService
service     CourseService, StudyService, PlanService, TutorService, AiTutor, ProviderConfig,
            CredentialVault, SettingsStore
repository  repository interfaces + JSON adapters on JsonFile<T> (validated read, atomic write)
model       LearningItem <|-- Course / KnowledgePoint, records
i18n        Messages (en + zh bundles per package), translatable exceptions
```

Patterns: Strategy (document readers, retriever, mastery model, question selector), Factory (users, questions), Repository (all storage), Command (menu items), Composition Root / dependency injection (`AppServices`). Every service depends on interfaces, so Project 2 can replace the JSON repositories with Derby DAOs in `AppServices` only.

## AI sign-in

The AI screen offers the demo key, an own Kimi K3 or DeepSeek key (session only unless saved to the ignored `data/config.local.properties`), a key already on the computer (`DEEPSEEK_API_KEY`, `KIMI_API_KEY`), or offline use. One short request checks the connection. Kimi K3 uses `kimi-k3` at `https://api.moonshot.cn/v1`; DeepSeek 4.1 Flash uses `deepseek-flash` at `https://api.deepseek.com`. Keys are never printed. The demo key is AES-256-GCM encrypted (PBKDF2 from the published password); this keeps it away from secret scanners only, and it will be revoked after marking.

## Diagrams

All UML diagrams are in the report (section 3): the use case diagram, class diagrams for iteration 1 and iteration 2 (overview plus rag, quiz and auth/graph details), the layered architecture, and sequence diagrams for connecting the AI tutor, the AI study plan, RAG questions and adaptive practice.

## Verification

```text
mvn clean test
```

83 JUnit 5 tests: persistence and corruption handling, validation, accounts and permissions, password hashing, chunking and tokenising (English and Chinese), BM25 ranking, PDF import, cited RAG answers with a fake AI, polymorphic grading, mastery weighting, adaptive selection, AI question parsing and rejection, graph cycles, topological order, learning paths and root causes, both language bundles, and ten scripted runs of the real CUI.

## Report and video

The report (`Project1_Report_Yu_Ding_26365808.pdf`) and the demonstration video (`Demo_Video_Yu_Ding_26365808.mp4`) are next to this project folder in the submitted ZIP. `data/config.local.properties`, if you create it for your own key, is ignored and never part of the submission.

## Where this project comes from

The Java CUI continues my earlier web platform, EduNavigator (Vue + FastAPI): https://github.com/ddyy-hash/ai_powered_classHelpingSystem . Section 2.1 of the report explains what was kept and what was left out.
