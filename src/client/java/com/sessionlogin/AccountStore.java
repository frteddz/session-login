package com.sessionlogin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class AccountStore {
    private static final Logger LOGGER = LoggerFactory.getLogger("sessionlogin");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("sessionlogin").resolve("accounts.json");
    }

    public static List<SavedAccount> load() {
        Path path = file();
        try {
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "[]", StandardCharsets.UTF_8);
                return new ArrayList<>();
            }
            String text = Files.readString(path, StandardCharsets.UTF_8);
            SavedAccount[] parsed = GSON.fromJson(text, SavedAccount[].class);
            if (parsed == null) {
                return new ArrayList<>();
            }
            return new ArrayList<>(Arrays.asList(parsed));
        } catch (IOException | JsonParseException | IllegalStateException e) {
            LOGGER.warn("Could not read the saved accounts, starting with an empty list");
            return new ArrayList<>();
        }
    }

    public static void save(List<SavedAccount> accounts) {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(accounts), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Could not write the saved accounts to disk");
        }
    }
}
