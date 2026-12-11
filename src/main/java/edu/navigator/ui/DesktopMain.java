package edu.navigator.ui;

import edu.navigator.i18n.Language;
import edu.navigator.i18n.Messages;
import java.nio.file.Path;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class DesktopMain {
    private DesktopMain() { }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--console")) {
            Main.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        Path directory = Path.of(System.getProperty("edunavigator.data", "data"));
        System.setProperty("derby.stream.error.file", directory.toAbsolutePath().resolve("derby.log").toString());
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            DesktopServices services = DesktopServices.open(directory, System.getenv());
            SwingUtilities.invokeLater(() -> new DesktopWindow(services).setVisible(true));
        } catch (Exception failure) {
            JOptionPane.showMessageDialog(null, Messages.of(Language.EN).describe(failure),
                    "EduNavigator could not start", JOptionPane.ERROR_MESSAGE);
        }
    }
}

