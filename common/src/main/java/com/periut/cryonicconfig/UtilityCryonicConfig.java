package com.periut.cryonicconfig;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class UtilityCryonicConfig {
    public static final String MOD_ID = "cryonicconfig";

    // Map to store all mod configs
    public static final HashMap<String, ConfigStorage> SERVER_CONFIG = new HashMap<>();
    public static final HashMap<String, ConfigStorage> LOCAL_CONFIG = new HashMap<>();

    // Keeps whole numbers whole, so a hand-edited 5 is not rewritten as 5.0
    private static final Gson GSON = new GsonBuilder().setObjectToNumberStrategy(ToNumberPolicy.LONG_OR_DOUBLE).create();

    // Minecraft's config directory
    private static String dir;

    public static synchronized void init(String dir) {
        UtilityCryonicConfig.dir = dir + "/config"; // Ensure configs are stored inside "config/"
        File configDir = new File(UtilityCryonicConfig.dir);

        // Ensure the config directory exists
        if (!configDir.exists()) {
            configDir.mkdirs();
        }

        // Existing mappings of mod IDs to config file names (not full paths!)
        Map<?, ?> configMappings = readJson(new File(configDir, "cryonicconfig.json").toPath());
        if (configMappings != null) {
            configMappings.forEach((modId, fileName) ->
                    LOCAL_CONFIG.put((String) modId, new ConfigStorage((String) modId, UtilityCryonicConfig.dir + "/" + fileName)));
        }
    }

    // Initialises on first use, so configs work no matter how early a mod asks for them.
    private static void ensureInit() {
        if (dir == null) {
            init(System.getProperty("user.dir"));
        }
    }

    static synchronized ConfigStorage local(String modId) {
        ensureInit();
        return LOCAL_CONFIG.computeIfAbsent(modId, id -> new ConfigStorage(id, dir + "/" + id + ".json"));
    }

    // Returns null if the file is missing or unreadable. A file that does not parse is copied aside first,
    // because the next save() would otherwise overwrite the user's edits with defaults.
    static Map<?, ?> readJson(Path path) {
        if (!Files.exists(path)) return null;

        try (Reader reader = Files.newBufferedReader(path)) {
            return GSON.fromJson(reader, HashMap.class);
        } catch (IOException | RuntimeException e) {
            Path backup = path.resolveSibling(path.getFileName() + ".broken");
            System.err.println("[cryonicconfig] Could not read " + path + ", using defaults. Copy kept at " + backup + ": " + e);
            try {
                Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException copyFailure) {
                copyFailure.printStackTrace();
            }
            return null;
        }
    }

    public static synchronized void save() {
        ensureInit();
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        Map<String, String> configMappings = new HashMap<>();

        for (Map.Entry<String, ConfigStorage> entry : LOCAL_CONFIG.entrySet()) {
            String modId = entry.getKey();
            ConfigStorage configStorage = entry.getValue();

            // Ensure we only store the filename, not the full path
            String configFileName = modId + ".json";
            configMappings.put(modId, configFileName);

            // Save individual mod config file in "config/"
            String fullPath = UtilityCryonicConfig.dir + "/" + configFileName;
            configStorage.saveToFile(fullPath);
        }

        // Save the cryonicconfig.json which maps mod IDs to filenames
        try (Writer writer = Files.newBufferedWriter(Paths.get(UtilityCryonicConfig.dir, "cryonicconfig.json"))) {
            gson.toJson(configMappings, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Called when a sync message is received
    public static synchronized void handleSyncMessage(String mod_id, String key, String value) {
        SERVER_CONFIG.computeIfAbsent(mod_id, ConfigStorage::new).configData.put(key, value);
    }
}
