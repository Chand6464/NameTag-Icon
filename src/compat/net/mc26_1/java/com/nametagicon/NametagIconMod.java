package com.nametagicon;

import com.nametagicon.network.IconSyncC2SPayload;
import com.nametagicon.network.IconSyncS2CPayload;
import com.nametagicon.util.FormattedTextUtil;
import com.nametagicon.util.PngValidator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class NametagIconMod implements ModInitializer {
    public static final String MOD_ID = "nametagicon";
    public static final Logger LOGGER = LoggerFactory.getLogger("NametagIcon");

    private static final Map<UUID, IconSyncS2CPayload> PLAYER_ICONS = new ConcurrentHashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(IconSyncC2SPayload.TYPE, IconSyncC2SPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(IconSyncS2CPayload.TYPE, IconSyncS2CPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(IconSyncC2SPayload.TYPE, (payload, context) -> {
            ServerPlayer sender = context.player();
            UUID uuid = sender.getUUID();

            boolean enabled = payload.enabled();
            int modeOrdinal = payload.badgeModeOrdinal() == 1 ? 1 : 0;
            String customText = "";
            byte[] pngBytes = payload.pngBytes();

            if (enabled) {
                if (modeOrdinal == 1) {
                    customText = FormattedTextUtil.sanitize(payload.customText());
                    pngBytes = new byte[0];
                    if (customText.isEmpty()) {
                        enabled = false;
                    }
                } else {
                    PngValidator.ValidationResult validation = PngValidator.validate(pngBytes);
                    if (!validation.valid()) {
                        LOGGER.warn("Rejected invalid nametag icon from {}: {}", sender.getName().getString(), validation.errorMessage());
                        return;
                    }
                }
            } else {
                pngBytes = new byte[0];
            }

            final boolean finalEnabled = enabled;
            int posOrdinal = Math.max(0, Math.min(1, payload.positionOrdinal()));
            int size = Math.max(8, Math.min(18, payload.iconSize()));
            int gap = Math.max(1, Math.min(8, payload.iconGap()));
            int verticalOffset = Math.max(-4, Math.min(4, payload.verticalOffset()));
            boolean renderBackground = payload.renderBackground();

            IconSyncS2CPayload broadcast = new IconSyncS2CPayload(
                uuid, finalEnabled, posOrdinal, size, gap, verticalOffset, renderBackground, modeOrdinal, customText, pngBytes
            );

            context.server().execute(() -> {
                if (finalEnabled) {
                    PLAYER_ICONS.put(uuid, broadcast);
                } else {
                    PLAYER_ICONS.remove(uuid);
                }

                for (ServerPlayer onlinePlayer : context.server().getPlayerList().getPlayers()) {
                    if (ServerPlayNetworking.canSend(onlinePlayer, IconSyncS2CPayload.TYPE)) {
                        ServerPlayNetworking.send(onlinePlayer, broadcast);
                    }
                }
            });
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer joining = handler.getPlayer();
            if (!ServerPlayNetworking.canSend(joining, IconSyncS2CPayload.TYPE)) {
                return;
            }
            for (IconSyncS2CPayload existing : PLAYER_ICONS.values()) {
                ServerPlayNetworking.send(joining, existing);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID leavingUuid = handler.getPlayer().getUUID();
            PLAYER_ICONS.remove(leavingUuid);
            IconSyncS2CPayload clearPayload = new IconSyncS2CPayload(
                leavingUuid, false, 0, 10, 3, 0, true, 0, "", new byte[0]
            );
            for (ServerPlayer onlinePlayer : server.getPlayerList().getPlayers()) {
                if (!onlinePlayer.getUUID().equals(leavingUuid) && ServerPlayNetworking.canSend(onlinePlayer, IconSyncS2CPayload.TYPE)) {
                    ServerPlayNetworking.send(onlinePlayer, clearPayload);
                }
            }
        });
    }
}
