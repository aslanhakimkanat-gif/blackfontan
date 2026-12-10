package com.example.darkfountain;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Тёмный мир: вход через фонтан, запечатывание возвращает домой. */
public final class DarkWorld {
    public static final RegistryKey<World> KEY = RegistryKey.of(RegistryKeys.WORLD, FountainMod.id("dark_world"));

    /** Где стоит фонтан в Тёмном мире. Пол плоского мира: y = 39. */
    private static final BlockPos CENTER = new BlockPos(0, 40, 0);
    private static final int RETURN_TICKS = 200; // через 10 секунд после печати

    private static final Map<UUID, GlobalPos> origins = new HashMap<>();
    private static final Map<UUID, Integer> returnAt = new HashMap<>();
    private static final Map<GlobalPos, Long> lastShards = new HashMap<>();

    private DarkWorld() {}

    public static void enter(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        ServerWorld dark = server == null ? null : server.getWorld(KEY);
        if (dark == null) {
            StringBuilder names = new StringBuilder();
            if (server != null) {
                for (ServerWorld w : server.getWorlds()) {
                    names.append(w.getRegistryKey().getValue()).append(' ');
                }
            }
            player.sendMessage(Text.literal("Тёмный мир не загружен. Измерения: " + names
                    + "| Нужен перезапуск мира и мод в папке mods."), false);
            return;
        }
        try {
            origins.put(player.getUuid(), GlobalPos.create(player.getWorld().getRegistryKey(), player.getBlockPos()));
            prepare(dark);
            Entity moved = player.teleportTo(new net.minecraft.world.TeleportTarget(dark,
                    new Vec3d(CENTER.getX() + 0.5, CENTER.getY(), CENTER.getZ() + 4.5), Vec3d.ZERO,
                    180f, 0f, net.minecraft.world.TeleportTarget.NO_OP));
            if (moved == null) {
                player.sendMessage(Text.literal("Не удалось перенести в Тёмный мир (телепорт вернул null)"), false);
                return;
            }
            player.sendMessage(Text.literal("Тёмный мир. Запечатайте фонтан ножом (ПКМ), чтобы вернуться"), true);
        } catch (Exception e) {
            player.sendMessage(Text.literal("Ошибка входа: " + e), false);
        }
    }

    /** Площадка с фонтаном: создаётся при первом входе. */
    private static void prepare(ServerWorld world) {
        if (world.getBlockState(CENTER).isOf(FountainMod.FOUNTAIN)
                || world.getBlockState(CENTER).isOf(FountainMod.SEALED)) {
            return;
        }
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 > 81) {
                    continue;
                }
                world.setBlockState(CENTER.add(dx, -1, dz),
                        r2 >= 64 ? Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState()
                                : r2 <= 4 ? Blocks.CRYING_OBSIDIAN.getDefaultState()
                                : Blocks.OBSIDIAN.getDefaultState());
            }
        }
        world.setBlockState(CENTER, FountainMod.FOUNTAIN.getDefaultState());
    }

    /** Запечатывание: фонтан гаснет, через несколько секунд все возвращаются. */
    public static void seal(ServerWorld world, BlockPos pos) {
        world.setBlockState(pos, FountainMod.SEALED.getDefaultState());
        LightLeak.restore(world, pos, Blocks.BLACKSTONE);
        // Осколки: не чаще раза в 20 минут с одного фонтана, чтобы нельзя было фармить.
        GlobalPos gp = GlobalPos.create(world.getRegistryKey(), pos.toImmutable());
        Long last = lastShards.get(gp);
        if (last == null || world.getTime() - last > 24000L) {
            lastShards.put(gp, world.getTime());
            net.minecraft.util.ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new net.minecraft.item.ItemStack(FountainMod.SHARD, 8 + world.random.nextInt(5)));
        }
        world.playSound(null, pos, FountainMod.SEAL_SOUND, SoundCategory.BLOCKS, 2f, 1f);
        world.spawnParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                200, 0.5, 1.5, 0.5, 0.1);
        world.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                100, 0.4, 2.0, 0.4, 0.25);
        // Гул фонтана прерываем, чтобы он не заглушал печать.
        StopSoundS2CPacket stop = new StopSoundS2CPacket(FountainMod.id("fountain_loop"), SoundCategory.BLOCKS);
        int now = world.getServer().getTicks();
        for (ServerPlayerEntity player : world.getPlayers()) {
            player.networkHandler.sendPacket(stop);
            if (player.squaredDistanceTo(pos.toCenterPos()) < 48 * 48) {
                returnAt.put(player.getUuid(), now + RETURN_TICKS);
            }
        }
    }

    public static void tick(MinecraftServer server) {
        if (returnAt.isEmpty()) {
            return;
        }
        int now = server.getTicks();
        Iterator<Map.Entry<UUID, Integer>> it = returnAt.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            if (now < entry.getValue() && now >= entry.getValue() - RETURN_TICKS) {
                continue;
            }
            it.remove();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player != null && player.getWorld().getRegistryKey().equals(KEY)) {
                leave(player);
            }
        }
    }

    public static void leave(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        GlobalPos origin = origins.remove(player.getUuid());
        ServerWorld world = origin == null ? null : server.getWorld(origin.dimension());
        Vec3d pos;
        if (world != null) {
            pos = Vec3d.ofBottomCenter(origin.pos());
        } else {
            world = server.getOverworld();
            BlockPos spawn = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING, world.getSpawnPos());
            pos = Vec3d.ofBottomCenter(spawn);
        }
        player.teleportTo(new net.minecraft.world.TeleportTarget(world, pos, Vec3d.ZERO,
                player.getYaw(), 0f, net.minecraft.world.TeleportTarget.NO_OP));
        player.sendMessage(Text.literal("Фонтан запечатан. Вы вернулись"), true);
    }

    public static void clear() {
        origins.clear();
        returnAt.clear();
        lastShards.clear();
    }
}
