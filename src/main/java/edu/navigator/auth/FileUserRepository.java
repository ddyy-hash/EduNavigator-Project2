package edu.navigator.auth;

import edu.navigator.repository.JsonFile;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Accounts in a UTF-8 JSON file (users.json); a save replaces the account with the same ID. */
public final class FileUserRepository implements UserRepository {
    public static final String FILE_NAME = "users.json";
    private final JsonFile<UserRecord> file;

    public FileUserRepository(Path path) { file = new JsonFile<>(path, UserRecord.class); }

    @Override public List<UserRecord> findAll() throws IOException { return file.read(); }

    @Override public void save(UserRecord user) throws IOException {
        List<UserRecord> users = file.read();
        users.removeIf(existing -> existing.id().equals(user.id()));
        users.add(user);
        file.write(users);
    }
}
