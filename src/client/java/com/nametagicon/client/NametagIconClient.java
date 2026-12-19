package com.nametagicon.client;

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
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class NametagIconClient implements ClientModInitializer {
    private static KeyBinding openConfigKey;

    @Override
    public void onInitializeClient() {
        NametagIconConfig.get();

        KeyBinding.Category category = KeyBinding.Category.create(
            Identifier.of(NametagIconMod.MOD_ID, "main")
        );

        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.nametagicon.open_config",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            category
        ));

        ClientLifecycleEvents.CLIENT_STARTED.register(client ->
            IconTextureManager.getInstance().reloadLocalIcons()
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openConfigKey.wasPressed()) {
                client.setScreen(new NametagIconConfigScreen(client.currentScreen));
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("nametagicon")
                .executes(context -> {
                    context.getSource().getClient().execute(() ->
                        context.getSource().getClient().setScreen(
                            new NametagIconConfigScreen(context.getSource().getClient().currentScreen)
                        )
                    );
                    return 1;
                })
            )
        );

        ClientPlayNetworking.registerGlobalReceiver(IconSyncS2CPayload.ID, (payload, context) ->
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
