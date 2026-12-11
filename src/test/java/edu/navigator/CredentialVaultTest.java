package edu.navigator;

import edu.navigator.service.CredentialVault;
import edu.navigator.service.ProviderConfig;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CredentialVaultTest {
    @Test void unlocksOnlyWithCorrectUsernameAndPassword() throws Exception {
        var vault = new CredentialVault(CredentialVault.seal("marker", "deepseek", "pass-1", "secret-key-123"));
        assertEquals("secret-key-123", vault.unlock("MARKER", "pass-1"));
        assertThrows(IllegalArgumentException.class, () -> vault.unlock("marker", "wrong"));
        assertThrows(IllegalArgumentException.class, () -> vault.unlock("someone", "pass-1"));
    }

}
