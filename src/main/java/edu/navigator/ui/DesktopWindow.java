package edu.navigator.ui;

import edu.navigator.auth.AuthService;
import edu.navigator.auth.Permission;
import edu.navigator.auth.Role;
import edu.navigator.auth.User;
import edu.navigator.i18n.Language;
import edu.navigator.i18n.Messages;
import edu.navigator.model.Course;
import edu.navigator.service.AiTutor;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import static edu.navigator.ui.DesktopWidgets.*;

final class DesktopWindow extends JFrame {
    final DesktopServices desktop;
    final AppServices app;
    final LearningViews learning;
    final TeachingViews teaching;
    final Messages messages = Messages.of(Language.EN);
    private final JPanel root = new JPanel(new BorderLayout());
    private final JPanel content = new JPanel(new BorderLayout());
    private final JPanel navigation = column();
    private final JLabel status = label(" ", 13, false);
    private final JComboBox<Course> courses = new JComboBox<>();
    private final CardLayout shell = new CardLayout();
    private User user;
    private AiTutor tutor;
    private Runnable refresh;
    private boolean changingCourses;
    private boolean busy;
    private boolean closing;
    private boolean disposed;

    DesktopWindow(DesktopServices desktop) {
        super("EduNavigator | Learning workspace");
        this.desktop = desktop;
        app = desktop.app();
        learning = new LearningViews(this);
        teaching = new TeachingViews(this);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { close(); }
        });
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setMinimumSize(new Dimension(Math.min(850, screen.width - 50), Math.min(590, screen.height - 80)));
        setSize(Math.min(1100, screen.width - 50), Math.min(730, screen.height - 80));
        setLocationRelativeTo(null);
        root.setLayout(shell);
        setContentPane(root);
        root.add(signIn(), "sign-in");
        root.add(workspace(), "workspace");
        shell.show(root, "sign-in");
    }

    private JPanel signIn() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(LIGHT);
        var username = new JTextField(20);
        var password = new JPasswordField(20);
        var feedback = label(" ", 13, false);
        feedback.setForeground(new Color(160, 49, 51));
        Runnable login = () -> {
            if (busy) return;
            feedback.setText("Signing in ...");
            String name = username.getText();
            String credential = new String(password.getPassword());
            job("Signing in ...", () -> app.auth().login(name, credential), account -> {
                password.setText("");
                feedback.setText(" ");
                enter(account);
            }, error -> feedback.setText(messages.describe(error)));
        };

        var box = card(new BorderLayout(0, 18));
        JPanel title = column();
        title.add(label("EduNavigator", 32, true));
        title.add(label("Sign in to your learning workspace", 15, false));
        box.add(title, BorderLayout.NORTH);
        box.add(form(new String[]{"Username", "Password"}, username, password), BorderLayout.CENTER);
        JPanel actions = column();
        actions.add(feedback);
        JButton signIn = button("Sign in", login);
        password.addActionListener(event -> login.run());
        actions.add(row(signIn, button("Create student account", this::register)));
        actions.add(row(label("Demo accounts", 12, true),
                button("Use student", () -> { username.setText("student"); password.setText(AuthService.DEMO_PASSWORD); }),
                button("Use teacher", () -> { username.setText("teacher"); password.setText(AuthService.DEMO_PASSWORD); })));
        box.add(actions, BorderLayout.SOUTH);
        panel.add(box);
        return panel;
    }

    private void register() {
        if (busy) return;
        JTextField username = new JTextField(18);
        JTextField display = new JTextField(18);
        JPasswordField password = new JPasswordField(18);
        if (confirm("Create student account", form(new String[]{"Username", "Display name", "Password (8+ characters)"},
                username, display, password))) {
            job("Creating account ...", () -> app.auth().register(username.getText(), display.getText(),
                    new String(password.getPassword()), Role.STUDENT), this::enter);
        }
    }

    private JPanel workspace() {
        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(LIGHT);
        var header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(new EmptyBorder(12, 18, 12, 18));
        header.add(label("EduNavigator", 22, true), BorderLayout.WEST);
        courses.setPreferredSize(new Dimension(295, 30));
        courses.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean hasFocus) {
                return super.getListCellRendererComponent(list,
                        value instanceof Course course ? course.getId() + "  |  " + course.getTitle() : value,
                        index, selected, hasFocus);
            }
        });
        courses.addActionListener(event -> {
            if (!changingCourses && refresh != null && courses.getSelectedItem() != null) refresh.run();
        });
        header.add(row(label("Active course", 13, true), courses, button("Sign out", this::signOut)), BorderLayout.EAST);
        workspace.add(header, BorderLayout.NORTH);
        navigation.setOpaque(true);
        navigation.setBackground(new Color(228, 238, 251));
        navigation.setBorder(new EmptyBorder(16, 13, 16, 13));
        navigation.setPreferredSize(new Dimension(178, 0));
        workspace.add(navigation, BorderLayout.WEST);
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(16, 18, 12, 18));
        workspace.add(content, BorderLayout.CENTER);
        status.setBorder(new EmptyBorder(7, 18, 9, 18));
        status.setForeground(MUTED);
        workspace.add(status, BorderLayout.SOUTH);
        return workspace;
    }

    private void enter(User account) {
        user = account;
        refresh = null;
        navigation.removeAll();
        navigation.add(label(account.getDisplayName(), 15, true));
        navigation.add(label(account.role() == Role.TEACHER ? "Teacher" : "Student", 12, false));
        navigation.add(Box.createVerticalStrut(15));
        nav("Overview", learning::overview);
        nav("Adaptive practice", learning::practice);
        nav("Learning path", learning::path);
        nav("Study plans", learning::plans);
        nav("Materials & tutor", learning::materials);
        if (account.can(Permission.MANAGE_COURSES)) {
            navigation.add(Box.createVerticalStrut(12));
            nav("Teaching workspace", teaching::show);
        }
        navigation.add(Box.createVerticalGlue());
        nav("Tutor settings", this::provider);
        shell.show(root, "workspace");
        reloadCourses(null, learning::overview);
    }

    private void nav(String text, Runnable action) {
        JButton button = button(text, () -> { if (!busy) action.run(); });
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        navigation.add(button);
        navigation.add(Box.createVerticalStrut(5));
    }

    void reloadCourses(String selectedId, Runnable next) {
        job("Loading courses ...", app.courses()::listCourses, items -> {
            changingCourses = true;
            try {
                courses.setModel(new DefaultComboBoxModel<>(items.toArray(Course[]::new)));
                if (selectedId != null) items.stream().filter(item -> item.getId().equals(selectedId))
                        .findFirst().ifPresent(courses::setSelectedItem);
            } finally {
                changingCourses = false;
            }
            next.run();
        });
    }

    void showPage(String title, String subtitle, JComponent body, Runnable reload) {
        refresh = reload;
        content.removeAll();
        var heading = column();
        heading.add(label(title, 26, true));
        var detail = label(subtitle, 13, false);
        detail.setForeground(MUTED);
        heading.add(detail);
        heading.setBorder(new EmptyBorder(0, 0, 15, 0));
        content.add(heading, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
    }

    String courseId() { return ((Course) courses.getSelectedItem()).getId(); }
    User user() { return user; }
    AiTutor tutor() { return tutor; }
    boolean busy() { return busy; }

    boolean requireCourse() {
        if (courses.getSelectedItem() != null) return true;
        status.setText("Create a course before using this page.");
        return false;
    }

    void notice(String message) { status.setText(message); }

    boolean confirm(String title, Object panel) {
        return !busy && JOptionPane.showConfirmDialog(this, panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    void require(Permission permission) {
        app.auth().requires(user, permission);
    }

    private void provider() {
        JComboBox<String> providers = new JComboBox<>(new String[]{"DeepSeek", "Kimi"});
        JPasswordField key = new JPasswordField(24);
        JPanel pane = column();
        pane.add(label("Leave the key empty to use a configured environment key.", 13, false));
        pane.add(form(new String[]{"Provider", "Session API key"}, providers, key));
        String[] actions = {"Connect", "Work offline", "Cancel"};
        int choice = JOptionPane.showOptionDialog(this, pane, "Tutor settings", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, actions, actions[2]);
        if (choice == 1) {
            app.providerConfig().signOut();
            tutor = null;
            notice("Offline mode. Course material search remains available.");
            if (refresh != null) refresh.run();
        }
        if (choice != 0) return;
        String provider = providers.getSelectedIndex() == 0 ? "deepseek" : "k3";
        String credential = new String(key.getPassword());
        job("Connecting tutor ...", () -> {
            if (!credential.isBlank()) app.providerConfig().signIn(provider, credential);
            return app.providerConfig().create(provider);
        }, selected -> {
            tutor = selected;
            if (refresh != null) refresh.run();
            notice("Tutor configured: " + selected.providerName() + " / " + selected.modelName());
        });
    }

    private void signOut() {
        if (busy) return;
        app.providerConfig().signOut();
        tutor = null;
        user = null;
        refresh = null;
        shell.show(root, "sign-in");
    }

    <T> void job(String message, Callable<T> work, Consumer<T> success) {
        job(message, work, success, this::showError);
    }

    <T> void job(String message, Callable<T> work, Consumer<T> success, Consumer<Throwable> onError) {
        if (busy || closing) return;
        busy = true;
        courses.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        notice(message);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }

            @Override protected void done() {
                busy = false;
                courses.setEnabled(true);
                setCursor(Cursor.getDefaultCursor());
                notice(" ");
                if (closing) { close(); return; }
                try {
                    success.accept(get());
                } catch (ExecutionException error) {
                    onError.accept(error.getCause());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    onError.accept(error);
                } catch (RuntimeException error) {
                    onError.accept(error);
                }
            }
        }.execute();
    }

    private void showError(Throwable error) {
        String message = messages.describe(error);
        notice(message);
        JOptionPane.showMessageDialog(this, message, "EduNavigator", JOptionPane.WARNING_MESSAGE);
    }

    private void close() {
        closing = true;
        if (busy || disposed) return;
        disposed = true;
        try {
            desktop.close();
        } catch (Exception error) {
            showError(error);
        } finally {
            dispose();
        }
    }
}

