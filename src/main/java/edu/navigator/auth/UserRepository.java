package edu.navigator.auth;

import java.io.IOException;
import java.util.List;

/** Storage port for accounts. */
public interface UserRepository {
    List<UserRecord> findAll() throws IOException;
    void save(UserRecord user) throws IOException;
}
