package net.conczin.immersive_furniture.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class JsonConfig {
    public static final Logger LOGGER = LogManager.getLogger();

    public int version = 0;
    public final String name;

    int getVersion() {
        return 1;
    }

    public JsonConfig(String name) {
        this.name = name;
    }

    public static File getConfigFile(String id) {
        return new File("./config/" + id + ".json");
    }

    public void save() {
        try (FileWriter writer = new FileWriter(getConfigFile(name))) {
            version = getVersion();
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            gson.toJson(this, writer);
        } catch (IOException e) {
            LOGGER.error(e);
        }
    }

    public static <T extends JsonConfig> T loadOrCreate(T defaultConfig, Class<T> jsonClass) {
        String name = defaultConfig.name;
        if (getConfigFile(name).exists()) {
            try (FileReader reader = new FileReader(getConfigFile(name))) {
                Gson gson = new GsonBuilder().setPrettyPrinting().create();
                // Gson leaves missing fields empty here, so the stored values are laid over the defaults
                JsonObject json = gson.toJsonTree(defaultConfig).getAsJsonObject();
                JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                        .forEach(entry -> json.add(entry.getKey(), entry.getValue()));
                T config = gson.fromJson(json, jsonClass);
                config.save();
                return config;
            } catch (Exception e) {
                LOGGER.error("Failed to load config for '{}'! Default config is used for now. Delete the file to reset.", name);
                LOGGER.error(e);
                return defaultConfig;
            }
        } else {
            defaultConfig.save();
            return defaultConfig;
        }
    }
}
