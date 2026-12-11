package edu.navigator.persistence;

import java.io.IOException;
import java.util.List;
import static edu.navigator.persistence.Jdbc.select;
import static edu.navigator.persistence.Jdbc.update;

import edu.navigator.auth.UserRepository;
import edu.navigator.auth.UserRecord;
import edu.navigator.auth.Role;
import java.util.Locale;

final class UserDao implements UserRepository {
    private final DatabaseManager database;

    UserDao(DatabaseManager database) { this.database = database; }

    @Override public List<UserRecord> findAll() throws IOException {
        return database.read(connection -> select(connection, "SELECT * FROM accounts ORDER BY username_key",
                row -> new UserRecord(row.getString("id"), row.getString("username"), row.getString("display_name"),
                        Role.valueOf(row.getString("account_role")), row.getString("password_hash"), row.getString("salt"))));
    }

    @Override public void save(UserRecord user) throws IOException {
        database.write(connection -> {
            update(connection, "DELETE FROM accounts WHERE id = ?", user.id());
            update(connection, "INSERT INTO accounts VALUES (?, ?, ?, ?, ?, ?, ?)", user.id(), user.username(),
                    user.username().toLowerCase(Locale.ROOT), user.displayName(), user.role().name(),
                    user.passwordHash(), user.salt());
            return null;
        });
    }
}

