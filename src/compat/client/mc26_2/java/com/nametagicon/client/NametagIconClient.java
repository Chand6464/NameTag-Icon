package com.nametagicon.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nametagicon.NametagIconMod;
import com.nametagicon.client.config.NametagIconConfig;
import com.nametagicon.client.gui.NametagIconConfigScreen;
import com.nametagicon.client.texture.IconTextureManager;
import com.nametagicon.network.IconSyncS2CPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class NametagIconClient implements ClientModInitializer {
    private static KeyMapping openConfigKey;

    @Override
    public void onInitializeClient() {
        NametagIconConfig.get();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(NametagIconMod.MOD_ID, "main")
        );

        openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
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
                client.gui.setScreen(new NametagIconConfigScreen(client.gui.screen()));
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommands.literal("nametagicon")
                .executes(context -> {
                    context.getSource().getClient().execute(() ->
                        context.getSource().getClient().gui.setScreen(
                            new NametagIconConfigScreen(context.getSource().getClient().gui.screen())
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
