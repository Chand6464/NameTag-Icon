package com.nametagicon.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.BadgeMode;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.render.PlayerRenderStateIconAccess;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ResolvedIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

    @Inject(
        method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nametagicon$showOwnNametag(
        Avatar avatar,
        double squaredDistanceToCamera,
        CallbackInfoReturnable<Boolean> cir
    ) {
        Minecraft client = Minecraft.getInstance();
        if (client != null
            && avatar == client.player
            && NametagIconConfig.get().enabled
            && NametagIconConfig.get().showOwnNametag
            && !client.options.getCameraType().isFirstPerson()
            && !avatar.isInvisibleTo(client.player)
            && squaredDistanceToCamera <= 4096.0) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL")
    )
    private void nametagicon$capturePlayerIdentity(
        Avatar avatar,
        AvatarRenderState state,
        float partialTick,
        CallbackInfo ci
    ) {
        if (state instanceof PlayerRenderStateIconAccess access) {
            access.nametagicon$setUuid(avatar.getUUID());
            access.nametagicon$setProfileName(avatar.getName().getString());
        }
    }

    @Inject(
        method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("TAIL")
    )
    private void nametagicon$renderNametagIcon(
        AvatarRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraRenderState,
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
        if (client == null || client.font == null) {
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
        poseStack.mulPose(cameraRenderState.orientation);
        poseStack.scale(0.025F, -0.025F, 0.025F);

        int light = state.lightCoords;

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
                FormattedCharSequence ordered = icon.textComponent().getVisualOrderText();
                if (notDiscrete) {
                    collector.submitText(poseStack, 0.0f, 0.0f, ordered, false, Font.DisplayMode.SEE_THROUGH, light, 0x20FFFFFF, bgColor, 0);
                    collector.submitText(poseStack, 0.0f, 0.0f, ordered, false, Font.DisplayMode.NORMAL, light, -1, 0, 0);
                } else {
                    collector.submitText(poseStack, 0.0f, 0.0f, ordered, false, Font.DisplayMode.NORMAL, light, 0x55FFFFFF, bgColor, 0);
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

        if (icon.renderBackground()) {
            Identifier whiteTex = IconTextureManager.getInstance().getWhitePixelTexture();
            int bgAlpha = Math.max(0, Math.min(255, (int) (client.options.getBackgroundOpacity(0.25F) * 255.0F)));
            if (bgAlpha > 0) {
                RenderType bgLayer = notDiscrete ? RenderTypes.textSeeThrough(whiteTex) : RenderTypes.text(whiteTex);
                nametagicon$submitQuad(collector, poseStack, bgLayer, x - 1.0f, y - 1.0f, size + 2.0f, size + 2.0f, 0.01f, 0, 0, 0, bgAlpha, light);
            }
        }

        if (notDiscrete) {
            nametagicon$submitQuad(
                collector, poseStack, RenderTypes.textSeeThrough(icon.textureId()),
                x, y, size, size, 0.0f, 255, 255, 255, 72, light
            );
            nametagicon$submitQuad(
                collector, poseStack, RenderTypes.text(icon.textureId()),
                x, y, size, size, -0.005f, 255, 255, 255, 255, light
            );
        } else {
            nametagicon$submitQuad(
                collector, poseStack, RenderTypes.text(icon.textureId()),
                x, y, size, size, 0.0f, 255, 255, 255, 85, light
            );
        }

        poseStack.popPose();
    }

    @Unique
    private static void nametagicon$submitQuad(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        RenderType layer,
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
        collector.submitCustomGeometry(poseStack, layer, (pose, consumer) ->
            nametagicon$emitQuad(consumer, pose, x, y, width, height, z, r, g, b, a, light)
        );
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
