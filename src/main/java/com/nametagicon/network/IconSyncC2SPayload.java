package com.nametagicon.network;

import com.nametagicon.NametagIconMod;
import com.nametagicon.util.PngValidator;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record IconSyncC2SPayload(
    boolean enabled,
    int positionOrdinal,
    int iconSize,
    int iconGap,
    int verticalOffset,
    boolean renderBackground,
    byte[] pngBytes
) implements CustomPayload {

    public static final Id<IconSyncC2SPayload> ID =
        new Id<>(Identifier.of(NametagIconMod.MOD_ID, "icon_sync_c2s"));

    public static final PacketCodec<RegistryByteBuf, IconSyncC2SPayload> CODEC =
        new PacketCodec<>() {
            @Override
            public IconSyncC2SPayload decode(RegistryByteBuf buf) {
                boolean enabled = buf.readBoolean();
                int positionOrdinal = buf.readVarInt();
                int iconSize = buf.readVarInt();
                int iconGap = buf.readVarInt();
                int verticalOffset = buf.readVarInt();
                boolean renderBackground = buf.readBoolean();
                byte[] pngBytes = buf.readByteArray(PngValidator.MAX_ICON_BYTES);
                return new IconSyncC2SPayload(
                    enabled, positionOrdinal, iconSize, iconGap, verticalOffset, renderBackground, pngBytes
                );
            }

            @Override
            public void encode(RegistryByteBuf buf, IconSyncC2SPayload payload) {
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
