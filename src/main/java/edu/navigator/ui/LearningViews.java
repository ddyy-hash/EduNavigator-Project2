package edu.navigator.ui;

import edu.navigator.graph.PathStep;
import edu.navigator.quiz.MultipleChoiceQuestion;
import edu.navigator.quiz.Question;
import edu.navigator.quiz.TrueFalseQuestion;
import edu.navigator.rag.SearchHit;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import static edu.navigator.ui.DesktopWidgets.*;

final class LearningViews {
    private final DesktopWindow window;
    private final AppServices app;

    LearningViews(DesktopWindow window) {
        this.window = window;
        app = window.app;
    }

    void overview() {
        if (!window.requireCourse()) return;
        String courseId = window.courseId();
        String learner = window.user().getId();
        window.job("Loading overview ...", () -> {
            var course = app.courses().find(courseId);
            var progress = app.study().courseProgress(learner, courseId);
            var mastery = app.practice().masteryByPoint(learner, courseId);
            var rows = course.getKnowledgePoints().stream().map(point -> {
                var report = progress.get(point.getId());
                return new Object[]{point.getId(), point.getTitle(), report.attempts(),
                        report.attempts() == 0 ? "—" : percent(report.accuracy()),
                        report.attempts() == 0 ? "—" : percent(mastery.get(point.getId()))};
            }).toList();
            return rows;
        }, rows -> {
            JPanel panel = card(new BorderLayout(0, 7));
            panel.add(label("Knowledge points", 17, true), BorderLayout.NORTH);
            panel.add(new JScrollPane(table(new String[]{"ID", "Topic", "Attempts", "Accuracy", "Mastery"}, rows)));
            panel.add(row(button("Start practice", this::practice), button("View learning path", this::path)), BorderLayout.SOUTH);
            window.showPage("Course overview", courseId + "  /  Your progress and practice priorities", panel, this::overview);
        });
    }

    void practice() {
        if (!window.requireCourse()) return;
        String courseId = window.courseId();
        String learner = window.user().getId();
        window.job("Choosing a question ...", () -> app.practice().next(learner, courseId), next -> {
            if (next.isPresent()) question(learner, next.get());
            else window.showPage("Adaptive practice", courseId, cardMessage("There are no questions for this course yet."), this::practice);
        });
    }

    private void question(String learner, Question question) {
        JPanel panel = card(new BorderLayout(0, 10));
        var top = column();
        top.add(label(question.knowledgePointId() + "  /  " + question.difficulty(), 13, true));
        top.add(text(question.prompt(), false, 3));
        panel.add(top, BorderLayout.NORTH);

        JPanel answers = column();
        Supplier<String> value;
        if (question instanceof MultipleChoiceQuestion choice) {
            ButtonGroup group = new ButtonGroup();
            for (int i = 0; i < choice.options().size(); i++) {
                String letter = String.valueOf(MultipleChoiceQuestion.letter(i));
                option(answers, group, letter + "   " + choice.options().get(i), letter);
            }
            value = () -> group.getSelection() == null ? "" : group.getSelection().getActionCommand();
        } else if (question instanceof TrueFalseQuestion) {
            ButtonGroup group = new ButtonGroup();
            option(answers, group, "True", "true");
            option(answers, group, "False", "false");
            value = () -> group.getSelection() == null ? "" : group.getSelection().getActionCommand();
        } else {
            JTextArea answer = text("", true, 4);
            answer.setBorder(BorderFactory.createLineBorder(BORDER));
            answers.add(label("Your answer", 14, true));
            answers.add(answer);
            value = answer::getText;
        }
        JTextArea feedback = text("", false, 4);
        JPanel lower = column();
        lower.add(feedback);
        JButton next = button("Next question", this::practice);
        next.setEnabled(false);
        JButton explain = button("Explain with tutor", () -> { });
        explain.setEnabled(false);
        explain.setToolTipText("Connect a provider in Tutor settings first.");
        String[] given = {""};
        boolean[] gradedCorrect = {false};
        boolean[] hasGrade = {false};
        JButton submit = new JButton("Submit answer");
        submit.addActionListener(event -> {
            if (window.busy()) return;
            String answer = value.get();
            window.job("Grading answer ...", () -> app.practice().submit(learner, question.id(), answer), result -> {
                String message = window.messages.get(result.feedbackKey(), result.args().toArray());
                if (result.counted() && !question.explanation().isBlank()) message += "\n\n" + question.explanation();
                feedback.setText(message);
                feedback.setCaretPosition(0);
                if (result.counted()) {
                    submit.setEnabled(false);
                    next.setEnabled(true);
                    next.requestFocusInWindow();
                    given[0] = answer;
                    gradedCorrect[0] = result.correct();
                    hasGrade[0] = true;
                    explain.setEnabled(window.tutor() != null);
                }
            });
        });
        explain.addActionListener(event -> {
            var tutor = window.tutor();
            if (tutor == null || !hasGrade[0]) { window.notice("Connect a provider in Tutor settings first."); return; }
            StringBuilder detail = new StringBuilder(question.prompt());
            if (question instanceof MultipleChoiceQuestion choice) {
                for (int i = 0; i < choice.options().size(); i++) {
                    detail.append("\n").append(MultipleChoiceQuestion.letter(i)).append(") ").append(choice.options().get(i));
                }
            } else if (question instanceof TrueFalseQuestion) {
                detail.append("\nTrue or false.");
            }
            window.job("Asking the tutor ...",
                    () -> app.tutor().explainAnswer(tutor, learner, question.courseId(), detail.toString(), given[0], gradedCorrect[0]),
                    exchange -> {
                        feedback.append("\n\nTutor: " + exchange.answer());
                        feedback.setCaretPosition(feedback.getDocument().getLength());
                    });
        });
        lower.add(row(submit, explain, next, button("Back to overview", this::overview)));
        panel.add(new JScrollPane(answers), BorderLayout.CENTER);
        panel.add(lower, BorderLayout.SOUTH);
        window.showPage("Adaptive practice", question.courseId() + "  /  One question at a time", panel, this::practice);
    }

    void path() {
        if (!window.requireCourse()) return;
        String courseId = window.courseId();
        String learner = window.user().getId();
        window.job("Loading learning path ...", () -> app.graph().learningPath(learner, courseId), steps -> {
            List<Object[]> rows = steps.stream().map(step -> new Object[]{step.pointId(), step.title(), step.status(),
                    step.attempts(), String.join(", ", step.waitingFor())}).toList();
            JTable list = table(new String[]{"ID", "Topic", "Status", "Attempts", "Waiting for"}, rows);
            JPanel panel = card(new BorderLayout(0, 7));
            panel.add(new JScrollPane(list));
            panel.add(row(button("Show prerequisite gaps", () -> {
                int row = list.getSelectedRow();
                if (row < 0) { window.notice("Select a topic first."); return; }
                String point = (String) list.getValueAt(row, 0);
                window.job("Finding prerequisite gaps ...", () -> app.graph().rootCauses(learner, courseId, point),
                        causes -> JOptionPane.showMessageDialog(window, causes.isEmpty() ? "No weak or unpractised prerequisites."
                                : String.join("\n", causes.stream().map(PathStep::title).toList()),
                                "Prerequisite gaps", JOptionPane.INFORMATION_MESSAGE));
            })), BorderLayout.SOUTH);
            window.showPage("Learning path", courseId + "  /  Suggested topic order and prerequisite status", panel, this::path);
        });
    }

    void plans() {
        if (!window.requireCourse()) return;
        String courseId = window.courseId();
        window.job("Loading plans ...", () -> app.plans().listPlans().stream()
                .filter(plan -> plan.courseId().equals(courseId)).toList(), plans -> {
            var rows = plans.stream().map(plan -> new Object[]{plan.id(), plan.targetDate(), plan.minutesPerDay(),
                    String.join(", ", plan.knowledgePointIds()), plan.completed() ? "Completed" : "Open"}).toList();
            JTable list = table(new String[]{"ID", "Target date", "Minutes/day", "Topics", "Status"}, rows);
            JPanel panel = card(new BorderLayout(0, 7));
            panel.add(new JScrollPane(list));
            panel.add(row(button("Create plan", () -> newPlan(courseId)),
                    button("Mark complete", () -> {
                        int selected = list.getSelectedRow();
                        if (selected < 0) { window.notice("Select a plan first."); return; }
                        String id = (String) list.getValueAt(selected, 0);
                        window.job("Updating plan ...", () -> { app.plans().complete(id); return null; }, ignored -> plans());
                    }), button("AI study suggestion", () -> suggestPlan(courseId))), BorderLayout.SOUTH);
            window.showPage("Study plans", courseId + "  /  Shared course plans", panel, this::plans);
        });
    }

    private void suggestPlan(String courseId) {
        var tutor = window.tutor();
        if (tutor == null) { window.notice("Connect a provider in Tutor settings first."); return; }
        var target = new JTextField(LocalDate.now().plusDays(7).toString(), 18);
        var minutes = new JSpinner(new SpinnerNumberModel(30, 5, 480, 5));
        if (!window.confirm("Request a study suggestion", form(new String[]{"Target date (YYYY-MM-DD)",
                "Minutes per day"}, target, minutes))) return;
        String deadline = target.getText();
        int duration = (Integer) minutes.getValue();
        String learner = window.user().getId();
        window.job("Requesting a study suggestion ...",
                () -> app.tutor().suggestPlan(tutor, learner, courseId, date(deadline), duration),
                result -> JOptionPane.showMessageDialog(window, new JScrollPane(text(result.answer(), false, 15)),
                        "Study suggestion", JOptionPane.INFORMATION_MESSAGE));
    }

    private void newPlan(String courseId) {
        if (window.busy()) return;
        window.job("Loading topics ...", () -> app.courses().find(courseId).getKnowledgePoints(), points -> {
            var list = new JList<>(points.stream().map(point -> point.getId() + "  |  " + point.getTitle()).toArray(String[]::new));
            list.setVisibleRowCount(Math.min(5, points.size()));
            var date = new JTextField(LocalDate.now().plusDays(7).toString(), 18);
            var minutes = new JSpinner(new SpinnerNumberModel(30, 5, 480, 5));
            if (window.confirm("Create study plan", form(new String[]{"Topics (Ctrl-click to select several)", "Target date (YYYY-MM-DD)",
                    "Minutes per day"}, new JScrollPane(list), date, minutes))) {
                var ids = new LinkedHashSet<String>();
                for (int index : list.getSelectedIndices()) ids.add(points.get(index).getId());
                if (ids.isEmpty()) { window.notice("Select at least one topic."); return; }
                String target = date.getText();
                int duration = (Integer) minutes.getValue();
                window.job("Saving plan ...", () -> app.plans().create(courseId, ids, date(target), duration),
                        ignored -> plans());
            }
        });
    }

    void materials() {
        if (!window.requireCourse()) return;
        String courseId = window.courseId();
        var input = new JTextField(29);
        var output = text("Search course passages or ask a configured tutor.", false, 13);
        JPanel panel = card(new BorderLayout(0, 10));
        JPanel controls = column();
        controls.add(form(new String[]{"Search or question"}, input));
        JButton search = button("Search passages", () -> {
            String query = input.getText();
            window.job("Searching passages ...", () -> app.knowledgeBase().search(courseId, query, 5),
                    hits -> display(output, passages(hits)));
        });
        input.addActionListener(event -> search.doClick());
        JButton ask = button("Ask tutor", () -> {
            var tutor = window.tutor();
            if (tutor == null) { window.notice("Connect a provider in Tutor settings first."); return; }
            String question = input.getText();
            window.job("Waiting for tutor ...", () -> window.desktop.askTutor(tutor, courseId, question),
                    answer -> display(output, answer.answer() + "\n\n" + passages(answer.sources())));
        });
        controls.add(row(search, ask, button("List materials", () ->
                window.job("Loading materials ...", () -> app.knowledgeBase().documents(courseId), docs ->
                        display(output, docs.isEmpty() ? "No materials imported." : String.join("\n",
                                docs.stream().map(doc -> doc.fileName() + "  (" + doc.chunkCount() + " passages)").toList())))),
                button("Tutor history", () -> window.job("Loading tutor history ...", () -> app.tutor().history().stream()
                        .filter(exchange -> exchange.courseId().equals(courseId)).toList(), history -> display(output,
                        history.isEmpty() ? "No saved tutor responses for this course." : String.join("\n\n",
                                history.stream().map(exchange -> exchange.createdAt().toLocalDate() + "  /  " + exchange.purpose()
                                        + "  /  " + exchange.model() + "\n" + exchange.question() + "\n" + exchange.answer())
                                        .toList()))))));
        panel.add(controls, BorderLayout.NORTH);
        panel.add(new JScrollPane(output));
        window.showPage("Materials & tutor", courseId + (window.tutor() == null ? "  /  Offline passage search" : "  /  Tutor configured"),
                panel, this::materials);
    }

    private static void display(JTextArea area, String text) {
        area.setText(text);
        area.setCaretPosition(0);
    }

    private static void option(JPanel panel, ButtonGroup group, String label, String value) {
        var option = new JRadioButton(label);
        option.setActionCommand(value);
        group.add(option);
        panel.add(option);
    }

    static String percent(double value) { return String.format(java.util.Locale.ROOT, "%.0f%%", value); }

    static LocalDate date(String text) {
        try {
            return LocalDate.parse(text.strip());
        } catch (DateTimeParseException failure) {
            throw new IllegalArgumentException("Enter a valid date in YYYY-MM-DD format.");
        }
    }

    private static JComponent cardMessage(String message) {
        JPanel panel = card(new BorderLayout());
        panel.add(label(message, 15, false), BorderLayout.NORTH);
        return panel;
    }

    private static String passages(List<SearchHit> hits) {
        if (hits.isEmpty()) return "No matching course passages.";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            var chunk = hits.get(i).chunk();
            text.append('[').append(i + 1).append("] ").append(chunk.label()).append('\n')
                    .append(chunk.text()).append("\n\n");
        }
        return text.toString();
    }
}

