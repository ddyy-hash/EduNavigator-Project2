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

    @Test void bundledDemoAccountIsEncryptedAndUnlocksWithPublishedPassword() throws Exception {
        var vault = CredentialVault.bundled();
        assertTrue(vault.isAvailable());
        assertEquals("deepseek", vault.provider());
        var raw = new String(CredentialVault.class.getResourceAsStream("/demo-account.properties").readAllBytes());
        String key = vault.unlock(vault.username(), "Group18-Demo");
        assertTrue(key.startsWith("sk-"));
        assertFalse(raw.contains(key), "the key must not be stored as plain text");
    }

    @Test void sessionKeyOverridesEnvironmentAndSignOutRestoresIt() throws Exception {
        var config = new ProviderConfig(Files.createTempDirectory("cfg").resolve("none.properties"), Map.of("DEEPSEEK_API_KEY", "env-key"));
        assertTrue(config.hasKey("deepseek"));
        assertFalse(config.hasKey("k3"));
        config.signIn("k3", "session-key");
        assertTrue(config.hasKey("k3"));
        config.signOut();
        assertFalse(config.hasKey("k3"));
        assertThrows(IllegalArgumentException.class, () -> config.signIn("deepseek", " "));
    }

    @Test void savedLocalKeyIsReloadedAfterRestart() throws Exception {
        var file = Files.createTempDirectory("cfg").resolve("config.local.properties");
        new ProviderConfig(file, Map.of()).saveLocalKey("deepseek", "remembered-key");
        assertTrue(new ProviderConfig(file, Map.of()).hasKey("deepseek"));
    }
}
