package com.nametagicon.client.mixin;

import com.nametagicon.client.render.PlayerRenderStateIconAccess;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(PlayerEntityRenderState.class)
public class PlayerEntityRenderStateMixin implements PlayerRenderStateIconAccess {
    @Unique
    private UUID nametagicon$uuid;

    @Unique
    private String nametagicon$profileName;

    @Override
    public UUID nametagicon$getUuid() {
        return this.nametagicon$uuid;
    }

    @Override
    public void nametagicon$setUuid(UUID uuid) {
        this.nametagicon$uuid = uuid;
    }

    @Override
    public String nametagicon$getProfileName() {
        return this.nametagicon$profileName;
    }

    @Override
    public void nametagicon$setProfileName(String name) {
        this.nametagicon$profileName = name;
    }
}
