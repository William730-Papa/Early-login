package io.github.william730papa.earlylogin.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Atomic JSON configuration store with a lock-free volatile compiled snapshot
 * for hot-reload across the Render and Netty IO threads.
 */
public final class ConfigStore {

    public static final String CONFIG_FILE_NAME = "earlylogin.json";
    public static final String KEY_FILE_NAME = "earlylogin.key";
    private static final Logger LOGGER = LoggerFactory.getLogger("earlylogin");
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path configDir;
    private final Path configFile;
    private final PasswordCodec codec;
    private volatile EarlyLoginConfig.CompiledSnapshot currentSnapshot;

    public ConfigStore(Path configDir) {
        this.configDir = configDir;
        this.configFile = configDir.resolve(CONFIG_FILE_NAME);
        this.codec = new PasswordCodec(configDir.resolve(KEY_FILE_NAME));
        this.currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(EarlyLoginConfig.defaults());
    }

    public Path configFile() {
        return configFile;
    }

    public PasswordCodec codec() {
        return codec;
    }

    public EarlyLoginConfig get() {
        return currentSnapshot.config();
    }

    public EarlyLoginConfig.CompiledSnapshot snapshot() {
        return currentSnapshot;
    }

    public synchronized void init() {
        if (!Files.exists(configFile)) {
            EarlyLoginConfig defaults = EarlyLoginConfig.defaults();
            try {
                writeAtomically(defaults);
            } catch (IOException e) {
                LOGGER.warn("EarlyLogin failed to write default config file: {}", e.getMessage());
            }
            currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(defaults);
            return;
        }
        reload();
    }

    public synchronized void reload() {
        if (!Files.exists(configFile)) {
            currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(EarlyLoginConfig.defaults());
            return;
        }
        try {
            String raw = Files.readString(configFile, StandardCharsets.UTF_8);
            EarlyLoginConfig parsed = GSON.fromJson(raw, EarlyLoginConfig.class);
            if (parsed == null) {
                backupCorruptFile();
                EarlyLoginConfig defaults = EarlyLoginConfig.defaults();
                writeAtomically(defaults);
                currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(defaults);
                return;
            }
            EarlyLoginConfig normalized = parsed.normalized();
            currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(normalized);
        } catch (JsonParseException e) {
            LOGGER.warn("EarlyLogin config JSON is corrupt; backing up and loading defaults");
            backupCorruptFile();
            EarlyLoginConfig defaults = EarlyLoginConfig.defaults();
            try {
                writeAtomically(defaults);
            } catch (IOException writeErr) {
                LOGGER.warn("EarlyLogin failed to write default config after backup: {}", writeErr.getMessage());
            }
            currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(defaults);
        } catch (IOException e) {
            LOGGER.warn("EarlyLogin failed to read config file: {}", e.getMessage());
        }
    }

    public synchronized SaveResult saveAndReload(EarlyLoginConfig next) {
        if (next == null) {
            return SaveResult.failure(List.of("Configuration cannot be null"));
        }
        List<String> errors = next.validate();
        if (!errors.isEmpty()) {
            return SaveResult.failure(errors);
        }
        try {
            writeAtomically(next);
            currentSnapshot = EarlyLoginConfig.CompiledSnapshot.compile(next);
            return SaveResult.ok();
        } catch (IOException e) {
            LOGGER.warn("EarlyLogin failed to save config file: {}", e.getMessage());
            return SaveResult.failure(List.of("Failed to write config file: " + e.getMessage()));
        }
    }

    private void writeAtomically(EarlyLoginConfig config) throws IOException {
        Files.createDirectories(configDir);
        Path tmp = configDir.resolve(CONFIG_FILE_NAME + ".tmp");
        String json = GSON.toJson(config);
        Files.writeString(tmp, json, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void backupCorruptFile() {
        try {
            String ts = LocalDateTime.now().format(BACKUP_TS);
            Path backup = configDir.resolve(CONFIG_FILE_NAME + ".corrupt-" + ts);
            int suffix = 1;
            while (Files.exists(backup)) {
                backup = configDir.resolve(CONFIG_FILE_NAME + ".corrupt-" + ts + "-" + suffix++);
            }
            Files.move(configFile, backup, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.warn("EarlyLogin backed up corrupt config to {}", backup.getFileName());
        } catch (IOException e) {
            LOGGER.warn("EarlyLogin failed to back up corrupt config: {}", e.getMessage());
        }
    }

    public record SaveResult(boolean success, List<String> errors) {
        public static SaveResult ok() {
            return new SaveResult(true, List.of());
        }

        public static SaveResult failure(List<String> errors) {
            return new SaveResult(false, List.copyOf(errors));
        }
    }
}
