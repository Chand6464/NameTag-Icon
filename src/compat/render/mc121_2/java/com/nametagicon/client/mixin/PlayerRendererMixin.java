package com.nametagicon.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nametagicon.client.config.NametagIconConfig.BadgeMode;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.render.PlayerRenderStateIconAccess;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ResolvedIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {

    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V",
        at = @At("TAIL")
    )
    private void nametagicon$capturePlayerIdentity(
        AbstractClientPlayer player,
        PlayerRenderState state,
        float partialTick,
        CallbackInfo ci
    ) {
        if (state instanceof PlayerRenderStateIconAccess access) {
            access.nametagicon$setUuid(player.getUUID());
            access.nametagicon$setProfileName(player.getName().getString());
        }
    }

    @Inject(
        method = "renderNameTag(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At("TAIL")
    )
    private void nametagicon$renderNametagIcon(
        PlayerRenderState state,
        Component displayName,
        PoseStack poseStack,
        MultiBufferSource bufferSource,
        int packedLight,
        CallbackInfo ci
    ) {
        if (state.nameTag == null || state.nameTagAttachment == null || state.distanceToCameraSq > 4096.0) {
            return;
        }
        if (!(state instanceof PlayerRenderStateIconAccess access)) {
            return;
        }

        ResolvedIcon icon = IconTextureManager.getInstance().resolveIcon(
            access.nametagicon$getUuid(),
            access.nametagicon$getProfileName()
        );
        if (icon == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null || client.getEntityRenderDispatcher() == null) {
            return;
        }

        Font font = client.font;
        int textWidth = font.width(state.nameTag);
        boolean notDiscrete = !state.isDiscrete;

        float gap = icon.iconGap();
        int yBase = "deadmau5".equals(state.nameTag.getString()) ? -10 : 0;

        poseStack.pushPose();
        poseStack.translate(state.nameTagAttachment.x, state.nameTagAttachment.y + 0.5, state.nameTagAttachment.z);
        if (state.scoreText != null) {
            poseStack.translate(0.0F, 9.0F * 1.15F * 0.025F, 0.0F);
        }
        poseStack.mulPose(client.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(0.025F, -0.025F, 0.025F);

        if (icon.mode() == BadgeMode.TEXT) {
            if (icon.textComponent() != null && !icon.textComponent().getString().isEmpty()) {
                float scale = icon.iconSize() / 10.0f;
                float badgeWidth = font.width(icon.textComponent()) * scale;
                float badgeHeight = 8.0f * scale;
                float tx = (icon.position() == IconPosition.LEFT)
                    ? (-textWidth / 2.0f - gap - badgeWidth)
                    : (textWidth / 2.0f + gap);
                float ty = yBase + (8.0f - badgeHeight) / 2.0f + icon.verticalOffset();

                int bgColor = 0;
                if (icon.renderBackground()) {
                    int bgAlpha = Math.max(0, Math.min(255, (int) (client.options.getBackgroundOpacity(0.25F) * 255.0F)));
                    bgColor = bgAlpha << 24;
                }

                poseStack.translate(tx, ty, 0.0F);
                poseStack.scale(scale, scale, 1.0F);
                Matrix4f matrix = poseStack.last().pose();
                if (notDiscrete) {
                    font.drawInBatch(icon.textComponent(), 0.0f, 0.0f, 0x20FFFFFF, false, matrix, bufferSource, Font.DisplayMode.SEE_THROUGH, bgColor, packedLight);
                    font.drawInBatch(icon.textComponent(), 0.0f, 0.0f, -1, false, matrix, bufferSource, Font.DisplayMode.NORMAL, 0, packedLight);
                } else {
                    font.drawInBatch(icon.textComponent(), 0.0f, 0.0f, 0x55FFFFFF, false, matrix, bufferSource, Font.DisplayMode.NORMAL, bgColor, packedLight);
                }
            }
            poseStack.popPose();
            return;
        }

        if (icon.textureId() == null) {
            poseStack.popPose();
            return;
        }

        float size = icon.iconSize();
        float x = (icon.position() == IconPosition.LEFT)
            ? (-textWidth / 2.0f - gap - size)
            : (textWidth / 2.0f + gap);
        float y = yBase + (8.0f - size) / 2.0f + icon.verticalOffset();

        PoseStack.Pose pose = poseStack.last();

        if (icon.renderBackground()) {
            ResourceLocation whiteTex = IconTextureManager.getInstance().getWhitePixelTexture();
            int bgAlpha = Math.max(0, Math.min(255, (int) (client.options.getBackgroundOpacity(0.25F) * 255.0F)));
            if (bgAlpha > 0) {
                RenderType bgLayer = notDiscrete ? RenderType.textSeeThrough(whiteTex) : RenderType.text(whiteTex);
                nametagicon$emitQuad(bufferSource.getBuffer(bgLayer), pose, x - 1.0f, y - 1.0f, size + 2.0f, size + 2.0f, 0.01f, 0, 0, 0, bgAlpha, packedLight);
            }
        }

        if (notDiscrete) {
            nametagicon$emitQuad(
                bufferSource.getBuffer(RenderType.textSeeThrough(icon.textureId())),
                pose, x, y, size, size, 0.0f, 255, 255, 255, 72, packedLight
            );
            nametagicon$emitQuad(
                bufferSource.getBuffer(RenderType.text(icon.textureId())),
                pose, x, y, size, size, -0.005f, 255, 255, 255, 255, packedLight
            );
        } else {
            nametagicon$emitQuad(
                bufferSource.getBuffer(RenderType.text(icon.textureId())),
                pose, x, y, size, size, 0.0f, 255, 255, 255, 85, packedLight
            );
        }

        poseStack.popPose();
    }

    @Unique
    private static void nametagicon$emitQuad(
        VertexConsumer consumer,
        PoseStack.Pose pose,
        float x,
        float y,
        float width,
        float height,
        float z,
        int r,
        int g,
        int b,
        int a,
        int light
    ) {
        consumer.addVertex(pose, x, y + height, z).setColor(r, g, b, a).setUv(0.0f, 1.0f).setLight(light);
        consumer.addVertex(pose, x + width, y + height, z).setColor(r, g, b, a).setUv(1.0f, 1.0f).setLight(light);
        consumer.addVertex(pose, x + width, y, z).setColor(r, g, b, a).setUv(1.0f, 0.0f).setLight(light);
        consumer.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(0.0f, 0.0f).setLight(light);
    }
}
