package edu.navigator.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Owns one embedded Derby database and keeps JDBC resource handling out of business services. */
public final class DatabaseManager implements AutoCloseable {
    @FunctionalInterface interface Query<T> { T run(Connection connection) throws SQLException; }
    @FunctionalInterface public interface Operation<T> { T run() throws IOException; }
    private final ThreadLocal<Connection> activeTransaction = new ThreadLocal<>();
    private final String url;

    public DatabaseManager(Path directory) throws IOException {
        Files.createDirectories(directory);
        url = "jdbc:derby:" + directory.toAbsolutePath().resolve("edunavigator");
        write(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String ddl : DerbySchema.TABLES) {
                    try {
                        statement.executeUpdate(ddl);
                    } catch (SQLException failure) {
                        if (!"X0Y32".equals(failure.getSQLState())) throw failure;
                    }
                }
            }
            return null;
        });
    }

    public RepositorySet repositories() { return new RepositorySet(this); }

    <T> T read(Query<T> query) throws IOException {
        Connection active = activeTransaction.get();
        if (active != null) return execute(query, active);
        try (Connection connection = DriverManager.getConnection(url)) {
            return query.run(connection);
        } catch (SQLException failure) {
            throw new IOException("Could not read the local database.", failure);
        }
    }

    private <T> T execute(Query<T> query, Connection connection) throws IOException {
        try {
            return query.run(connection);
        } catch (SQLException failure) {
            throw new IOException("A local database operation failed.", failure);
        }
    }

    synchronized <T> T write(Query<T> query) throws IOException {
        Connection active = activeTransaction.get();
        if (active != null) return execute(query, active);
        return transaction(() -> execute(query, activeTransaction.get()));
    }

    public synchronized <T> T transaction(Operation<T> work) throws IOException {
        if (activeTransaction.get() != null) return work.run();
        try (Connection connection = DriverManager.getConnection(url + ";create=true")) {
            connection.setAutoCommit(false);
            activeTransaction.set(connection);
            try {
                T result = work.run();
                connection.commit();
                return result;
            } catch (SQLException | IOException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            } finally {
                activeTransaction.remove();
            }
        } catch (SQLException failure) {
            throw new IOException("Could not save to the local database.", failure);
        }
    }

    public void initializeOnce(Operation<Void> seed) throws IOException {
        transaction(() -> {
            Connection connection = activeTransaction.get();
            if (execute(c -> Jdbc.select(c, "SELECT id FROM bootstrap_state", row -> row.getInt(1)), connection).isEmpty()) {
                seed.run();
                execute(c -> Jdbc.update(c, "INSERT INTO bootstrap_state VALUES (1)"), connection);
            }
            return null;
        });
    }


    @Override public synchronized void close() throws IOException {
        try (Connection ignored = DriverManager.getConnection(url + ";shutdown=true")) {
            throw new IOException("Unexpected response from Derby shutdown.");
        } catch (SQLException failure) {
            if (!"08006".equals(failure.getSQLState())) {
                throw new IOException("Could not close the local database.", failure);
            }
        }
    }
}

