package edu.navigator.ui;

import edu.navigator.auth.Permission;
import edu.navigator.auth.Role;
import edu.navigator.auth.User;
import edu.navigator.graph.PathStep;
import edu.navigator.graph.Prerequisite;
import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;
import edu.navigator.model.*;
import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.GradeResult;
import edu.navigator.quiz.MultipleChoiceQuestion;
import edu.navigator.quiz.Question;
import edu.navigator.quiz.QuestionRecord;
import edu.navigator.quiz.QuestionType;
import edu.navigator.rag.Document;
import edu.navigator.rag.RagAnswer;
import edu.navigator.rag.SearchHit;
import edu.navigator.service.*;
import edu.navigator.ui.ConsoleIO.Cancelled;
import edu.navigator.ui.ConsoleIO.EndSession;
import edu.navigator.ui.ConsoleIO.LanguageChanged;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

/**
 * Thin CUI adapter. Screens read input and print translated text; every rule lives in a service.
 * Menu entries are commands filtered by the signed-in user's role.
 */
public final class Main {
    /**
     * Demonstration only: published in the README, marker guide and report so the marker can sign in
     * without any setup. It unlocks the bundled DeepSeek key (see CredentialVault). Not a real password.
     */
    static final String DEMO_PASSWORD = "Group18-Demo";

    private final ConsoleIO io;
    private final AppServices app;
    private final CredentialVault vault;
    private final List<MenuItem> menu;
    private User user;
    private AiTutor tutor;
    private String provider;
    private String accountKey = "account.offline";
    private Object[] accountArgs = {};

    Main(Path dataDir, ConsoleIO io, Map<String, String> environment, CredentialVault vault) throws IOException {
        this.io = io;
        this.vault = vault;
        this.app = AppServices.create(dataDir, environment);
        provider = environment.getOrDefault("AI_PROVIDER", "deepseek").toLowerCase(Locale.ROOT);
        if (!provider.equals("k3")) provider = "deepseek";
        Language start = Language.parse(environment.get("EDUNAVIGATOR_LANG")).or(app.settings()::language).orElse(Language.EN);
        applyLanguage(start);
        io.onLanguageCommand(console -> chooseLanguage());
        menu = buildMenu();
    }

    public static void main(String[] args) {
        ConsoleIO io = ConsoleIO.forTerminal();
        Map<String, String> environment = new HashMap<>(System.getenv());
        for (String arg : args) if (arg.startsWith("--lang=")) environment.put("EDUNAVIGATOR_LANG", arg.substring(7));
        try { new Main(Path.of("data"), io, environment, CredentialVault.bundled()).run(); }
        catch (IOException ex) { io.say("app.dataError", ex); }
    }

    void run() {
        io.say("app.title");
        io.say("app.hint");
        try {
            accountScreen();
            signInScreen();
        } catch (EndSession ex) { io.say("app.goodbye"); return; }
        boolean running = true;
        while (running) {
            List<MenuItem> visible = visibleMenu();
            printMenu(visible);
            try {
                String choice = io.ask("menu.choose").toLowerCase(Locale.ROOT);
                switch (choice) {
                    case "s" -> signInScreen();
                    case "u" -> { accountScreen(); signInScreen(); }
                    case "l" -> chooseLanguage();
                    case "h" -> io.say(user.role() == Role.TEACHER ? "help.teacher" : "help.student");
                    case "0" -> running = false;
                    default -> visible.stream().filter(m -> m.key().equals(choice)).findFirst()
                            .ifPresentOrElse(m -> safe(m.action()), () -> io.say("app.invalidChoice"));
                }
            } catch (EndSession ex) { running = false; }
            catch (Cancelled ex) { io.say("app.backToMenu"); }
            catch (LanguageChanged ex) { /* the menu is redrawn in the new language */ }
        }
        io.say("app.goodbye");
    }

    // ---- menu ---------------------------------------------------------------------------------

    private List<MenuItem> buildMenu() {
        return List.of(
                new MenuItem("1", "menu.section.learn", "menu.courses", null, this::listCourses),
                new MenuItem("2", "menu.section.learn", "menu.practice", Permission.PRACTISE, this::practiseAdaptive),
                new MenuItem("3", "menu.section.learn", "menu.progress", Permission.VIEW_OWN_PROGRESS, this::showProgress),
                new MenuItem("4", "menu.section.learn", "menu.path", Permission.VIEW_OWN_PROGRESS, this::showLearningPath),
                new MenuItem("5", "menu.section.learn", "menu.plans", Permission.VIEW_OWN_PROGRESS, this::plansMenu),
                new MenuItem("6", "menu.section.ai", "menu.ragAsk", Permission.ASK_TUTOR, this::askWithKnowledgeBase),
                new MenuItem("7", "menu.section.ai", "menu.aiPlan", Permission.ASK_TUTOR, this::generateAiPlan),
                new MenuItem("8", "menu.section.ai", "menu.history", Permission.ASK_TUTOR, this::showHistory),
                new MenuItem("9", "menu.section.kb", "menu.kbSearch", null, this::searchKnowledgeBase),
                new MenuItem("10", "menu.section.kb", "menu.kbList", null, this::listDocuments),
                new MenuItem("11", "menu.section.teach", "menu.kbImport", Permission.IMPORT_MATERIALS, this::importDocument),
                new MenuItem("12", "menu.section.teach", "menu.kbDelete", Permission.IMPORT_MATERIALS, this::deleteDocument),
                new MenuItem("13", "menu.section.teach", "menu.courseNew", Permission.MANAGE_COURSES, this::createCourse),
                new MenuItem("14", "menu.section.teach", "menu.pointNew", Permission.MANAGE_COURSES, this::addKnowledgePoint),
                new MenuItem("15", "menu.section.teach", "menu.graphEdit", Permission.EDIT_GRAPH, this::editGraph),
                new MenuItem("16", "menu.section.teach", "menu.questionNew", Permission.MANAGE_QUESTIONS, this::addQuestion),
                new MenuItem("17", "menu.section.teach", "menu.questionAi", Permission.MANAGE_QUESTIONS, this::generateQuestion),
                new MenuItem("18", "menu.section.teach", "menu.classView", Permission.VIEW_CLASS_PROGRESS, this::classOverview),
                new MenuItem("19", "menu.section.settings", "menu.provider", null, this::changeProvider));
    }

    private List<MenuItem> visibleMenu() {
        return menu.stream().filter(m -> m.permission() == null || user.can(m.permission())).toList();
    }

    private void printMenu(List<MenuItem> visible) {
        String ai = io.t(accountKey, accountArgs) + (tutor == null ? "" : ", " + app.providerConfig().describe(provider));
        io.say("menu.status", user.getDisplayName(), io.t(user.role() == Role.TEACHER ? "role.teacher" : "role.student"), ai, io.language().displayName());
        String section = "";
        for (MenuItem item : visible) {
            if (!item.sectionKey().equals(section)) { section = item.sectionKey(); io.say(section); }
            io.say("menu.line", item.key(), io.t(item.labelKey()));
        }
        io.say("menu.fixed");
    }

    // ---- language -----------------------------------------------------------------------------

    private void chooseLanguage() {
        while (true) {
            String choice = io.ask("lang.prompt", io.language().displayName());
            if (choice.isBlank()) return;
            Optional<Language> selected = choice.equals("1") ? Optional.of(Language.EN)
                    : choice.equals("2") ? Optional.of(Language.ZH) : Language.parse(choice);
            if (selected.isEmpty()) { io.say("lang.invalid"); continue; }
            applyLanguage(selected.get());
            io.say("lang.changed");
            try { app.settings().saveLanguage(selected.get()); io.say("lang.saved"); }
            catch (IOException ex) { io.say("app.unable", ex); }
            return;
        }
    }

    private void applyLanguage(Language language) {
        io.setLanguage(language);
        app.tutor().setAnswerLanguage(language);
    }

    // ---- platform account (teacher / student) -------------------------------------------------

    private void accountScreen() {
        while (true) {
            io.say("account.title");
            io.say("account.demoHint", DEMO_PASSWORD);
            io.say("account.options");
            String choice;
            try { choice = io.ask("account.choose"); }
            catch (LanguageChanged ex) { continue; }
            try {
                switch (choice.isBlank() ? "1" : choice) {
                    case "1" -> { if (login()) return; }
                    case "2" -> { if (register()) return; }
                    case "0" -> throw new EndSession();
                    default -> io.say("account.invalid");
                }
            } catch (Cancelled | LanguageChanged ex) { io.say("account.back"); }
            catch (IllegalArgumentException | IOException ex) { io.say("account.failed", ex); }
        }
    }

    private boolean login() throws IOException {
        String name = io.ask("account.username");
        String password = io.ask("account.password");
        // Demonstration shortcut: Enter at both prompts signs in as the demo student.
        if (name.isBlank()) name = "student";
        if (password.isBlank()) password = DEMO_PASSWORD;
        user = app.auth().login(name, password);
        io.say("account.welcome", user.getDisplayName(), io.t(user.role() == Role.TEACHER ? "role.teacher" : "role.student"));
        return true;
    }

    private boolean register() throws IOException {
        String name = io.askRequired("account.newUsername");
        String display = io.ask("account.displayName");
        String password = io.askRequired("account.newPassword");
        String roleChoice = io.ask("account.role");
        Role role = roleChoice.equals("2") ? Role.TEACHER : roleChoice.isBlank() || roleChoice.equals("1") ? Role.STUDENT : null;
        user = app.auth().register(name, display, password, role);
        io.say("account.created", user.getUsername());
        return true;
    }

    // ---- AI sign-in guide ---------------------------------------------------------------------

    private void signInScreen() {
        while (true) {
            boolean configured = app.providerConfig().hasKey("deepseek") || app.providerConfig().hasKey("k3");
            io.say("signin.title");
            io.say("signin.intro");
            io.say("signin.demo");
            io.say("signin.demoCredentials", vault.isAvailable() ? vault.username() : io.t("signin.demoAbsent"), DEMO_PASSWORD);
            io.say("signin.own");
            io.say("signin.configured", configured ? "" : io.t("signin.noneFound"));
            io.say("signin.offline");
            io.say("signin.exit");
            String choice;
            try { choice = io.ask("signin.choose"); }
            catch (LanguageChanged ex) { continue; }
            try {
                switch (choice.isBlank() ? "1" : choice) {
                    case "1" -> { if (demoSignIn()) return; }
                    case "2" -> { if (ownKeySignIn()) return; }
                    case "3" -> { if (configuredKeySignIn()) return; }
                    case "4" -> { goOffline(); io.say("signin.offlineChosen"); return; }
                    case "0" -> throw new EndSession();
                    default -> io.say("signin.invalid");
                }
            } catch (Cancelled | LanguageChanged ex) { io.say("signin.back"); }
            catch (IllegalArgumentException | IOException ex) { io.say("signin.failed", ex); }
        }
    }

    private boolean demoSignIn() throws IOException {
        if (!vault.isAvailable()) throw new InvalidInputException("error.demo.missing");
        String name = io.ask("signin.username", vault.username());
        String password = io.ask("signin.password");
        String key = vault.unlock(name.isBlank() ? vault.username() : name, password.isBlank() ? DEMO_PASSWORD : password);
        app.providerConfig().signIn(vault.provider(), key);
        return connect(vault.provider(), "account.demo", vault.username());
    }

    private boolean ownKeySignIn() throws IOException {
        String selected = io.ask("signin.provider").toLowerCase(Locale.ROOT);
        if (selected.isBlank()) selected = "deepseek";
        if (!selected.equals("k3") && !selected.equals("deepseek")) throw new InvalidInputException("error.provider.choose");
        String key = io.askRequired("signin.key");
        app.providerConfig().signIn(selected, key);
        if (!connect(selected, "account.own")) return false;
        if (io.askYesNo("signin.remember")) {
            app.providerConfig().saveLocalKey(selected, key);
            io.say("signin.rememberDone");
        }
        return true;
    }

    private boolean configuredKeySignIn() {
        var config = app.providerConfig();
        String selected = config.hasKey(provider) ? provider : config.hasKey("deepseek") ? "deepseek" : "k3";
        if (!config.hasKey(selected)) throw new InvalidInputException("error.key.noneFound");
        return connect(selected, "account.configured");
    }

    /** Sends one tiny request so the learner knows immediately whether the AI options will work. */
    private boolean connect(String selected, String accountKey, Object... accountArgs) {
        AiTutor candidate = app.providerConfig().create(selected);
        io.say("signin.checking", app.providerConfig().describe(selected));
        try {
            candidate.answer("Reply with the single word OK.", "Connection check only.");
        } catch (IOException ex) {
            io.say("signin.checkFailed", ex);
            io.say("signin.checkAdvice");
            goOffline();
            return false;
        }
        tutor = candidate; provider = selected; this.accountKey = accountKey; this.accountArgs = accountArgs;
        io.say("signin.success", io.t(accountKey, accountArgs));
        return true;
    }

    private void goOffline() { app.providerConfig().signOut(); tutor = null; accountKey = "account.offline"; accountArgs = new Object[0]; }

    private void changeProvider() {
        String selected = io.ask("provider.prompt").toLowerCase(Locale.ROOT);
        if (!selected.equals("k3") && !selected.equals("deepseek")) { io.say("error.provider.choose"); return; }
        if (!app.providerConfig().hasKey(selected)) { io.say("provider.noKey", ProviderConfig.label(selected)); return; }
        if (tutor == null) connect(selected, "account.configured");
        else connect(selected, accountKey, accountArgs);
    }

    private void ensureTutor() { if (tutor == null) throw new InvalidInputException("error.ai.notSignedIn"); }

    // ---- learning -----------------------------------------------------------------------------

    private void listCourses() throws IOException {
        var list = app.courses().listCourses();
        if (list.isEmpty()) { io.say("course.none"); return; }
        for (Course c : list) {
            io.say("course.line", c.getId(), c.titleIn(io.language()));
            for (KnowledgePoint p : c.getKnowledgePoints()) {
                ProgressReport report = app.study().progressFor(user.getId(), c.getId(), p.getId());
                io.say("course.point", p.getId(), p.titleIn(io.language()), report.attempts(), percent(report.accuracy()));
            }
        }
    }

    private Course askCourse() throws IOException {
        List<Course> list = app.courses().listCourses();
        String hint = String.join(", ", list.stream().map(Course::getId).toList());
        String id = io.ask("course.pick", hint);
        if (id.isBlank() && !list.isEmpty()) return list.get(0);
        return app.courses().find(id);
    }

    private void practiseAdaptive() throws IOException {
        Course course = askCourse();
        io.say("quiz.intro", course.titleIn(io.language()));
        while (true) {
            Optional<Question> next = app.practice().next(user.getId(), course.getId());
            if (next.isEmpty()) { io.say("quiz.empty"); return; }
            Question q = next.get();
            String pointTitle = app.courses().findPoint(course.getId(), q.knowledgePointId()).titleIn(io.language());
            io.say("quiz.header", pointTitle, io.t("difficulty." + q.difficulty().name()), io.t("qtype." + q.type().name()));
            io.println(q.prompt());
            if (q instanceof MultipleChoiceQuestion mc) {
                for (int i = 0; i < mc.options().size(); i++) io.say("quiz.option", MultipleChoiceQuestion.letter(i), mc.options().get(i));
            }
            String answer = io.ask(q.type() == QuestionType.SHORT_ANSWER ? "quiz.answerFree" : q.type() == QuestionType.TRUE_FALSE ? "quiz.answerTf" : "quiz.answer");
            GradeResult result = app.practice().submit(user.getId(), q.id(), answer);
            io.say(result.feedbackKey(), result.args().toArray());
            if (result.counted() && !q.explanation().isBlank()) io.say("quiz.explanation", q.explanation());
            if (result.counted()) {
                double mastery = app.practice().masteryByPoint(user.getId(), course.getId()).get(q.knowledgePointId());
                io.say("quiz.mastery", pointTitle, percent(mastery));
            }
            if (!io.askYesNo("quiz.more")) return;
        }
    }

    private void showProgress() throws IOException {
        ProgressReport p = app.study().progress(user.getId());
        io.say("progress.all", p.attempts(), p.correct(), percent(p.accuracy()));
        for (Course course : app.courses().listCourses()) {
            io.say("course.line", course.getId(), course.titleIn(io.language()));
            Map<String, Double> mastery = app.practice().masteryByPoint(user.getId(), course.getId());
            for (var entry : app.study().courseProgress(user.getId(), course.getId()).entrySet()) {
                ProgressReport topic = entry.getValue();
                String status = topic.attempts() == 0 ? "progress.unpractised" : topic.accuracy() < 60 ? "progress.revise" : "progress.practised";
                io.say("progress.point", entry.getKey(), topic.attempts(), percent(topic.accuracy()), io.t(status), percent(mastery.get(entry.getKey())));
            }
        }
    }

    private void showLearningPath() throws IOException {
        Course course = askCourse();
        List<PathStep> path = app.graph().learningPath(user.getId(), course.getId());
        io.say("path.title", course.titleIn(io.language()));
        int index = 1;
        for (PathStep step : path) {
            String title = app.courses().findPoint(course.getId(), step.pointId()).titleIn(io.language());
            String waiting = step.waitingFor().isEmpty() ? "" : io.t("path.waiting", String.join(", ", step.waitingFor()));
            io.say("path.step", index++, io.t("step." + step.status().name()), step.pointId(), title, step.attempts(), percent(step.accuracy()), waiting);
        }
        Optional<PathStep> weak = path.stream().filter(s -> s.status() == edu.navigator.graph.StepStatus.WEAK).findFirst();
        if (weak.isPresent()) {
            List<PathStep> causes = app.graph().rootCauses(user.getId(), course.getId(), weak.get().pointId());
            if (causes.isEmpty()) io.say("path.noRootCause", weak.get().pointId());
            else io.say("path.rootCause", weak.get().pointId(), String.join(" -> ", causes.stream().map(PathStep::pointId).toList()));
        }
    }

    private void plansMenu() throws IOException {
        String choice = io.ask("plan.menu");
        if (choice.equals("1")) createPlan();
        else if (choice.equals("2") || choice.isBlank()) listPlans();
        else io.say("app.invalidChoice");
    }

    private void createPlan() throws IOException {
        Course course = askCourse();
        Set<String> ids = new LinkedHashSet<>(Arrays.asList(io.askRequired("plan.points").split("[,，]")));
        LocalDate target = io.askDate("plan.date");
        int minutes = io.askInt("plan.minutes");
        StudyPlan plan = app.plans().create(course.getId(), ids, target, minutes);
        io.say("plan.saved", plan.id());
    }

    private void listPlans() throws IOException {
        var all = app.plans().listPlans();
        if (all.isEmpty()) { io.say("plan.none"); return; }
        for (StudyPlan plan : all) io.say("plan.line", plan.id(), plan.courseId(), plan.knowledgePointIds(), plan.targetDate(), plan.minutesPerDay(), io.t(plan.completed() ? "plan.completed" : "plan.open"));
        String id = io.ask("plan.completePrompt");
        if (!id.isBlank()) { app.plans().complete(id); io.say("plan.completedDone"); }
    }

    // ---- AI tutor with the knowledge base -----------------------------------------------------

    private void askWithKnowledgeBase() throws IOException {
        ensureTutor();
        Course course = askCourse();
        String question = io.askRequired("tutor.question");
        io.say("tutor.waiting", app.providerConfig().describe(provider));
        RagAnswer answer = app.ragTutor().answer(tutor, course.getId(), question, io.language());
        io.say("rag.answer", tutor.providerName(), tutor.modelName(), answer.answer());
        if (answer.sources().isEmpty()) io.say("rag.noSources");
        else {
            io.say("rag.sources");
            for (int i = 0; i < answer.sources().size(); i++) {
                SearchHit hit = answer.sources().get(i);
                io.say("rag.source", i + 1, hit.chunk().label(), String.format(Locale.ROOT, "%.2f", hit.score()), excerpt(hit.chunk().text(), 90));
            }
        }
        app.tutor().record(tutor, course.getId(), "RAG_QUESTION", question, answer.answer());
    }

    private void generateAiPlan() throws IOException {
        ensureTutor();
        Course course = askCourse();
        LocalDate target = io.askDate("plan.date");
        int minutes = io.askInt("plan.minutes");
        io.say("tutor.waiting", app.providerConfig().describe(provider));
        TutorExchange exchange = app.tutor().suggestPlan(tutor, user.getId(), course.getId(), target, minutes);
        io.say("tutor.suggestion", exchange.answer());
    }

    private void showHistory() throws IOException {
        var history = app.tutor().history();
        if (history.isEmpty()) { io.say("history.none"); return; }
        for (TutorExchange e : history) io.say("history.line", e.createdAt(), e.provider(), e.courseId(), e.purpose(), e.question(), e.answer());
    }

    // ---- knowledge base -----------------------------------------------------------------------

    private void searchKnowledgeBase() throws IOException {
        Course course = askCourse();
        String query = io.askRequired("kb.query");
        List<SearchHit> hits = app.knowledgeBase().search(course.getId(), query, 5);
        if (hits.isEmpty()) { io.say("kb.noHits"); return; }
        for (int i = 0; i < hits.size(); i++) {
            SearchHit hit = hits.get(i);
            io.say("rag.source", i + 1, hit.chunk().label(), String.format(Locale.ROOT, "%.2f", hit.score()), excerpt(hit.chunk().text(), 160));
        }
    }

    private void listDocuments() throws IOException {
        Course course = askCourse();
        List<Document> docs = app.knowledgeBase().documents(course.getId());
        if (docs.isEmpty()) { io.say("kb.empty"); return; }
        for (Document d : docs) io.say("kb.doc", d.id().substring(0, 8), d.fileName(), d.chunkCount(), d.importedAt().toLocalDate());
    }

    private void importDocument() throws IOException {
        Course course = askCourse();
        String raw = io.askRequired("kb.path");
        Path file = Path.of(raw.replace("\"", "").strip());
        Document doc = app.knowledgeBase().importFile(course.getId(), file);
        io.say("kb.imported", doc.fileName(), doc.chunkCount());
    }

    private void deleteDocument() throws IOException {
        Course course = askCourse();
        String prefix = io.askRequired("kb.deleteId");
        List<Document> matches = app.knowledgeBase().documents(course.getId()).stream().filter(d -> d.id().startsWith(prefix.strip())).toList();
        if (matches.size() != 1) throw new InvalidInputException("rag.documentNotFound", prefix);
        if (!io.askYesNo("kb.confirmDelete")) return;
        app.knowledgeBase().delete(matches.get(0).id());
        io.say("kb.deleted", matches.get(0).fileName());
    }

    // ---- teacher tools ------------------------------------------------------------------------

    private void createCourse() throws IOException {
        app.courses().createCourse(io.askRequired("course.id"), io.askRequired("course.title"));
        io.say("course.saved");
    }

    private void addKnowledgePoint() throws IOException {
        Course course = askCourse();
        app.courses().addKnowledgePoint(course.getId(), new KnowledgePoint(io.askRequired("point.id"), io.askRequired("point.title"), io.ask("point.description")));
        io.say("point.saved");
    }

    private void editGraph() throws IOException {
        Course course = askCourse();
        List<Prerequisite> links = app.graph().prerequisites(course.getId());
        if (links.isEmpty()) io.say("graph.none");
        for (Prerequisite l : links) io.say("graph.link", l.fromPointId(), l.toPointId());
        String choice = io.ask("graph.menu");
        if (choice.isBlank()) return;
        String from = io.askRequired("graph.from");
        String to = io.askRequired("graph.to");
        if (choice.equals("1")) { app.graph().addPrerequisite(course.getId(), from, to); io.say("graph.added", from, to); }
        else if (choice.equals("2")) { app.graph().removePrerequisite(course.getId(), from, to); io.say("graph.removed", from, to); }
        else io.say("app.invalidChoice");
    }

    private void addQuestion() throws IOException {
        Course course = askCourse();
        String point = io.askRequired("point.id");
        String typeChoice = io.askRequired("question.type");
        QuestionType type = switch (typeChoice) {
            case "1" -> QuestionType.MULTIPLE_CHOICE;
            case "2" -> QuestionType.TRUE_FALSE;
            case "3" -> QuestionType.SHORT_ANSWER;
            default -> throw new InvalidInputException("quiz.typeRequired");
        };
        Difficulty difficulty = askDifficulty();
        String prompt = io.askRequired("question.prompt");
        List<String> options = null;
        Integer correctIndex = null;
        Boolean trueAnswer = null;
        List<String> keywords = null;
        switch (type) {
            case MULTIPLE_CHOICE -> {
                options = splitList(io.askRequired("question.options"), "[|｜]");
                String letter = io.askRequired("question.correctLetter").toUpperCase(Locale.ROOT);
                correctIndex = letter.length() == 1 ? letter.charAt(0) - 'A' : -1;
            }
            case TRUE_FALSE -> trueAnswer = io.askYesNo("question.isTrue");
            case SHORT_ANSWER -> keywords = splitList(io.askRequired("question.keywords"), "[,，]");
        }
        String explanation = io.ask("question.explanation");
        Question q = app.practice().addQuestion(new QuestionRecord(null, course.getId(), point, type, prompt, difficulty, explanation,
                options, correctIndex, trueAnswer, keywords, "teacher:" + user.getUsername()));
        io.say("question.saved", q.id());
    }

    private void generateQuestion() throws IOException {
        ensureTutor();
        Course course = askCourse();
        String point = io.askRequired("point.id");
        String typeChoice = io.ask("question.type");
        QuestionType type = typeChoice.equals("2") ? QuestionType.TRUE_FALSE : typeChoice.equals("3") ? QuestionType.SHORT_ANSWER : QuestionType.MULTIPLE_CHOICE;
        Difficulty difficulty = askDifficulty();
        io.say("tutor.waiting", app.providerConfig().describe(provider));
        Question q = app.generator().generate(tutor, course.getId(), point, difficulty, type);
        io.say("question.generated", q.id());
        io.println(q.prompt());
        if (q instanceof MultipleChoiceQuestion mc) {
            for (int i = 0; i < mc.options().size(); i++) io.say("quiz.option", MultipleChoiceQuestion.letter(i), mc.options().get(i));
            io.say("question.correctIs", MultipleChoiceQuestion.letter(mc.correctIndex()));
        }
    }

    private void classOverview() throws IOException {
        Course course = askCourse();
        Set<String> learners = app.study().learnersIn(course.getId());
        if (learners.isEmpty()) { io.say("class.none"); return; }
        Map<String, String> names = new HashMap<>();
        for (var u : app.auth().users()) names.put(u.getId(), u.getDisplayName());
        io.say("class.title", course.titleIn(io.language()), learners.size());
        for (String learner : learners) {
            Map<String, Double> mastery = app.practice().masteryByPoint(learner, course.getId());
            String weakest = mastery.entrySet().stream().min(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("-");
            double average = mastery.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
            io.say("class.row", names.getOrDefault(learner, learner), percent(average), weakest);
        }
        Map<String, Double> pointAverage = new LinkedHashMap<>();
        for (KnowledgePoint p : course.getKnowledgePoints()) {
            double sum = 0;
            for (String learner : learners) sum += app.practice().masteryByPoint(learner, course.getId()).get(p.getId());
            pointAverage.put(p.getId(), sum / learners.size());
        }
        pointAverage.entrySet().stream().min(Map.Entry.comparingByValue())
                .ifPresent(e -> io.say("class.focus", e.getKey(), percent(e.getValue())));
    }

    // ---- helpers ------------------------------------------------------------------------------

    private Difficulty askDifficulty() {
        String d = io.ask("question.difficulty");
        return d.equals("1") ? Difficulty.EASY : d.equals("3") ? Difficulty.HARD : Difficulty.MEDIUM;
    }

    private static List<String> splitList(String raw, String separator) {
        return Arrays.stream(raw.split(separator)).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    private static String excerpt(String text, int max) {
        String flat = text.replaceAll("\\s+", " ").strip();
        return flat.length() <= max ? flat : flat.substring(0, max) + "...";
    }

    private static String percent(double value) { return String.format(Locale.ROOT, "%.1f", value); }

    private void safe(MenuItem.Action action) {
        try { action.run(); } catch (IllegalArgumentException | IOException ex) { io.say("app.unable", ex); }
    }
}
