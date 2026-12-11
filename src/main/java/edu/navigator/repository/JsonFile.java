package edu.navigator.repository;

import edu.navigator.i18n.LocalizedIOException;
import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** A UTF-8 JSON array file. A temporary file is replaced only after a complete write. */
public final class JsonFile<T> {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting()
            .registerTypeAdapter(LocalDateTime.class, (JsonSerializer<LocalDateTime>) (v,t,c) -> new JsonPrimitive(v.toString()))
            .registerTypeAdapter(LocalDateTime.class, (JsonDeserializer<LocalDateTime>) (v,t,c) -> LocalDateTime.parse(v.getAsString()))
            .registerTypeAdapter(LocalDate.class, (JsonSerializer<LocalDate>) (v,t,c) -> new JsonPrimitive(v.toString()))
            .registerTypeAdapter(LocalDate.class, (JsonDeserializer<LocalDate>) (v,t,c) -> LocalDate.parse(v.getAsString()))
            .create();
    private final Path path;
    private final Class<T> itemType;

    public JsonFile(Path path, Class<T> itemType) { this.path = path.toAbsolutePath(); this.itemType = itemType; }

    public List<T> read() throws IOException {
        if (!Files.exists(path)) return new ArrayList<>();
        try {
            var tree = JsonParser.parseString(Files.readString(path));
            if (!tree.isJsonArray()) throw new JsonParseException("Expected JSON array");
            List<T> items = JSON.fromJson(tree, TypeToken.getParameterized(ArrayList.class, itemType).getType());
            if (items.stream().anyMatch(Objects::isNull)) throw new JsonParseException("Null record");
            return items;
        } catch (RuntimeException ex) {
            throw new LocalizedIOException(ex, "error.data.invalid", path.getFileName());
        }
    }

    public void write(List<T> items) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = Files.createTempFile(path.getParent(), "edunavigator-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(items) + System.lineSeparator());
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
