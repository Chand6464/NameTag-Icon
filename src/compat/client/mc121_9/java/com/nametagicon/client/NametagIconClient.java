package com.nametagicon.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nametagicon.NametagIconMod;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.gui.NametagIconConfigScreen;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.network.IconSyncS2CPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class NametagIconClient implements ClientModInitializer {
    private static KeyMapping openConfigKey;

    @Override
    public void onInitializeClient() {
        NametagIconConfig.get();

        KeyMapping.Category category = KeyMapping.Category.register(
            ResourceLocation.fromNamespaceAndPath(NametagIconMod.MOD_ID, "main")
        );

        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.nametagicon.open_config",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            category
        ));

        ClientLifecycleEvents.CLIENT_STARTED.register(client ->
            IconTextureManager.getInstance().reloadLocalIcons()
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openConfigKey.consumeClick()) {
                client.setScreen(new NametagIconConfigScreen(client.screen));
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("nametagicon")
                .executes(context -> {
                    context.getSource().getClient().execute(() ->
                        context.getSource().getClient().setScreen(
                            new NametagIconConfigScreen(context.getSource().getClient().screen)
                        )
                    );
                    return 1;
                })
            )
        );

        ClientPlayNetworking.registerGlobalReceiver(IconSyncS2CPayload.TYPE, (payload, context) ->
            context.client().execute(() -> IconTextureManager.getInstance().applyRemoteIcon(payload))
        );

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
            client.execute(() -> IconTextureManager.getInstance().syncOwnIconToServer())
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
            client.execute(() -> IconTextureManager.getInstance().clearRemoteIcons())
        );
    }
}
