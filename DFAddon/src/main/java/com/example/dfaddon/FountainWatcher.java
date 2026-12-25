package com.example.dfaddon;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Следит за фонтанами рядом с игроками: гасит свет, растит чёрную землю,
 * возвращает землю при уборке и выдаёт осколки при запечатывании.
 */
public final class FountainWatcher {
    private static final int SCAN_RADIUS = 16;
    private static final long SHARD_COOLDOWN = 24000L; // 20 минут

    private static final Map<GlobalPos, Integer> known = new HashMap<>();
    private static final Map<GlobalPos, Long> lastShards = new HashMap<>();

    private FountainWatcher() {}

    public static void clear() {
        known.clear();
        lastShards.clear();
    }

    public static void tick(MinecraftServer server) {
        int ticks = server.getTicks();
        if (ticks % 40 == 0) {
            scan(server);
        }
        if (ticks % 20 != 0 || known.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<GlobalPos, Integer>> it = known.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<GlobalPos, Integer> entry = it.next();
            GlobalPos gp = entry.getKey();
            ServerWorld world = server.getWorld(gp.dimension());
            BlockPos pos = gp.pos();
            if (world == null || !world.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (Base.isFountain(state)) {
                int secs = entry.getValue() + 1;
                entry.setValue(secs);
                if (secs % 2 == 0) {
                    LightLeak.snuff(world, pos);
                }
                LightLeak.grow(world, pos, Math.min(9, 2 + secs / 12));
                continue;
            }
            it.remove();
            boolean dark = world.getRegistryKey().equals(Base.DARK_WORLD);
            LightLeak.restore(world, pos, dark ? Blocks.BLACKSTONE : Blocks.COARSE_DIRT);
            if (Base.isSealed(state)) {
                shards(world, pos, gp);
            }
        }
    }

    /** Новые фонтаны возле игроков. */
    private static void scan(MinecraftServer server) {
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (ServerWorld world : server.getWorlds()) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                BlockPos c = player.getBlockPos();
                for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
                    for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                        for (int dy = -8; dy <= 12; dy++) {
                            p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                            if (Base.isFountain(world.getBlockState(p))) {
                                known.putIfAbsent(GlobalPos.create(world.getRegistryKey(), p.toImmutable()), 0);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Осколки за печать: не чаще раза в 20 минут с одного фонтана. */
    private static void shards(ServerWorld world, BlockPos pos, GlobalPos gp) {
        Long last = lastShards.get(gp);
        if (last != null && world.getTime() - last < SHARD_COOLDOWN) {
            return;
        }
        lastShards.put(gp, world.getTime());
        ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                new ItemStack(AddonMod.SHARD, 8 + world.random.nextInt(5)));
    }
}
