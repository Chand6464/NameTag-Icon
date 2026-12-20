package com.nametagicon.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nametagicon.NametagIconMod;
import com.nametagicon.util.FormattedTextUtil;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class NametagIconConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve(NametagIconMod.MOD_ID);
    private static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.json");
    private static final Path ICONS_DIR = CONFIG_DIR.resolve("icons");

    private static NametagIconConfig instance;

    public enum IconPosition {
        LEFT,
        RIGHT
    }

    public enum BadgeMode {
        IMAGE,
        TEXT
    }

    public boolean enabled = true;
    public BadgeMode badgeMode = BadgeMode.IMAGE;
    public String activeIconFile = "";
    public String customText = "";
    public IconPosition position = IconPosition.LEFT;
    public int iconSize = 10;
    public int iconGap = 3;
    public int verticalOffset = 0;
    public boolean renderBackground = true;
    public boolean showOwnNametag = true;
    public boolean multiplayerSync = true;

    public static NametagIconConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public static Path getConfigDir() {
        return CONFIG_DIR;
    }

    public static Path getIconsDir() {
        return ICONS_DIR;
    }

    public NametagIconConfig copy() {
        NametagIconConfig clone = new NametagIconConfig();
        clone.enabled = this.enabled;
        clone.badgeMode = this.badgeMode;
        clone.activeIconFile = this.activeIconFile;
        clone.customText = this.customText;
        clone.position = this.position;
        clone.iconSize = this.iconSize;
        clone.iconGap = this.iconGap;
        clone.verticalOffset = this.verticalOffset;
        clone.renderBackground = this.renderBackground;
        clone.showOwnNametag = this.showOwnNametag;
        clone.multiplayerSync = this.multiplayerSync;
        return clone;
    }

    public void copyFrom(NametagIconConfig other) {
        this.enabled = other.enabled;
        this.badgeMode = other.badgeMode;
        this.activeIconFile = other.activeIconFile;
        this.customText = other.customText;
        this.position = other.position;
        this.iconSize = other.iconSize;
        this.iconGap = other.iconGap;
        this.verticalOffset = other.verticalOffset;
        this.renderBackground = other.renderBackground;
        this.showOwnNametag = other.showOwnNametag;
        this.multiplayerSync = other.multiplayerSync;
        this.sanitize();
    }

    public void sanitize() {
        if (this.badgeMode == null) {
            this.badgeMode = BadgeMode.IMAGE;
        }
        if (this.activeIconFile == null) {
            this.activeIconFile = "";
        }
        if (this.customText == null) {
            this.customText = "";
        } else {
            this.customText = FormattedTextUtil.sanitize(this.customText);
        }
        if (this.position == null) {
            this.position = IconPosition.LEFT;
        }
        this.iconSize = Math.max(8, Math.min(18, this.iconSize));
        this.iconGap = Math.max(1, Math.min(8, this.iconGap));
        this.verticalOffset = Math.max(-4, Math.min(4, this.verticalOffset));
    }

    public static NametagIconConfig load() {
        ensureDirectories();
        if (Files.exists(CONFIG_FILE)) {
            try {
                String json = Files.readString(CONFIG_FILE, StandardCharsets.UTF_8);
                NametagIconConfig loaded = GSON.fromJson(json, NametagIconConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (Exception e) {
                NametagIconMod.LOGGER.warn("Failed to read config.json, falling back to defaults.", e);
            }
        }
        NametagIconConfig defaults = new NametagIconConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        sanitize();
        ensureDirectories();
        try {
            Files.writeString(CONFIG_FILE, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            NametagIconMod.LOGGER.error("Failed to save nametagicon config.json", e);
        }
    }

    public static void ensureDirectories() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.createDirectories(ICONS_DIR);
        } catch (IOException e) {
            NametagIconMod.LOGGER.error("Failed to create nametagicon config directories", e);
        }
    }
}
