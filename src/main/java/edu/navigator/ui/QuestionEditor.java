package edu.navigator.ui;

import edu.navigator.quiz.Difficulty;
import edu.navigator.quiz.QuestionRecord;
import edu.navigator.quiz.QuestionType;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import static edu.navigator.ui.DesktopWidgets.*;

final class QuestionEditor extends JPanel {
    private final JComboBox<String> topic;
    private final JComboBox<QuestionType> type = new JComboBox<>(QuestionType.values());
    private final JComboBox<Difficulty> difficulty = new JComboBox<>(Difficulty.values());
    private final JTextArea prompt = text("", true, 3);
    private final JTextArea explanation = text("", true, 3);
    private final JTextArea options = text("", true, 4);
    private final JTextArea keywords = text("", true, 4);
    private final JTextField optionNumber = new JTextField(8);
    private final JComboBox<String> truth = new JComboBox<>(new String[]{"True", "False"});
    private final CardLayout answersLayout = new CardLayout();
    private final JPanel answers = new JPanel(answersLayout);
    private final String questionId;

    QuestionEditor(String[] topics) {
        this(topics, null);
    }

    /** Builds an empty editor, or one that starts from an existing question when {@code existing} is not null. */
    QuestionEditor(String[] topics, QuestionRecord existing) {
        super(new BorderLayout(0, 7));
        questionId = existing == null ? null : existing.id();
        topic = new JComboBox<>(topics);
        type.setRenderer((list, value, index, selected, focused) -> new DefaultListCellRenderer()
                .getListCellRendererComponent(list, typeLabel(value), index, selected, focused));
        difficulty.setSelectedItem(Difficulty.MEDIUM);
        add(form(new String[]{"Topic", "Question type", "Difficulty", "Question", "Explanation"},
                topic, type, difficulty, new JScrollPane(prompt), new JScrollPane(explanation)), BorderLayout.NORTH);
        answers.add(form(new String[]{"Options (one per line)", "Correct option number"},
                new JScrollPane(options), optionNumber), QuestionType.MULTIPLE_CHOICE.name());
        answers.add(form(new String[]{"Correct answer"}, truth), QuestionType.TRUE_FALSE.name());
        answers.add(form(new String[]{"Keywords (one per line)"}, new JScrollPane(keywords)), QuestionType.SHORT_ANSWER.name());
        add(answers, BorderLayout.CENTER);
        type.addActionListener(event -> answersLayout.show(answers, ((QuestionType) type.getSelectedItem()).name()));
        if (existing != null) fill(existing);
    }

    private void fill(QuestionRecord existing) {
        if (existing.knowledgePointId() != null) topic.setSelectedItem(existing.knowledgePointId());
        type.setSelectedItem(existing.type());
        difficulty.setSelectedItem(existing.difficulty() == null ? Difficulty.MEDIUM : existing.difficulty());
        prompt.setText(existing.prompt() == null ? "" : existing.prompt());
        explanation.setText(existing.explanation() == null ? "" : existing.explanation());
        options.setText(String.join("\n", existing.options()));
        keywords.setText(String.join("\n", existing.keywords()));
        if (existing.correctIndex() != null && existing.correctIndex() >= 0) {
            optionNumber.setText(String.valueOf(existing.correctIndex() + 1));
        }
        truth.setSelectedItem(Boolean.FALSE.equals(existing.trueAnswer()) ? "False" : "True");
        answersLayout.show(answers, existing.type().name());
    }

    QuestionRecord draft(String course) {
        QuestionType kind = (QuestionType) type.getSelectedItem();
        String values = kind == QuestionType.SHORT_ANSWER ? keywords.getText() : options.getText();
        String answer = kind == QuestionType.TRUE_FALSE ? truth.getItemAt(truth.getSelectedIndex()) : optionNumber.getText();
        return draft(questionId, course, (String) topic.getSelectedItem(), kind, prompt.getText(),
                (Difficulty) difficulty.getSelectedItem(), explanation.getText(), values, answer);
    }

    static QuestionRecord draft(String course, String topic, QuestionType type, String prompt, Difficulty difficulty,
                                String explanation, String values, String answer) {
        return draft(null, course, topic, type, prompt, difficulty, explanation, values, answer);
    }

    static QuestionRecord draft(String id, String course, String topic, QuestionType type, String prompt,
                                Difficulty difficulty, String explanation, String values, String answer) {
        return switch (type) {
            case MULTIPLE_CHOICE -> {
                List<String> options = lines(values);
                int correct;
                try {
                    correct = Integer.parseInt(answer.strip());
                } catch (NumberFormatException failure) {
                    throw new IllegalArgumentException("Enter the correct option number starting at 1.");
                }
                if (correct < 1 || correct > options.size()) {
                    throw new IllegalArgumentException("Enter the number of an option shown above.");
                }
                yield new QuestionRecord(id, course, topic, type, prompt, difficulty, explanation,
                        options, correct - 1, null, List.of(), "teacher");
            }
            case TRUE_FALSE -> new QuestionRecord(id, course, topic, type, prompt, difficulty, explanation,
                    List.of(), null, Boolean.valueOf(answer), List.of(), "teacher");
            case SHORT_ANSWER -> new QuestionRecord(id, course, topic, type, prompt, difficulty, explanation,
                    List.of(), null, null, lines(values), "teacher");
        };
    }

    private static List<String> lines(String values) {
        return values.lines().map(String::strip).filter(value -> !value.isEmpty()).toList();
    }

    static String typeLabel(QuestionType type) {
        return switch (type) {
            case MULTIPLE_CHOICE -> "Multiple choice";
            case TRUE_FALSE -> "True / false";
            case SHORT_ANSWER -> "Short answer";
        };
    }
}

