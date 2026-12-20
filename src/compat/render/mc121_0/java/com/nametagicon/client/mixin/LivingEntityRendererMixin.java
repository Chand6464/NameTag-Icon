package com.nametagicon.client.mixin;

import com.nametagicon.client.config.NametagIconConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(
        method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nametagicon$showOwnNametagInThirdPerson(
        LivingEntity entity,
        CallbackInfoReturnable<Boolean> cir
    ) {
        Minecraft client = Minecraft.getInstance();
        if (client != null
            && entity == client.player
            && NametagIconConfig.get().enabled
            && NametagIconConfig.get().showOwnNametag
            && !client.options.getCameraType().isFirstPerson()
            && !entity.isInvisibleTo(client.player)
            && entity.distanceToSqr(client.gameRenderer.getMainCamera().getPosition()) <= 4096.0) {
            cir.setReturnValue(true);
        }
    }
}
