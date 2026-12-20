package com.nametagicon.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.nametagicon.NametagIconMod;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.BadgeMode;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.network.IconSyncC2SPayload;
import com.nametagicon.network.IconSyncS2CPayload;
import com.nametagicon.util.FormattedTextUtil;
import com.nametagicon.util.PngValidator;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public final class IconTextureManager {
    private static final IconTextureManager INSTANCE = new IconTextureManager();
    private static final Identifier WHITE_PIXEL_ID = Identifier.fromNamespaceAndPath(NametagIconMod.MOD_ID, "misc/white_pixel");

    private final Map<String, LocalIconEntry> localIcons = new LinkedHashMap<>();
    private final Map<UUID, RemoteIconEntry> remoteIcons = new ConcurrentHashMap<>();
    private boolean whitePixelRegistered = false;
    private int textureSerial = 0;

    public record LocalIconEntry(
        String fileName,
        int width,
        int height,
        Identifier textureId,
        byte[] pngBytes
    ) {
        public String resolutionLabel() {
            return width + "x" + height;
        }
    }

    public record RemoteIconEntry(
        UUID playerUuid,
        boolean enabled,
        IconPosition position,
        int iconSize,
        int iconGap,
        int verticalOffset,
        boolean renderBackground,
        Identifier textureId,
        BadgeMode mode,
        Component textComponent
    ) {
    }

    public record ResolvedIcon(
        Identifier textureId,
        IconPosition position,
        int iconSize,
        int iconGap,
        int verticalOffset,
        boolean renderBackground,
        BadgeMode mode,
        Component textComponent
    ) {
    }

    public record ImportResult(boolean success, LocalIconEntry entry, String message) {
        public static ImportResult ok(LocalIconEntry entry, String message) {
            return new ImportResult(true, entry, message);
        }

        public static ImportResult fail(String message) {
            return new ImportResult(false, null, message);
        }
    }

    private IconTextureManager() {
    }

    public static IconTextureManager getInstance() {
        return INSTANCE;
    }

    public Identifier getWhitePixelTexture() {
        ensureWhitePixelRegistered();
        return WHITE_PIXEL_ID;
    }

    private void ensureWhitePixelRegistered() {
        if (whitePixelRegistered) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getTextureManager() == null) {
            return;
        }
        TextureProvider2d whiteProvider = new TextureProvider2d() {
            @Override
            public TextureContents prepareState(ResourceManager resourceManager, Identifier id) {
                NativeImage image = new NativeImage(1, 1, false);
                image.setPixel(0, 0, 0xFFFFFFFF);
                return new TextureContents(image, null);
            }
        };
        client.getTextureManager().registerProvider(WHITE_PIXEL_ID, whiteProvider);
        whitePixelRegistered = true;
    }

    public synchronized void reloadLocalIcons() {
        NametagIconConfig.ensureDirectories();
        Minecraft client = Minecraft.getInstance();
        TextureManager textureManager = client != null ? client.getTextureManager() : null;

        for (LocalIconEntry oldEntry : localIcons.values()) {
            if (textureManager != null && oldEntry.textureId() != null) {
                textureManager.release(oldEntry.textureId());
            }
        }
        localIcons.clear();

        Path iconsDir = NametagIconConfig.getIconsDir();
        List<Path> pngPaths = new ArrayList<>();
        try (Stream<Path> stream = Files.list(iconsDir)) {
            stream.filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                .forEach(pngPaths::add);
        } catch (IOException e) {
            NametagIconMod.LOGGER.error("Failed to list local nametag icons", e);
            return;
        }

        for (Path path : pngPaths) {
            String fileName = path.getFileName().toString();
            try {
                byte[] bytes = Files.readAllBytes(path);
                PngValidator.ValidationResult validation = PngValidator.validate(bytes);
                if (!validation.valid()) {
                    NametagIconMod.LOGGER.warn("Skipping invalid icon '{}': {}", fileName, validation.errorMessage());
                    continue;
                }
                if (!verifyImageDimensions(bytes, validation.width(), validation.height())) {
                    continue;
                }
                Identifier id = registerDynamicIconTexture(textureManager, "local", fileName, bytes, validation.width(), validation.height());
                localIcons.put(fileName, new LocalIconEntry(fileName, validation.width(), validation.height(), id, bytes));
            } catch (Exception e) {
                NametagIconMod.LOGGER.warn("Failed to load icon '{}'", fileName, e);
            }
        }

        NametagIconConfig config = NametagIconConfig.get();
        if (!config.activeIconFile.isEmpty() && !localIcons.containsKey(config.activeIconFile)) {
            config.activeIconFile = "";
            config.save();
        }
    }

    public synchronized ImportResult importIconFile(Path sourcePath) {
        if (sourcePath == null || !Files.isRegularFile(sourcePath)) {
            return ImportResult.fail("Selected file does not exist.");
        }

        String rawName = sourcePath.getFileName().toString();
        if (!rawName.toLowerCase(Locale.ROOT).endsWith(".png")) {
            return ImportResult.fail("Only .png image files are supported.");
        }

        byte[] bytes;
        try {
            long size = Files.size(sourcePath);
            if (size > PngValidator.MAX_ICON_BYTES) {
                return ImportResult.fail("PNG file is too large (max 256 KiB).");
            }
            bytes = Files.readAllBytes(sourcePath);
        } catch (IOException e) {
            return ImportResult.fail("Could not read file: " + e.getMessage());
        }

        PngValidator.ValidationResult validation = PngValidator.validate(bytes);
        if (!validation.valid()) {
            return ImportResult.fail(validation.errorMessage());
        }

        try (NativeImage checkImage = NativeImage.read(new ByteArrayInputStream(bytes))) {
            if (checkImage.getWidth() != validation.width() || checkImage.getHeight() != validation.height()) {
                return ImportResult.fail("PNG dimensions could not be verified.");
            }
        } catch (Exception e) {
            return ImportResult.fail("Corrupted or unreadable PNG image.");
        }

        NametagIconConfig.ensureDirectories();
        Path iconsDir = NametagIconConfig.getIconsDir();

        for (LocalIconEntry existing : localIcons.values()) {
            if (Arrays.equals(existing.pngBytes(), bytes)) {
                return ImportResult.ok(
                    existing,
                    "Equipped " + existing.fileName() + " (" + existing.resolutionLabel() + ")"
                );
            }
        }

        String safeBase = sanitizeFileName(rawName);
        String targetName = safeBase;
        Path targetPath = iconsDir.resolve(targetName);
        int suffix = 2;
        String stem = safeBase.substring(0, safeBase.length() - 4);
        while (Files.exists(targetPath)) {
            targetName = stem + "_" + suffix + ".png";
            targetPath = iconsDir.resolve(targetName);
            suffix++;
        }

        try {
            Files.write(targetPath, bytes);
        } catch (IOException e) {
            return ImportResult.fail("Failed to save icon into config folder: " + e.getMessage());
        }

        reloadLocalIcons();
        LocalIconEntry imported = localIcons.get(targetName);
        if (imported == null) {
            return ImportResult.fail("Failed to register imported PNG texture.");
        }
        return ImportResult.ok(
            imported,
            "Uploaded " + imported.fileName() + " (" + imported.resolutionLabel() + ")"
        );
    }

    public synchronized boolean deleteLocalIcon(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return false;
        }
        LocalIconEntry removed = localIcons.remove(fileName);
        Minecraft client = Minecraft.getInstance();
        if (removed != null && client != null && client.getTextureManager() != null && removed.textureId() != null) {
            client.getTextureManager().release(removed.textureId());
        }

        Path path = NametagIconConfig.getIconsDir().resolve(fileName);
        boolean deleted = false;
        try {
            deleted = Files.deleteIfExists(path);
        } catch (IOException e) {
            NametagIconMod.LOGGER.warn("Failed to delete icon '{}'", fileName, e);
        }

        NametagIconConfig config = NametagIconConfig.get();
        if (fileName.equals(config.activeIconFile)) {
            config.activeIconFile = "";
            config.save();
        }
        return deleted;
    }

    public synchronized List<LocalIconEntry> getLocalIcons() {
        return new ArrayList<>(localIcons.values());
    }

    public synchronized LocalIconEntry getLocalIcon(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return null;
        }
        return localIcons.get(fileName);
    }

    public void applyRemoteIcon(IconSyncS2CPayload payload) {
        UUID uuid = payload.playerUuid();
        if (uuid == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getTextureManager() == null) {
            return;
        }

        RemoteIconEntry previous = remoteIcons.remove(uuid);
        if (previous != null && previous.textureId() != null) {
            client.getTextureManager().release(previous.textureId());
        }

        if (!payload.enabled()) {
            return;
        }

        IconPosition position = payload.positionOrdinal() == 1 ? IconPosition.RIGHT : IconPosition.LEFT;
        int clampedSize = Math.max(8, Math.min(18, payload.iconSize()));
        int clampedGap = Math.max(1, Math.min(8, payload.iconGap()));
        int clampedOffset = Math.max(-4, Math.min(4, payload.verticalOffset()));

        if (payload.badgeModeOrdinal() == 1) {
            String sanitized = FormattedTextUtil.sanitize(payload.customText());
            Component parsed = FormattedTextUtil.parse(sanitized);
            if (sanitized.isEmpty() || parsed.getString().isEmpty()) {
                return;
            }
            RemoteIconEntry entry = new RemoteIconEntry(
                uuid,
                true,
                position,
                clampedSize,
                clampedGap,
                clampedOffset,
                payload.renderBackground(),
                null,
                BadgeMode.TEXT,
                parsed
            );
            remoteIcons.put(uuid, entry);
            return;
        }

        if (payload.pngBytes() == null || payload.pngBytes().length == 0) {
            return;
        }

        PngValidator.ValidationResult validation = PngValidator.validate(payload.pngBytes());
        if (!validation.valid()) {
            return;
        }

        if (!verifyImageDimensions(payload.pngBytes(), validation.width(), validation.height())) {
            return;
        }

        Identifier textureId = registerDynamicIconTexture(
            client.getTextureManager(),
            "remote",
            uuid.toString().replace("-", ""),
            payload.pngBytes(),
            validation.width(),
            validation.height()
        );
        RemoteIconEntry entry = new RemoteIconEntry(
            uuid,
            true,
            position,
            clampedSize,
            clampedGap,
            clampedOffset,
            payload.renderBackground(),
            textureId,
            BadgeMode.IMAGE,
            Component.empty()
        );
        remoteIcons.put(uuid, entry);
    }

    public void clearRemoteIcons() {
        Minecraft client = Minecraft.getInstance();
        TextureManager textureManager = client != null ? client.getTextureManager() : null;
        for (RemoteIconEntry entry : remoteIcons.values()) {
            if (textureManager != null && entry.textureId() != null) {
                textureManager.release(entry.textureId());
            }
        }
        remoteIcons.clear();
    }

    public void syncOwnIconToServer() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getConnection() == null) {
            return;
        }
        if (!ClientPlayNetworking.canSend(IconSyncC2SPayload.TYPE)) {
            return;
        }

        NametagIconConfig config = NametagIconConfig.get();
        if (!config.enabled || !config.multiplayerSync) {
            ClientPlayNetworking.send(new IconSyncC2SPayload(
                false, config.position.ordinal(), config.iconSize, config.iconGap, config.verticalOffset, config.renderBackground, config.badgeMode.ordinal(), "", new byte[0]
            ));
            return;
        }

        if (config.badgeMode == BadgeMode.TEXT) {
            String sanitized = FormattedTextUtil.sanitize(config.customText);
            if (sanitized.isEmpty() || FormattedTextUtil.parse(sanitized).getString().isEmpty()) {
                ClientPlayNetworking.send(new IconSyncC2SPayload(
                    false, config.position.ordinal(), config.iconSize, config.iconGap, config.verticalOffset, config.renderBackground, BadgeMode.TEXT.ordinal(), "", new byte[0]
                ));
                return;
            }
            ClientPlayNetworking.send(new IconSyncC2SPayload(
                true,
                config.position.ordinal(),
                config.iconSize,
                config.iconGap,
                config.verticalOffset,
                config.renderBackground,
                BadgeMode.TEXT.ordinal(),
                sanitized,
                new byte[0]
            ));
            return;
        }

        if (config.activeIconFile.isEmpty()) {
            ClientPlayNetworking.send(new IconSyncC2SPayload(
                false, config.position.ordinal(), config.iconSize, config.iconGap, config.verticalOffset, config.renderBackground, BadgeMode.IMAGE.ordinal(), "", new byte[0]
            ));
            return;
        }

        LocalIconEntry entry = getLocalIcon(config.activeIconFile);
        if (entry == null) {
            return;
        }

        ClientPlayNetworking.send(new IconSyncC2SPayload(
            true,
            config.position.ordinal(),
            config.iconSize,
            config.iconGap,
            config.verticalOffset,
            config.renderBackground,
            BadgeMode.IMAGE.ordinal(),
            "",
            entry.pngBytes()
        ));
    }

    public ResolvedIcon resolveIcon(UUID playerUuid, String profileName) {
        if (playerUuid == null) {
            return null;
        }
        Minecraft client = Minecraft.getInstance();
        NametagIconConfig config = NametagIconConfig.get();

        if (client != null && client.player != null && playerUuid.equals(client.player.getUUID())) {
            if (!config.enabled) {
                return null;
            }
            if (config.badgeMode == BadgeMode.TEXT) {
                String sanitized = FormattedTextUtil.sanitize(config.customText);
                if (sanitized.isEmpty()) {
                    return null;
                }
                Component parsed = FormattedTextUtil.parse(sanitized);
                if (parsed.getString().isEmpty()) {
                    return null;
                }
                return new ResolvedIcon(
                    null,
                    config.position,
                    config.iconSize,
                    config.iconGap,
                    config.verticalOffset,
                    config.renderBackground,
                    BadgeMode.TEXT,
                    parsed
                );
            }
            LocalIconEntry active = getLocalIcon(config.activeIconFile);
            if (active == null || active.textureId() == null) {
                return null;
            }
            ensureWhitePixelRegistered();
            return new ResolvedIcon(
                active.textureId(),
                config.position,
                config.iconSize,
                config.iconGap,
                config.verticalOffset,
                config.renderBackground,
                BadgeMode.IMAGE,
                Component.empty()
            );
        }

        if (!config.multiplayerSync) {
            return null;
        }

        RemoteIconEntry remote = remoteIcons.get(playerUuid);
        if (remote == null || !remote.enabled()) {
            return null;
        }
        if (remote.mode() == BadgeMode.TEXT) {
            if (remote.textComponent() == null || remote.textComponent().getString().isEmpty()) {
                return null;
            }
            return new ResolvedIcon(
                null,
                remote.position(),
                remote.iconSize(),
                remote.iconGap(),
                remote.verticalOffset(),
                remote.renderBackground(),
                BadgeMode.TEXT,
                remote.textComponent()
            );
        }
        if (remote.textureId() == null) {
            return null;
        }
        ensureWhitePixelRegistered();
        return new ResolvedIcon(
            remote.textureId(),
            remote.position(),
            remote.iconSize(),
            remote.iconGap(),
            remote.verticalOffset(),
            remote.renderBackground(),
            BadgeMode.IMAGE,
            Component.empty()
        );
    }

    private boolean verifyImageDimensions(byte[] bytes, int expectedWidth, int expectedHeight) {
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes))) {
            return image.getWidth() == expectedWidth && image.getHeight() == expectedHeight;
        } catch (IOException e) {
            NametagIconMod.LOGGER.warn("Failed to decode PNG into NativeImage", e);
            return false;
        }
    }

    private Identifier registerDynamicIconTexture(
        TextureManager textureManager,
        String scope,
        String label,
        byte[] bytes,
        int expectedWidth,
        int expectedHeight
    ) {
        int serial = ++textureSerial;
        String slug = label.toLowerCase(Locale.ROOT)
            .replaceAll("\\.png$", "")
            .replaceAll("[^a-z0-9._-]", "_");
        if (slug.isEmpty()) {
            slug = "icon";
        }
        Identifier id = Identifier.fromNamespaceAndPath(NametagIconMod.MOD_ID, scope + "/icon_" + serial + "_" + slug);
        if (textureManager != null) {
            byte[] copy = Arrays.copyOf(bytes, bytes.length);
            TextureProvider2d provider = new TextureProvider2d() {
                @Override
                public TextureContents prepareState(ResourceManager resourceManager, Identifier textureId) {
                    try {
                        NativeImage image = NativeImage.read(new ByteArrayInputStream(copy));
                        if (image.getWidth() != expectedWidth || image.getHeight() != expectedHeight) {
                            image.close();
                            return this.missingState();
                        }
                        return new TextureContents(image, null);
                    } catch (IOException e) {
                        NametagIconMod.LOGGER.warn("Failed to prepare texture '{}'", textureId, e);
                        return this.missingState();
                    }
                }
            };
            textureManager.registerProvider(id, provider);
        }
        return id;
    }

    private static String sanitizeFileName(String rawName) {
        String base = rawName.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!base.toLowerCase(Locale.ROOT).endsWith(".png")) {
            base = base + ".png";
        }
        if (base.equals(".png") || base.startsWith(".")) {
            base = "icon_" + System.currentTimeMillis() + ".png";
        }
        return base;
    }
}
