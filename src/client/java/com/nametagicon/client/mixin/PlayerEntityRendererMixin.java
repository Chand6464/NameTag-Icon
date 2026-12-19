package com.nametagicon.client.mixin;

import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.config.NametagIconConfig.IconPosition;
import com.nametagicon.client.render.PlayerRenderStateIconAccess;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.client.texture.IconTextureManager.ResolvedIcon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {

    @Inject(
        method = "hasLabel(Lnet/minecraft/entity/PlayerLikeEntity;D)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nametagicon$showOwnNametag(
        PlayerLikeEntity player,
        double squaredDistanceToCamera,
        CallbackInfoReturnable<Boolean> cir
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null
            && player == client.player
            && NametagIconConfig.get().enabled
            && NametagIconConfig.get().showOwnNametag
            && MinecraftClient.isHudEnabled()
            && !client.options.getPerspective().isFirstPerson()
            && !player.isInvisibleTo(client.player)
            && squaredDistanceToCamera <= 4096.0) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
        method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void nametagicon$capturePlayerIdentity(
        PlayerLikeEntity player,
        PlayerEntityRenderState state,
        float tickDelta,
        CallbackInfo ci
    ) {
        if (state instanceof PlayerRenderStateIconAccess access) {
            access.nametagicon$setUuid(player.getUuid());
            access.nametagicon$setProfileName(player.getName().getString());
        }
    }

    @Inject(
        method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At("TAIL")
    )
    private void nametagicon$renderNametagIcon(
        PlayerEntityRenderState state,
        MatrixStack matrices,
        OrderedRenderCommandQueue queue,
        CameraRenderState cameraRenderState,
        CallbackInfo ci
    ) {
        if (state.displayName == null || state.nameLabelPos == null || state.squaredDistanceToCamera > 4096.0) {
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

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.textRenderer == null) {
            return;
        }

        TextRenderer textRenderer = client.textRenderer;
        int textWidth = textRenderer.getWidth(state.displayName);
        boolean notSneaking = !state.sneaking;

        float size = icon.iconSize();
        float gap = icon.iconGap();
        float x = (icon.position() == IconPosition.LEFT)
            ? (-textWidth / 2.0f - gap - size)
            : (textWidth / 2.0f + gap);

        int yBase = "deadmau5".equals(state.displayName.getString()) ? -10 : 0;
        float y = yBase + (8.0f - size) / 2.0f + icon.verticalOffset();

        matrices.push();
        matrices.translate(state.nameLabelPos.x, state.nameLabelPos.y + 0.5, state.nameLabelPos.z);
        if (state.playerName != null) {
            matrices.translate(0.0F, 9.0F * 1.15F * 0.025F, 0.0F);
        }
        matrices.multiply(cameraRenderState.orientation);
        matrices.scale(0.025F, -0.025F, 0.025F);

        int light = state.light;

        if (icon.renderBackground()) {
            Identifier whiteTex = IconTextureManager.getInstance().getWhitePixelTexture();
            int bgAlpha = Math.max(0, Math.min(255, (int) (client.options.getTextBackgroundOpacity(0.25F) * 255.0F)));
            if (bgAlpha > 0) {
                RenderLayer bgLayer = notSneaking ? RenderLayers.textSeeThrough(whiteTex) : RenderLayers.text(whiteTex);
                nametagicon$submitQuad(queue, matrices, bgLayer, x - 1.0f, y - 1.0f, size + 2.0f, size + 2.0f, 0.01f, 0, 0, 0, bgAlpha, light);
            }
        }

        if (notSneaking) {
            nametagicon$submitQuad(
                queue, matrices, RenderLayers.textSeeThrough(icon.textureId()),
                x, y, size, size, 0.0f, 255, 255, 255, 72, light
            );
            nametagicon$submitQuad(
                queue, matrices, RenderLayers.text(icon.textureId()),
                x, y, size, size, -0.005f, 255, 255, 255, 255, light
            );
        } else {
            nametagicon$submitQuad(
                queue, matrices, RenderLayers.text(icon.textureId()),
                x, y, size, size, 0.0f, 255, 255, 255, 85, light
            );
        }

        matrices.pop();
    }

    @Unique
    private static void nametagicon$submitQuad(
        OrderedRenderCommandQueue queue,
        MatrixStack matrices,
        RenderLayer layer,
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
        queue.submitCustom(matrices, layer, (matrixEntry, vertexConsumer) -> {
            Matrix4f pos = matrixEntry.getPositionMatrix();
            nametagicon$emitQuad(vertexConsumer, pos, x, y, width, height, z, r, g, b, a, light);
        });
    }

    @Unique
    private static void nametagicon$emitQuad(
        VertexConsumer consumer,
        Matrix4f matrix,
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
        consumer.vertex(matrix, x, y + height, z).color(r, g, b, a).texture(0.0f, 1.0f).light(light);
        consumer.vertex(matrix, x + width, y + height, z).color(r, g, b, a).texture(1.0f, 1.0f).light(light);
        consumer.vertex(matrix, x + width, y, z).color(r, g, b, a).texture(1.0f, 0.0f).light(light);
        consumer.vertex(matrix, x, y, z).color(r, g, b, a).texture(0.0f, 0.0f).light(light);
    }
}
