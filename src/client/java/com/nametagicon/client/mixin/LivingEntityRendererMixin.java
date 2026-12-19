package com.nametagicon.client.mixin;

import com.nametagicon.client.config.NametagIconConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(
        method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nametagicon$showOwnNametagInThirdPerson(
        LivingEntity entity,
        double squaredDistanceToCamera,
        CallbackInfoReturnable<Boolean> cir
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null
            && entity == client.player
            && NametagIconConfig.get().enabled
            && NametagIconConfig.get().showOwnNametag
            && MinecraftClient.isHudEnabled()
            && !client.options.getPerspective().isFirstPerson()
            && !entity.isInvisibleTo(client.player)
            && squaredDistanceToCamera <= 4096.0) {
            cir.setReturnValue(true);
        }
    }
}
