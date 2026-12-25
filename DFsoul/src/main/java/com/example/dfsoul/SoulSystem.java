package com.example.dfsoul;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.registry.Registries;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Душа: зажмите H на 3 секунды, и душа выйдет из груди сердцем.
 * Пока душа вытащена (метка на игроке), открыть фонтан ножом нельзя.
 */
public final class SoulSystem {
    public static final String TAG = "dfsoul_soul_out";
    private static final Identifier KNIFE = Identifier.of("darkfountain", "dark_knife");
    private static final Identifier FOUNTAIN = Identifier.of("darkfountain", "dark_fountain");
    private static final Identifier SEALED = Identifier.of("darkfountain", "sealed_fountain");
    private static final int HOLD_TICKS = 60;   // 3 секунды
    private static final int RISE_TICKS = 24;   // сердце поднимается над головой

    private static final DustParticleEffect RED = new DustParticleEffect(new Vector3f(1f, 0.05f, 0.1f), 1.0f);
    private static final DustParticleEffect PINK = new DustParticleEffect(new Vector3f(1f, 0.6f, 0.7f), 0.7f);

    private static final Map<UUID, Integer> holding = new HashMap<>();
    private static final Map<UUID, Integer> rising = new HashMap<>();

    private SoulSystem() {}

    public static boolean hasSoulOut(PlayerEntity player) {
        return player.getCommandTags().contains(TAG);
    }

    public static void setSoulOut(PlayerEntity player, boolean out) {
        if (out) {
            player.addCommandTag(TAG);
        } else {
            player.removeCommandTag(TAG);
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(SoulHoldPayload.ID, SoulHoldPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SoulHoldPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            if (!payload.holding()) {
                holding.remove(player.getUuid());
                return;
            }
            if (hasSoulOut(player) || rising.containsKey(player.getUuid())) {
                player.sendMessage(Text.literal("Ваша душа уже вытащена"), true);
                return;
            }
            holding.put(player.getUuid(), 0);
        });
        // Без души нельзя открыть фонтан: нож (из мода Dark Fountain) не срабатывает на земле.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!hasSoulOut(player) || hit.getSide() != Direction.UP) {
                return ActionResult.PASS;
            }
            if (!Registries.ITEM.getId(player.getStackInHand(hand).getItem()).equals(KNIFE)) {
                return ActionResult.PASS;
            }
            Identifier target = Registries.BLOCK.getId(world.getBlockState(hit.getBlockPos()).getBlock());
            if (target.equals(FOUNTAIN) || target.equals(SEALED)) {
                return ActionResult.PASS; // закрыть, запечатать и распечатать можно и без души
            }
            if (!world.isClient) {
                player.sendMessage(Text.literal("Ваша душа вытащена. Без неё фонтан не создать"), true);
            }
            return ActionResult.FAIL;
        });
        // После смерти душа возвращается в тело.
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> setSoulOut(newPlayer, false));
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) {
                setSoulOut(newPlayer, false);
            }
        });
    }

    public static void clear() {
        holding.clear();
        rising.clear();
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 5 == 0) {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.isUsingItem() && hasSoulOut(p)
                        && Registries.ITEM.getId(p.getActiveItem().getItem()).equals(KNIFE)) {
                    p.stopUsingItem();
                    p.sendMessage(Text.literal("Ваша душа вытащена. Без неё фонтан не создать"), true);
                }
            }
        }
        if (holding.isEmpty() && rising.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = holding.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive()) {
                it.remove();
                continue;
            }
            int age = entry.getValue() + 1;
            entry.setValue(age);
            ServerWorld world = (ServerWorld) player.getWorld();
            double progress = (double) age / HOLD_TICKS;
            // Ритуал: игрок замирает.
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 5, 3, true, false, false));
            drawHeart(world, chest(player, 0.7), player, 0.12 + 0.3 * progress, RED);
            // Тёмные чернила и искры стягиваются к груди.
            Vec3d c = chest(player, 0.2);
            double a = age * 0.5;
            world.spawnParticles(ParticleTypes.SQUID_INK, c.x + Math.cos(a) * 1.2, c.y + Math.sin(a * 0.7) * 0.5, c.z + Math.sin(a) * 1.2,
                    1, 0, 0, 0, 0);
            world.spawnParticles(ParticleTypes.END_ROD, c.x + Math.cos(-a) * 0.7, c.y + 0.5 * progress, c.z + Math.sin(-a) * 0.7,
                    1, 0, 0, 0, 0);
            if (age % 20 == 1) {
                world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE,
                        SoundCategory.PLAYERS, 0.8f, 0.6f + (float) progress);
            }
            if (age % 4 == 0) {
                player.sendMessage(Text.literal("Душа: " + (int) (progress * 100) + "%"), true);
            }
            if (age >= HOLD_TICKS) {
                it.remove();
                rising.put(player.getUuid(), 0);
                world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE,
                        SoundCategory.PLAYERS, 1f, 1.7f);
            }
        }

        Iterator<Map.Entry<UUID, Integer>> rit = rising.entrySet().iterator();
        while (rit.hasNext()) {
            Map.Entry<UUID, Integer> entry = rit.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null || !player.isAlive()) {
                rit.remove();
                continue;
            }
            int age = entry.getValue() + 1;
            entry.setValue(age);
            ServerWorld world = (ServerWorld) player.getWorld();
            double t = (double) age / RISE_TICKS;
            // Сердце вылетает из груди и поднимается над головой.
            Vec3d from = chest(player, 0.7);
            Vec3d pos = new Vec3d(from.x, from.y + t * 1.1, from.z);
            drawHeart(world, pos, player, 0.42, RED);
            drawHeart(world, pos, player, 0.28 + 0.05 * Math.sin(age), PINK);
            world.spawnParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 2, 0.3, 0.3, 0.3, 0.02);
            if (age >= RISE_TICKS) {
                rit.remove();
                extract(player, world, pos);
            }
        }
    }

    private static void extract(ServerPlayerEntity player, ServerWorld world, Vec3d pos) {
        setSoulOut(player, true);
        ItemStack soul = new ItemStack(SoulMod.SOUL);
        soul.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Душа " + player.getName().getString()));
        player.getInventory().offerOrDrop(soul);
        world.spawnParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 60, 0.3, 0.3, 0.3, 0.25);
        world.spawnParticles(ParticleTypes.SOUL, pos.x, pos.y, pos.z, 30, 0.3, 0.3, 0.3, 0.08);
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                SoundCategory.PLAYERS, 2f, 0.7f);
        player.sendMessage(Text.literal("Душа вытащена. Фонтан без неё не создать"), true);
    }

    /** Душа возвращается в тело (из предмета «Душа»). */
    public static void restore(ServerPlayerEntity player) {
        setSoulOut(player, false);
        ServerWorld world = (ServerWorld) player.getWorld();
        Vec3d c = chest(player, 0.3);
        world.spawnParticles(ParticleTypes.HEART, c.x, c.y, c.z, 12, 0.4, 0.4, 0.4, 0.05);
        world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 30, 0.3, 0.5, 0.3, 0.15);
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                SoundCategory.PLAYERS, 2f, 1.3f);
        player.sendMessage(Text.literal("Душа вернулась"), true);
    }

    /** Точка перед грудью игрока. */
    private static Vec3d chest(PlayerEntity player, double forward) {
        double yaw = Math.toRadians(player.getYaw());
        return new Vec3d(player.getX() - Math.sin(yaw) * forward, player.getY() + 1.1,
                player.getZ() + Math.cos(yaw) * forward);
    }

    /** Сердце из частиц, повёрнутое лицом наружу от игрока. */
    private static void drawHeart(ServerWorld world, Vec3d center, PlayerEntity player, double size, DustParticleEffect color) {
        double yaw = Math.toRadians(player.getYaw());
        double rx = Math.cos(yaw);   // вправо от игрока
        double rz = Math.sin(yaw);
        for (int i = 0; i < 28; i++) {
            double t = i * Math.PI * 2 / 28;
            double hx = 16 * Math.pow(Math.sin(t), 3) / 16.0;
            double hy = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16.0;
            world.spawnParticles(color, center.x + rx * hx * size, center.y + hy * size, center.z + rz * hx * size,
                    1, 0, 0, 0, 0);
        }
    }
}
