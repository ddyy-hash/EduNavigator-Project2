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
        try (Connection connection = DriverManager.getConnection(url)) {
            return query.run(connection);
        } catch (SQLException failure) {
            throw new IOException("Could not read the local database.", failure);
        }
    }

    synchronized <T> T write(Query<T> query) throws IOException {
        try (Connection connection = DriverManager.getConnection(url + ";create=true")) {
            connection.setAutoCommit(false);
            try {
                T result = query.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IOException("Could not save to the local database.", failure);
        }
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

