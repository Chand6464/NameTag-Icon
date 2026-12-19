package com.nametagicon.network;

import com.nametagicon.NametagIconMod;
import com.nametagicon.util.PngValidator;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

public record IconSyncS2CPayload(
    UUID playerUuid,
    boolean enabled,
    int positionOrdinal,
    int iconSize,
    int iconGap,
    int verticalOffset,
    boolean renderBackground,
    byte[] pngBytes
) implements CustomPayload {

    public static final Id<IconSyncS2CPayload> ID =
        new Id<>(Identifier.of(NametagIconMod.MOD_ID, "icon_sync_s2c"));

    public static final PacketCodec<RegistryByteBuf, IconSyncS2CPayload> CODEC =
        new PacketCodec<>() {
            @Override
            public IconSyncS2CPayload decode(RegistryByteBuf buf) {
                UUID playerUuid = buf.readUuid();
                boolean enabled = buf.readBoolean();
                int positionOrdinal = buf.readVarInt();
                int iconSize = buf.readVarInt();
                int iconGap = buf.readVarInt();
                int verticalOffset = buf.readVarInt();
                boolean renderBackground = buf.readBoolean();
                byte[] pngBytes = buf.readByteArray(PngValidator.MAX_ICON_BYTES);
                return new IconSyncS2CPayload(
                    playerUuid, enabled, positionOrdinal, iconSize, iconGap, verticalOffset, renderBackground, pngBytes
                );
            }

            @Override
            public void encode(RegistryByteBuf buf, IconSyncS2CPayload payload) {
                buf.writeUuid(payload.playerUuid());
                buf.writeBoolean(payload.enabled());
                buf.writeVarInt(payload.positionOrdinal());
                buf.writeVarInt(payload.iconSize());
                buf.writeVarInt(payload.iconGap());
                buf.writeVarInt(payload.verticalOffset());
                buf.writeBoolean(payload.renderBackground());
                buf.writeByteArray(payload.pngBytes() != null ? payload.pngBytes() : new byte[0]);
            }
        };

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
