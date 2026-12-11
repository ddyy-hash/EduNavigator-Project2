package edu.navigator;

import edu.navigator.service.ProviderConfig;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ProviderConfigTest {
    @Test void resolvesOfficialK3DefaultsWithoutExposingKey() throws Exception {
        var file = Files.createTempFile("config", ".properties");
        Files.writeString(file, "KIMI_API_KEY=local-test-key\n");
        var config = new ProviderConfig(file, Map.of());
        var tutor = config.create("k3");
        assertEquals("k3", tutor.providerName());
        assertEquals("kimi-k3", tutor.modelName());
        assertTrue(config.describe("k3").contains("kimi-k3"));
        assertFalse(config.describe("k3").contains("local-test-key"));
    }

    @Test void environmentOverridesLocalConfiguration() throws Exception {
        var file = Files.createTempFile("config", ".properties");
        Files.writeString(file, "KIMI_API_KEY=local\nKIMI_MODEL=local-model\n");
        var config = new ProviderConfig(file, Map.of("KIMI_API_KEY", "environment-key", "KIMI_MODEL", "kimi-k3"));
        assertEquals("kimi-k3", config.create("k3").modelName());
    }
}
