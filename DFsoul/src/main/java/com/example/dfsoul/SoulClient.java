package com.example.dfsoul;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Клавиша H: зажать 3 секунды, чтобы вытащить душу. */
public class SoulClient implements ClientModInitializer {
    private static KeyBinding soulKey;
    private static boolean wasHeld;

    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(SoulMod.SOUL_CAGE, RenderLayer.getCutout());
        soulKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.dfsoul.soul",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.dfsoul"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean held = client.player != null && client.currentScreen == null && soulKey.isPressed();
            if (held != wasHeld) {
                wasHeld = held;
                ClientPlayNetworking.send(new SoulHoldPayload(held));
            }
        });
    }
}
