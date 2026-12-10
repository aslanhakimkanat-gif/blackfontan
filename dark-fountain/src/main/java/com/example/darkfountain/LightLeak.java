package com.example.darkfountain;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/** Рядом с фонтаном гаснет свет, а земля чернеет и светится тусклым фиолетовым. */
public final class LightLeak {
    private static final int SNUFF_RADIUS = 8;

    private LightLeak() {}

    /** Гасим факелы, фонари, костры и свечи. */
    public static void snuff(ServerWorld world, BlockPos center) {
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = -SNUFF_RADIUS; dx <= SNUFF_RADIUS; dx++) {
            for (int dz = -SNUFF_RADIUS; dz <= SNUFF_RADIUS; dz++) {
                if (dx * dx + dz * dz > SNUFF_RADIUS * SNUFF_RADIUS) {
                    continue;
                }
                for (int dy = -4; dy <= 10; dy++) {
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = world.getBlockState(p);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.isOf(Blocks.TORCH) || state.isOf(Blocks.WALL_TORCH)
                            || state.isOf(Blocks.SOUL_TORCH) || state.isOf(Blocks.SOUL_WALL_TORCH)
                            || state.isOf(Blocks.LANTERN) || state.isOf(Blocks.SOUL_LANTERN)) {
                        world.spawnParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5,
                                6, 0.1, 0.1, 0.1, 0.02);
                        world.breakBlock(p, true);
                    } else if ((state.isOf(Blocks.CAMPFIRE) || state.isOf(Blocks.SOUL_CAMPFIRE) || state.isIn(BlockTags.CANDLES))
                            && state.contains(Properties.LIT) && state.get(Properties.LIT)) {
                        world.setBlockState(p, state.with(Properties.LIT, false));
                    }
                }
            }
        }
    }

    private static boolean isGround(BlockState state) {
        return state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.SAND)
                || state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.BASE_STONE_NETHER)
                || state.isOf(Blocks.GRAVEL) || state.isOf(Blocks.COARSE_DIRT);
    }

    /** Чёрная земля расползается вокруг основания. */
    public static void grow(ServerWorld world, BlockPos center, int radius) {
        Random random = world.random;
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = Math.sqrt(random.nextDouble()) * radius;
            int x = center.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * dist);
            for (int y = center.getY() + 3; y >= center.getY() - 4; y--) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState state = world.getBlockState(p);
                if (state.isAir() || state.isReplaceable()) {
                    continue;
                }
                if (isGround(state)) {
                    world.setBlockState(p, FountainMod.DARK_GROUND.getDefaultState());
                    world.spawnParticles(ParticleTypes.SQUID_INK, x + 0.5, y + 1.1, z + 0.5, 3, 0.2, 0.05, 0.2, 0.01);
                }
                break;
            }
        }
    }

    /** Фонтан исчез: тёмная земля снова становится обычной. */
    public static void restore(ServerWorld world, BlockPos center, Block replacement) {
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                for (int dy = -5; dy <= 5; dy++) {
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (world.getBlockState(p).isOf(FountainMod.DARK_GROUND)) {
                        world.setBlockState(p, replacement.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
    }
}
