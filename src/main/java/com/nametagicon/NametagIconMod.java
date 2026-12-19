package com.nametagicon;

import com.nametagicon.network.IconSyncC2SPayload;
import com.nametagicon.network.IconSyncS2CPayload;
import com.nametagicon.util.PngValidator;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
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
        PayloadTypeRegistry.playC2S().register(IconSyncC2SPayload.ID, IconSyncC2SPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(IconSyncS2CPayload.ID, IconSyncS2CPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(IconSyncC2SPayload.ID, (payload, context) -> {
            ServerPlayerEntity sender = context.player();
            UUID uuid = sender.getUuid();

            boolean enabled = payload.enabled();
            byte[] pngBytes = payload.pngBytes();

            if (enabled) {
                PngValidator.ValidationResult validation = PngValidator.validate(pngBytes);
                if (!validation.valid()) {
                    LOGGER.warn("Rejected invalid nametag icon from {}: {}", sender.getName().getString(), validation.errorMessage());
                    return;
                }
            } else {
                pngBytes = new byte[0];
            }

            int posOrdinal = Math.max(0, Math.min(1, payload.positionOrdinal()));
            int size = Math.max(8, Math.min(18, payload.iconSize()));
            int gap = Math.max(1, Math.min(8, payload.iconGap()));
            int verticalOffset = Math.max(-4, Math.min(4, payload.verticalOffset()));
            boolean renderBackground = payload.renderBackground();

            IconSyncS2CPayload broadcast = new IconSyncS2CPayload(
                uuid, enabled, posOrdinal, size, gap, verticalOffset, renderBackground, pngBytes
            );

            context.server().execute(() -> {
                if (enabled) {
                    PLAYER_ICONS.put(uuid, broadcast);
                } else {
                    PLAYER_ICONS.remove(uuid);
                }

                for (ServerPlayerEntity onlinePlayer : context.server().getPlayerManager().getPlayerList()) {
                    if (ServerPlayNetworking.canSend(onlinePlayer, IconSyncS2CPayload.ID)) {
                        ServerPlayNetworking.send(onlinePlayer, broadcast);
                    }
                }
            });
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity joining = handler.getPlayer();
            if (!ServerPlayNetworking.canSend(joining, IconSyncS2CPayload.ID)) {
                return;
            }
            for (IconSyncS2CPayload existing : PLAYER_ICONS.values()) {
                ServerPlayNetworking.send(joining, existing);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID leavingUuid = handler.getPlayer().getUuid();
            PLAYER_ICONS.remove(leavingUuid);
            IconSyncS2CPayload clearPayload = new IconSyncS2CPayload(
                leavingUuid, false, 0, 10, 3, 0, true, new byte[0]
            );
            for (ServerPlayerEntity onlinePlayer : server.getPlayerManager().getPlayerList()) {
                if (!onlinePlayer.getUuid().equals(leavingUuid) && ServerPlayNetworking.canSend(onlinePlayer, IconSyncS2CPayload.ID)) {
                    ServerPlayNetworking.send(onlinePlayer, clearPayload);
                }
            }
        });
    }
}
