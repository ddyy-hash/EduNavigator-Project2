package edu.navigator.auth;

import edu.navigator.i18n.InvalidInputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    @TempDir Path dir;

    private AuthService service() { return new AuthService(new FileUserRepository(dir.resolve("users.json")), new Pbkdf2PasswordHasher()); }

    @Test void registeredUserCanSignInAndGetsTheRightSubclass() throws Exception {
        var auth = service();
        auth.register("alice", "Alice", "correct-horse", Role.TEACHER);
        User user = auth.login("ALICE", "correct-horse");
        assertInstanceOf(Teacher.class, user);
        assertEquals("Alice", user.getDisplayName());
    }

    @Test void wrongPasswordAndUnknownUserGiveTheSameError() throws Exception {
        var auth = service();
        auth.register("bob_1", null, "password123", Role.STUDENT);
        var wrongPassword = assertThrows(InvalidInputException.class, () -> auth.login("bob_1", "password124"));
        var unknownUser = assertThrows(InvalidInputException.class, () -> auth.login("nobody", "password123"));
        assertEquals("auth.wrong", wrongPassword.key());
        assertEquals(wrongPassword.key(), unknownUser.key());
    }

    @Test void rejectsDuplicateUsernameIgnoringCase() throws Exception {
        var auth = service();
        auth.register("carol", null, "password123", Role.STUDENT);
        var error = assertThrows(InvalidInputException.class, () -> auth.register("Carol", null, "password456", Role.TEACHER));
        assertEquals("auth.usernameTaken", error.key());
    }

    @Test void validatesUsernamePasswordAndRole() {
        var auth = service();
        assertEquals("auth.usernameInvalid", assertThrows(InvalidInputException.class, () -> auth.register("ab", null, "password123", Role.STUDENT)).key());
        assertEquals("auth.usernameInvalid", assertThrows(InvalidInputException.class, () -> auth.register("bad name", null, "password123", Role.STUDENT)).key());
        assertEquals("auth.passwordShort", assertThrows(InvalidInputException.class, () -> auth.register("dave", null, "short", Role.STUDENT)).key());
        assertEquals("auth.roleRequired", assertThrows(InvalidInputException.class, () -> auth.register("dave", null, "password123", null)).key());
    }

    @Test void storesOnlySaltedHashes() throws Exception {
        var auth = service();
        auth.register("erin", null, "secret-password", Role.STUDENT);
        auth.register("frank", null, "secret-password", Role.STUDENT);
        String stored = Files.readString(dir.resolve("users.json"));
        assertFalse(stored.contains("secret-password"));
        var records = new FileUserRepository(dir.resolve("users.json")).findAll();
        assertNotEquals(records.get(0).passwordHash(), records.get(1).passwordHash(), "different salts give different hashes");
    }

    @Test void seedsDemoAccountsOnlyOnce() throws Exception {
        var auth = service();
        assertTrue(auth.seedDemoUsers());
        assertFalse(auth.seedDemoUsers());
        assertInstanceOf(Teacher.class, auth.login("teacher", AuthService.DEMO_PASSWORD));
        assertInstanceOf(Student.class, auth.login("student", AuthService.DEMO_PASSWORD));
        assertEquals(2, new FileUserRepository(dir.resolve("users.json")).findAll().size());
    }

    @Test void permissionsDependOnRole() {
        User student = new Student("1", "s", null);
        User teacher = new Teacher("2", "t", null);
        assertTrue(student.can(Permission.PRACTISE));
        assertFalse(student.can(Permission.IMPORT_MATERIALS));
        assertTrue(teacher.can(Permission.IMPORT_MATERIALS));
        var auth = service();
        assertEquals("auth.denied", assertThrows(InvalidInputException.class, () -> auth.requires(student, Permission.EDIT_GRAPH)).key());
        assertDoesNotThrow(() -> auth.requires(teacher, Permission.EDIT_GRAPH));
    }

    @Test void accountsSurviveARestart() throws Exception {
        service().register("grace", "Grace", "password123", Role.TEACHER);
        assertEquals("grace", service().login("grace", "password123").getUsername());
    }

    @Test void hasherMatchesOnlyTheOriginalPassword() {
        var hasher = new Pbkdf2PasswordHasher();
        String salt = hasher.newSalt();
        String hash = hasher.hash("abc12345", salt);
        assertTrue(hasher.matches("abc12345", salt, hash));
        assertFalse(hasher.matches("abc12346", salt, hash));
        assertFalse(hasher.matches(null, salt, hash));
    }
}
