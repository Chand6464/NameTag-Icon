package com.nametagicon.network;

import com.nametagicon.NametagIconMod;
import com.nametagicon.util.FormattedTextUtil;
import com.nametagicon.util.PngValidator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record IconSyncC2SPayload(
    boolean enabled,
    int positionOrdinal,
    int iconSize,
    int iconGap,
    int verticalOffset,
    boolean renderBackground,
    int badgeModeOrdinal,
    String customText,
    byte[] pngBytes
) implements CustomPacketPayload {

    public static final Type<IconSyncC2SPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(NametagIconMod.MOD_ID, "icon_sync_c2s"));

    public static final StreamCodec<RegistryFriendlyByteBuf, IconSyncC2SPayload> CODEC =
        new StreamCodec<>() {
            @Override
            public IconSyncC2SPayload decode(RegistryFriendlyByteBuf buf) {
                boolean enabled = buf.readBoolean();
                int positionOrdinal = buf.readVarInt();
                int iconSize = buf.readVarInt();
                int iconGap = buf.readVarInt();
                int verticalOffset = buf.readVarInt();
                boolean renderBackground = buf.readBoolean();
                int badgeModeOrdinal = buf.readVarInt();
                String customText = buf.readUtf(FormattedTextUtil.MAX_TEXT_LENGTH);
                byte[] pngBytes = buf.readByteArray(PngValidator.MAX_ICON_BYTES);
                return new IconSyncC2SPayload(
                    enabled, positionOrdinal, iconSize, iconGap, verticalOffset, renderBackground, badgeModeOrdinal, customText, pngBytes
                );
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, IconSyncC2SPayload payload) {
                buf.writeBoolean(payload.enabled());
                buf.writeVarInt(payload.positionOrdinal());
                buf.writeVarInt(payload.iconSize());
                buf.writeVarInt(payload.iconGap());
                buf.writeVarInt(payload.verticalOffset());
                buf.writeBoolean(payload.renderBackground());
                buf.writeVarInt(payload.badgeModeOrdinal());
                buf.writeUtf(FormattedTextUtil.sanitize(payload.customText()), FormattedTextUtil.MAX_TEXT_LENGTH);
                buf.writeByteArray(payload.pngBytes() != null ? payload.pngBytes() : new byte[0]);
            }
        };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
