package edu.navigator.auth;

import edu.navigator.i18n.InvalidInputException;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Registration, sign-in and permission checks for teacher and student accounts. */
public final class AuthService {
    /** Demonstration only: published in the README and report so the marker can sign in. */
    public static final String DEMO_PASSWORD = "Group18-Demo";
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{3,20}");
    private static final int MIN_PASSWORD = 8;

    private final UserRepository repository;
    private final PasswordHasher hasher;

    public AuthService(UserRepository repository, PasswordHasher hasher) {
        this.repository = Objects.requireNonNull(repository);
        this.hasher = Objects.requireNonNull(hasher);
    }

    public User register(String username, String displayName, String password, Role role) throws IOException {
        String name = username == null ? "" : username.trim();
        if (!USERNAME.matcher(name).matches()) throw new InvalidInputException("auth.usernameInvalid");
        if (password == null || password.length() < MIN_PASSWORD) throw new InvalidInputException("auth.passwordShort", MIN_PASSWORD);
        if (role == null) throw new InvalidInputException("auth.roleRequired");
        if (find(name).isPresent()) throw new InvalidInputException("auth.usernameTaken", name);
        String salt = hasher.newSalt();
        UserRecord record = new UserRecord(UUID.randomUUID().toString(), name,
                displayName == null || displayName.isBlank() ? name : displayName.trim(), role, hasher.hash(password, salt), salt);
        repository.save(record);
        return UserFactory.fromRecord(record);
    }

    /** Returns the account, or throws auth.wrong without revealing which part was wrong. */
    public User login(String username, String password) throws IOException {
        Optional<UserRecord> record = find(username == null ? "" : username.trim());
        if (record.isEmpty() || !hasher.matches(password, record.get().salt(), record.get().passwordHash())) {
            throw new InvalidInputException("auth.wrong");
        }
        return UserFactory.fromRecord(record.get());
    }

    /** Demonstration only: creates teacher / student with the published password when no account exists. */
    public boolean seedDemoUsers() throws IOException {
        if (!repository.findAll().isEmpty()) return false;
        register("teacher", "Demo Teacher", DEMO_PASSWORD, Role.TEACHER);
        register("student", "Demo Student", DEMO_PASSWORD, Role.STUDENT);
        return true;
    }

    /** All accounts as User objects (no password data), e.g. for showing learner names to a teacher. */
    public java.util.List<User> users() throws IOException {
        return repository.findAll().stream().map(UserFactory::fromRecord).toList();
    }

    public void requires(User user, Permission permission) {
        if (user == null || !user.can(permission)) throw new InvalidInputException("auth.denied");
    }

    private Optional<UserRecord> find(String username) throws IOException {
        String wanted = username.toLowerCase(Locale.ROOT);
        return repository.findAll().stream().filter(u -> u.username().toLowerCase(Locale.ROOT).equals(wanted)).findFirst();
    }
}
