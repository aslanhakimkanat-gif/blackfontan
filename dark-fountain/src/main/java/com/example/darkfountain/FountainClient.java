package com.example.darkfountain;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

/** Пока действует эффект, экран окрашивается в тёмно-фиолетовый. */
public class FountainClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || !client.player.hasStatusEffect(FountainMod.darkWorld)) {
                return;
            }
            int width = context.getScaledWindowWidth();
            int height = context.getScaledWindowHeight();
            context.fill(0, 0, width, height, 0x2A1C0040);
            // Плавное затемнение сверху и снизу.
            context.fillGradient(0, 0, width, height / 3, 0x90000000, 0x00000000);
            context.fillGradient(0, height * 2 / 3, width, height, 0x00000000, 0x90000000);
        });
    }
}
