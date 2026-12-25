package com.periut.cryonicconfig;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public class ConfigStorage {
    final Map<String, Object> configData = new HashMap<>();
    private final String modId; // Store the mod_id

    // Constructor that requires mod_id
    public ConfigStorage(String modId) {
        this.modId = modId;
    }

    // Constructor that loads from a file
    public ConfigStorage(String modId, String filePath) {
        this.modId = modId;
        loadFromFile(filePath);
    }

    // Setters
    public void setInt(String key, int value) {
        set(key, value);
    }

    public void setDouble(String key, double value) {
        set(key, value);
    }

    public void setString(String key, String value) {
        set(key, value);
    }

    public void setBoolean(String key, boolean value) {
        set(key, value);
    }

    // Locked because mod loaders initialise mods in parallel and save() walks every config.
    private void set(String key, Object value) {
        synchronized (UtilityCryonicConfig.class) {
            configData.put(key, value);
            UtilityCryonicConfig.save();
        }
    }

    // Getters with default values, using SERVER_CONFIG if available.
    // Values synced from a server arrive as text, so they are parsed as whatever type is asked for.
    public int getInt(String key, int defaultValue) {
        Object value = get(key, defaultValue);
        if (value instanceof Number n) return n.intValue();
        if (value instanceof String s) {
            try {
                return (int) Double.parseDouble(s);
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    public double getDouble(String key, double defaultValue) {
        Object value = get(key, defaultValue);
        if (value instanceof Number n) return n.doubleValue();
        if (value instanceof String s) {
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException ignored) {
            }
        }
        return defaultValue;
    }

    public String getString(String key, String defaultValue) {
        return get(key, defaultValue) instanceof String s ? s : defaultValue;
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        Object value = get(key, defaultValue);
        if (value instanceof Boolean b) return b;
        if (value instanceof String s && (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false"))) {
            return Boolean.parseBoolean(s);
        }
        return defaultValue;
    }

    private Object get(String key, Object defaultValue) {
        ConfigStorage server = UtilityCryonicConfig.SERVER_CONFIG.get(modId);
        if (server != null && server.configData.containsKey(key)) {
            return server.configData.get(key);
        }
        if (!configData.containsKey(key)) {
            set(key, defaultValue);
        }
        return configData.get(key);
    }

    // Save data to a given JSON file
    public void saveToFile(String filePath) {
        try (Writer writer = Files.newBufferedWriter(Paths.get(filePath))) {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(configData, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Load data from a given JSON file
    public void loadFromFile(String filePath) {
        Map<?, ?> loadedData = UtilityCryonicConfig.readJson(Paths.get(filePath));
        if (loadedData != null) {
            loadedData.forEach((key, value) -> configData.put((String) key, value));
        }
    }

    // Sync method now includes mod_id in messages
    public void sync(String key, Player player) {
        if (!configData.containsKey(key))
            return;

        if (!player.isLocalPlayer()) {
            Object o = configData.get(key);
            if (o instanceof Number n) {
                player.sendSystemMessage(Component.nullToEmpty("ccsync:" + modId + ":" + key + ":" + n));
            } else if (o instanceof Boolean b) {
                player.sendSystemMessage(Component.nullToEmpty("ccsync:" + modId + ":" + key + ":" + b));
            } else if (o instanceof String s) {
                player.sendSystemMessage(Component.nullToEmpty("ccsync:" + modId + ":" + key + ":" + s));
            }
        }
    }
}
