package edu.navigator.ui;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.Language;
import edu.navigator.i18n.Messages;
import java.io.Console;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Scanner;
import java.util.function.Consumer;

/**
 * Terminal input and translated output shared by every screen.
 * /back and /quit work at any prompt; /lang switches language and redraws the current screen.
 */
final class ConsoleIO {
    static final class EndSession extends RuntimeException { }
    static final class Cancelled extends RuntimeException { }
    /** Thrown after /lang so the current screen is drawn again in the new language. */
    static final class LanguageChanged extends RuntimeException { }

    private final Scanner scanner;
    private final PrintStream out;
    private Messages text = Messages.of(Language.EN);
    private Consumer<ConsoleIO> languageCommand = io -> { };

    ConsoleIO(InputStream in, PrintStream out) { this(in, out, StandardCharsets.UTF_8); }

    ConsoleIO(InputStream in, PrintStream out, Charset inputCharset) { this.scanner = new Scanner(in, inputCharset); this.out = out; }

    /**
     * Uses the terminal's own character set, so Chinese displays and types correctly in a GBK
     * (code page 936) or UTF-8 (chcp 65001, macOS, Linux) console. Redirected I/O uses UTF-8.
     */
    static ConsoleIO forTerminal() {
        Console console = System.console();
        Charset charset = console != null ? console.charset() : charsetProperty("stdout.encoding");
        return new ConsoleIO(System.in, new PrintStream(new FileOutputStream(FileDescriptor.out), true, charset), charset);
    }

    private static Charset charsetProperty(String name) {
        try { return Charset.forName(System.getProperty(name, "UTF-8")); }
        catch (IllegalArgumentException ex) { return StandardCharsets.UTF_8; }
    }

    Language language() { return text.language(); }
    void setLanguage(Language language) { text = Messages.of(language); }
    void onLanguageCommand(Consumer<ConsoleIO> action) { languageCommand = action; }

    String t(String key, Object... args) { return text.get(key, args); }
    String describe(Throwable error) { return text.describe(error); }
    void say(String key, Object... args) { out.println(t(key, args)); }
    void println(String line) { out.println(line); }

    /** Reads a line for a translated prompt key. */
    String ask(String key, Object... args) {
        out.print(t(key, args) + " ");
        if (!scanner.hasNextLine()) throw new EndSession();
        String value = scanner.nextLine().trim();
        if (value.equalsIgnoreCase("/quit")) throw new EndSession();
        if (value.equalsIgnoreCase("/back")) throw new Cancelled();
        if (value.equalsIgnoreCase("/lang")) { languageCommand.accept(this); throw new LanguageChanged(); }
        return value;
    }

    String askRequired(String key, Object... args) {
        String value = ask(key, args);
        if (value.isBlank()) throw new InvalidInputException("error.value.blank");
        return value;
    }

    int askInt(String key) {
        try { return Integer.parseInt(askRequired(key)); }
        catch (NumberFormatException ex) { throw new InvalidInputException("error.number"); }
    }

    LocalDate askDate(String key) {
        try { return LocalDate.parse(askRequired(key)); }
        catch (DateTimeException ex) { throw new InvalidInputException("error.date.format"); }
    }

    boolean askYesNo(String key) {
        while (true) {
            String answer = ask(key);
            if (answer.equalsIgnoreCase("y") || answer.equals("是")) return true;
            if (answer.equalsIgnoreCase("n") || answer.equals("否")) return false;
            say("input.yesNo");
        }
    }
}
