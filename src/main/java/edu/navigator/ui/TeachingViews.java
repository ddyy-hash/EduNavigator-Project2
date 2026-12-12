package edu.navigator.ui;

import edu.navigator.auth.Permission;
import edu.navigator.model.KnowledgePoint;
import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.Question;
import edu.navigator.quiz.QuestionFactory;
import edu.navigator.quiz.QuestionType;
import java.awt.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import static edu.navigator.ui.DesktopWidgets.*;

final class TeachingViews {
    private final DesktopWindow window;
    private final AppServices app;

    TeachingViews(DesktopWindow window) {
        this.window = window;
        app = window.app;
    }

    void show() {
        if (!window.requireCourse()) return;
        String course = window.courseId();
        run(Permission.MANAGE_COURSES, "Loading teaching workspace ...", () -> app.courses().find(course), selected -> {
            JTable points = table(new String[]{"ID", "Topic", "Description"}, selected.getKnowledgePoints().stream()
                    .map(point -> new Object[]{point.getId(), point.getTitle(), point.getDescription()}).toList());
            JPanel panel = card(new BorderLayout(0, 9));
            JPanel controls = column();
            controls.add(row(button("New course", this::newCourse), button("Add topic", () -> addPoint(course)),
                    button("Edit prerequisites", () -> prerequisites(course))));
            controls.add(row(button("Question bank", () -> questionBank(course)),
                    button("Manage materials", () -> documents(course)),
                    button("Class progress", () -> classProgress(course))));
            panel.add(controls, BorderLayout.NORTH);
            panel.add(new JScrollPane(points));
            window.showPage("Teaching workspace", course + "  /  Manage course content and review class progress", panel, this::show);
        });
    }

    private void newCourse() {
        var id = new JTextField(18);
        var title = new JTextField(24);
        if (window.confirm("New course", form(new String[]{"Course ID", "Course title"}, id, title))) {
            String code = id.getText();
            String name = title.getText();
            run(Permission.MANAGE_COURSES, "Creating course ...", () -> app.courses().createCourse(code, name),
                    course -> window.reloadCourses(course.getId(), this::show));
        }
    }

    private void addPoint(String course) {
        var id = new JTextField(18);
        var title = new JTextField(24);
        var description = text("", true, 3);
        if (window.confirm("Add knowledge point", form(new String[]{"Topic ID", "Topic title", "Description"},
                id, title, new JScrollPane(description)))) {
            String code = id.getText();
            String name = title.getText();
            String details = description.getText();
            run(Permission.MANAGE_COURSES, "Adding topic ...", () -> {
                app.courses().addKnowledgePoint(course, new KnowledgePoint(code, name, details));
                return null;
            }, ignored -> show());
        }
    }

    private void prerequisites(String course) {
        run(Permission.EDIT_GRAPH, "Loading prerequisites ...", () -> app.graph().prerequisites(course), links -> {
            JTable table = table(new String[]{"Learn first", "Then learn"}, links.stream()
                    .map(link -> new Object[]{link.fromPointId(), link.toPointId()}).toList());
            JPanel panel = card(new BorderLayout());
            panel.add(new JScrollPane(table));
            panel.add(row(button("Add prerequisite", () -> addPrerequisite(course)),
                    button("Remove selected", () -> {
                        int row = table.getSelectedRow();
                        if (row < 0) { window.notice("Select a prerequisite first."); return; }
                        String from = (String) table.getValueAt(row, 0);
                        String to = (String) table.getValueAt(row, 1);
                        run(Permission.EDIT_GRAPH, "Removing prerequisite ...", () -> {
                            app.graph().removePrerequisite(course, from, to);
                            return null;
                        }, ignored -> prerequisites(course));
                    }), button("Back", this::show)), BorderLayout.SOUTH);
            window.showPage("Prerequisites", course + "  /  Topic dependencies", panel, this::show);
        });
    }

    private void addPrerequisite(String course) {
        run(Permission.EDIT_GRAPH, "Loading topic choices ...", () -> topicIds(course), ids -> {
            JComboBox<String> from = new JComboBox<>(ids);
            JComboBox<String> to = new JComboBox<>(ids);
            if (ids.length < 2) { window.notice("Add at least two knowledge points first."); return; }
            to.setSelectedIndex(1);
            if (window.confirm("Add prerequisite", form(new String[]{"Learn first", "Then learn"}, from, to))) {
                String first = (String) from.getSelectedItem();
                String second = (String) to.getSelectedItem();
                run(Permission.EDIT_GRAPH, "Adding prerequisite ...", () -> {
                    app.graph().addPrerequisite(course, first, second);
                    return null;
                }, ignored -> prerequisites(course));
            }
        });
    }

    private void questionBank(String course) {
        run(Permission.MANAGE_QUESTIONS, "Loading questions ...", () -> app.practice().bank(course), questions -> {
            JTable list = table(new String[]{"Topic", "Type", "Difficulty", "Question"}, questions.stream()
                    .map(q -> new Object[]{q.knowledgePointId(), QuestionEditor.typeLabel(q.type()), q.difficulty(), q.prompt()}).toList());
            JPanel panel = card(new BorderLayout(0, 8));
            panel.add(new JScrollPane(list));
            panel.add(row(button("Add question", () -> addQuestion(course)),
                    button("Edit selected", () -> {
                        int row = list.getSelectedRow();
                        if (row < 0) { window.notice("Select a question first."); return; }
                        editSelected(course, questions.get(list.convertRowIndexToModel(row)));
                    }),
                    button("Generate with tutor", () -> generateQuestion(course)), button("Back", this::show)), BorderLayout.SOUTH);
            window.showPage("Question bank", course + "  /  Questions used in adaptive practice", panel, this::show);
        });
    }

    private void addQuestion(String course) {
        run(Permission.MANAGE_QUESTIONS, "Loading topics ...", () -> topicIds(course), ids -> {
            if (ids.length == 0) { window.notice("Add a knowledge point first."); return; }
            editQuestion(course, new QuestionEditor(ids));
        });
    }

    private void editSelected(String course, Question question) {
        run(Permission.MANAGE_QUESTIONS, "Loading topics ...", () -> topicIds(course), ids -> {
            if (ids.length == 0) { window.notice("Add a knowledge point first."); return; }
            var record = QuestionFactory.toRecord(question, "teacher");
            editQuestion(course, new QuestionEditor(ids, record), "Edit question", true);
        });
    }

    private void editQuestion(String course, QuestionEditor editor) {
        editQuestion(course, editor, "Add question", false);
    }

    private void editQuestion(String course, QuestionEditor editor, String title, boolean update) {
        while (window.confirm(title, editor)) {
            try {
                var draft = editor.draft(course);
                window.job("Saving question ...", () -> {
                    window.require(Permission.MANAGE_QUESTIONS);
                    return update ? app.practice().updateQuestion(draft) : app.practice().addQuestion(draft);
                }, ignored -> questionBank(course), failure -> {
                    showQuestionError(failure);
                    editQuestion(course, editor, title, update);
                });
                return;
            } catch (IllegalArgumentException failure) {
                showQuestionError(failure);
            }
        }
    }

    private void showQuestionError(Throwable failure) {
        JOptionPane.showMessageDialog(window, window.messages.describe(failure), "Check question",
                JOptionPane.WARNING_MESSAGE);
    }

    private void generateQuestion(String course) {
        var tutor = window.tutor();
        if (tutor == null) { window.notice("Connect a provider in Tutor settings first."); return; }
        run(Permission.MANAGE_QUESTIONS, "Loading topics ...", () -> topicIds(course), ids -> {
            if (ids.length == 0) { window.notice("Add a knowledge point first."); return; }
            var point = new JComboBox<>(ids);
            var type = new JComboBox<>(QuestionType.values());
            var difficulty = new JComboBox<>(Difficulty.values());
            if (window.confirm("Generate and validate a question", form(new String[]{"Topic", "Type", "Difficulty"},
                    point, type, difficulty))) {
                String selected = (String) point.getSelectedItem();
                var kind = (QuestionType) type.getSelectedItem();
                var level = (Difficulty) difficulty.getSelectedItem();
                run(Permission.MANAGE_QUESTIONS, "Generating question ...",
                        () -> app.generator().generate(tutor, course, selected, level, kind), ignored -> questionBank(course));
            }
        });
    }

    private void documents(String course) {
        run(Permission.IMPORT_MATERIALS, "Loading materials ...", () -> app.knowledgeBase().documents(course), documents -> {
            JTable list = table(new String[]{"File", "Passages", "Imported"}, documents.stream()
                    .map(doc -> new Object[]{doc.fileName(), doc.chunkCount(), doc.importedAt().toLocalDate()}).toList());
            JPanel panel = card(new BorderLayout(0, 8));
            panel.add(new JScrollPane(list));
            panel.add(row(button("Import file", () -> importDocument(course)), button("Delete selected", () -> {
                int row = list.getSelectedRow();
                if (row < 0) { window.notice("Select a material first."); return; }
                var selected = documents.get(list.convertRowIndexToModel(row));
                if (window.confirm("Delete material", "Remove " + selected.fileName() + " and its searchable passages?")) {
                    run(Permission.IMPORT_MATERIALS, "Deleting material ...", () -> {
                        window.desktop.deleteMaterial(selected.id());
                        return null;
                    }, ignored -> documents(course));
                }
            }), button("Back", this::show)), BorderLayout.SOUTH);
            window.showPage("Course materials", course + "  /  Import TXT, Markdown or PDF", panel, this::show);
        });
    }

    private void importDocument(String course) {
        if (window.busy()) return;
        var picker = new JFileChooser();
        picker.setFileFilter(new FileNameExtensionFilter("Course materials (*.txt, *.md, *.pdf)", "txt", "md", "pdf"));
        if (picker.showOpenDialog(window) != JFileChooser.APPROVE_OPTION) return;
        var path = picker.getSelectedFile().toPath();
        run(Permission.IMPORT_MATERIALS, "Importing material ...", () -> window.desktop.importMaterial(course, path),
                ignored -> documents(course));
    }

    private void classProgress(String course) {
        run(Permission.VIEW_CLASS_PROGRESS, "Loading class progress ...", () -> {
            var learners = app.study().learnersIn(course);
            var names = app.auth().users();
            var rows = new java.util.ArrayList<Object[]>();
            for (String id : learners) {
                String name = names.stream().filter(account -> account.getId().equals(id))
                        .findFirst().map(account -> account.getDisplayName()).orElse("Legacy learner");
                var progress = app.study().courseProgress(id, course).values();
                int attempts = progress.stream().mapToInt(report -> report.attempts()).sum();
                int correct = progress.stream().mapToInt(report -> report.correct()).sum();
                rows.add(new Object[]{name, attempts, correct, LearningViews.percent(100.0 * correct / attempts)});
            }
            return rows;
        }, rows -> {
            JPanel panel = card(new BorderLayout(0, 8));
            panel.add(new JScrollPane(table(new String[]{"Learner", "Attempts", "Correct", "Accuracy"}, rows)));
            panel.add(row(button("Back", this::show)), BorderLayout.SOUTH);
            window.showPage("Class progress", course + "  /  Accounts with recorded practice", panel, this::show);
        });
    }

    private String[] topicIds(String course) throws java.io.IOException {
        return app.courses().find(course).getKnowledgePoints().stream().map(KnowledgePoint::getId).toArray(String[]::new);
    }

    private <T> void run(Permission permission, String message, Callable<T> work, Consumer<T> success) {
        if (window.busy()) return;
        window.job(message, () -> { window.require(permission); return work.call(); }, success);
    }
}

