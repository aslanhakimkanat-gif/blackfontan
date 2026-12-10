package com.example.darkfountain;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Random;

/**
 * Области Тёмного мира: пустой лес, замок из чёрного камня, пещеры с кристаллами.
 * Чанк оформляется один раз, когда рядом оказывается игрок. Метка: бедрок на высоте 1.
 */
public final class DarkTerrain {
    private static final int SURFACE = 39;
    private static final int CELL = 6; // размер области в чанках
    private static final int VIEW = 4; // на сколько чанков вокруг игрока готовим мир

    private DarkTerrain() {}

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 2 != 0) {
            return;
        }
        ServerWorld world = server.getWorld(DarkWorld.KEY);
        if (world == null) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            int pcx = player.getBlockX() >> 4;
            int pcz = player.getBlockZ() >> 4;
            for (int r = 0; r <= VIEW; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        if (prepare(world, pcx + dx, pcz + dz)) {
                            return; // один чанк за раз, чтобы не было лагов
                        }
                    }
                }
            }
        }
    }

    /** true, если чанк оформили прямо сейчас. */
    private static boolean prepare(ServerWorld world, int cx, int cz) {
        WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
        if (chunk == null) {
            return false;
        }
        BlockPos marker = new BlockPos(cx * 16, 1, cz * 16);
        if (chunk.getBlockState(marker).isOf(Blocks.BEDROCK)) {
            return false;
        }
        world.setBlockState(marker, Blocks.BEDROCK.getDefaultState(), Block.NOTIFY_LISTENERS);
        if (cx * cx + cz * cz <= 4) {
            return true; // площадка у фонтана остаётся чистой
        }
        Random rnd = new Random(cx * 341873128712L + cz * 132897987541L + 7L);
        int zone = Math.floorMod((Math.floorDiv(cx, CELL) * 73856093) ^ (Math.floorDiv(cz, CELL) * 19349663), 3);
        switch (zone) {
            case 0 -> forest(world, cx * 16, cz * 16, rnd);
            case 1 -> castle(world, cx * 16, cz * 16, rnd);
            default -> crystals(world, cx * 16, cz * 16, rnd);
        }
        return true;
    }

    private static void set(ServerWorld world, int x, int y, int z, BlockState state) {
        world.setBlockState(new BlockPos(x, y, z), state, Block.NOTIFY_LISTENERS);
    }

    private static BlockState at(ServerWorld world, int x, int y, int z) {
        return world.getBlockState(new BlockPos(x, y, z));
    }

    // ---------- пустой лес ----------
    private static void forest(ServerWorld world, int x0, int z0, Random rnd) {
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                float f = rnd.nextFloat();
                set(world, x0 + dx, SURFACE, z0 + dz,
                        (f < 0.2 ? Blocks.GRAVEL : f < 0.6 ? Blocks.COARSE_DIRT : Blocks.PODZOL).getDefaultState());
                if (rnd.nextFloat() < 0.04f) {
                    set(world, x0 + dx, SURFACE + 1, z0 + dz, Blocks.DEAD_BUSH.getDefaultState());
                }
            }
        }
        int trees = 1 + rnd.nextInt(4);
        BlockState wood = Blocks.DARK_OAK_WOOD.getDefaultState();
        for (int i = 0; i < trees; i++) {
            int x = x0 + 3 + rnd.nextInt(10);
            int z = z0 + 3 + rnd.nextInt(10);
            int h = 5 + rnd.nextInt(5);
            for (int y = 1; y <= h; y++) {
                set(world, x, SURFACE + y, z, wood);
            }
            // голые ветки без листвы
            for (Direction dir : Direction.Type.HORIZONTAL) {
                if (rnd.nextFloat() < 0.6f) {
                    int by = SURFACE + 3 + rnd.nextInt(Math.max(1, h - 3));
                    int len = 1 + rnd.nextInt(2);
                    for (int s = 1; s <= len; s++) {
                        set(world, x + dir.getOffsetX() * s, by + (s > 1 ? 1 : 0), z + dir.getOffsetZ() * s, wood);
                    }
                }
            }
        }
    }

    // ---------- замок ----------
    private static BlockState brick(Random rnd) {
        return (rnd.nextFloat() < 0.25f ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS
                : Blocks.POLISHED_BLACKSTONE_BRICKS).getDefaultState();
    }

    private static void castle(ServerWorld world, int x0, int z0, Random rnd) {
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                set(world, x0 + dx, SURFACE, z0 + dz, brick(rnd));
            }
        }
        float f = rnd.nextFloat();
        if (f < 0.25f) {
            tower(world, x0 + 4, z0 + 4, rnd);
        } else if (f < 0.5f) {
            wall(world, x0, z0 + 8, rnd);
        } else {
            for (int i = 0; i < 6; i++) { // руины
                int x = x0 + 1 + rnd.nextInt(14);
                int z = z0 + 1 + rnd.nextInt(14);
                int h = 1 + rnd.nextInt(3);
                for (int y = 1; y <= h; y++) {
                    set(world, x, SURFACE + y, z, brick(rnd));
                }
            }
        }
    }

    private static void tower(ServerWorld world, int x0, int z0, Random rnd) {
        int size = 8;
        int height = 14;
        for (int y = 1; y <= height; y++) {
            for (int dx = 0; dx < size; dx++) {
                for (int dz = 0; dz < size; dz++) {
                    boolean edge = dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1;
                    if (edge) {
                        set(world, x0 + dx, SURFACE + y, z0 + dz, brick(rnd));
                    } else {
                        set(world, x0 + dx, SURFACE + y, z0 + dz, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
        // этаж на середине высоты
        for (int dx = 1; dx < size - 1; dx++) {
            for (int dz = 1; dz < size - 1; dz++) {
                set(world, x0 + dx, SURFACE + 7, z0 + dz, brick(rnd));
            }
        }
        set(world, x0 + 3, SURFACE + 7, z0 + 3, Blocks.AIR.getDefaultState()); // люк между этажами
        set(world, x0 + 4, SURFACE + 7, z0 + 3, Blocks.AIR.getDefaultState());
        // дверь с южной стороны
        for (int y = 1; y <= 2; y++) {
            set(world, x0 + 3, SURFACE + y, z0 + size - 1, Blocks.AIR.getDefaultState());
            set(world, x0 + 4, SURFACE + y, z0 + size - 1, Blocks.AIR.getDefaultState());
        }
        // бойницы
        for (int i = 2; i <= 5; i += 3) {
            set(world, x0, SURFACE + 4, z0 + i, Blocks.IRON_BARS.getDefaultState());
            set(world, x0 + size - 1, SURFACE + 11, z0 + i, Blocks.IRON_BARS.getDefaultState());
            set(world, x0 + i, SURFACE + 4, z0, Blocks.IRON_BARS.getDefaultState());
            set(world, x0 + i, SURFACE + 11, z0 + size - 1, Blocks.IRON_BARS.getDefaultState());
        }
        // зубцы наверху
        for (int dx = 0; dx < size; dx++) {
            for (int dz = 0; dz < size; dz++) {
                boolean edge = dx == 0 || dz == 0 || dx == size - 1 || dz == size - 1;
                if (edge && (dx + dz) % 2 == 0) {
                    set(world, x0 + dx, SURFACE + height + 1, z0 + dz, brick(rnd));
                }
            }
        }
    }

    private static void wall(ServerWorld world, int x0, int z, Random rnd) {
        for (int dx = 0; dx < 16; dx++) {
            if (rnd.nextFloat() < 0.15f) {
                continue; // пролом
            }
            int h = 4 + rnd.nextInt(3);
            for (int y = 1; y <= h; y++) {
                set(world, x0 + dx, SURFACE + y, z, brick(rnd));
            }
            if (dx % 2 == 0) {
                set(world, x0 + dx, SURFACE + h + 1, z, brick(rnd));
            }
        }
    }

    // ---------- пещеры с кристаллами ----------
    private static void crystals(ServerWorld world, int x0, int z0, Random rnd) {
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                set(world, x0 + dx, SURFACE, z0 + dz,
                        (rnd.nextFloat() < 0.3f ? Blocks.TUFF : Blocks.SMOOTH_BASALT).getDefaultState());
                if (rnd.nextFloat() < 0.02f) {
                    set(world, x0 + dx, SURFACE + 1, z0 + dz, Blocks.AMETHYST_CLUSTER.getDefaultState());
                }
            }
        }
        if (rnd.nextFloat() > 0.6f) {
            return;
        }
        int cx = x0 + 7 + rnd.nextInt(3);
        int cz = z0 + 7 + rnd.nextInt(3);
        int cy = 27;
        int rx = 5 + rnd.nextInt(2);
        int ry = 4 + rnd.nextInt(2);
        // полость
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rx; dz <= rx; dz++) {
                    double d = (double) dx * dx / (rx * rx) + (double) dy * dy / (ry * ry) + (double) dz * dz / (rx * rx);
                    if (d <= 1.0) {
                        set(world, cx + dx, cy + dy, cz + dz, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
        // вход: шахта вниз
        for (int y = cy; y <= SURFACE; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(world, cx + dx, y, cz + dz, Blocks.AIR.getDefaultState());
                }
            }
        }
        // кристаллы на полу и потолке
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rx; dz <= rx; dz++) {
                    int x = cx + dx, y = cy + dy, z = cz + dz;
                    if (!at(world, x, y, z).isAir()) {
                        continue;
                    }
                    if (at(world, x, y - 1, z).isOf(Blocks.DEEPSLATE) || at(world, x, y - 1, z).isOf(Blocks.BLACKSTONE)) {
                        float f = rnd.nextFloat();
                        if (f < 0.04f) {
                            int h = 2 + rnd.nextInt(3);
                            for (int i = 0; i < h; i++) {
                                set(world, x, y + i, z, Blocks.AMETHYST_BLOCK.getDefaultState());
                            }
                            set(world, x, y + h, z, Blocks.AMETHYST_CLUSTER.getDefaultState());
                        } else if (f < 0.22f) {
                            set(world, x, y, z, Blocks.AMETHYST_CLUSTER.getDefaultState());
                        }
                    } else if (at(world, x, y + 1, z).isOf(Blocks.BLACKSTONE) && rnd.nextFloat() < 0.15f) {
                        set(world, x, y, z, Blocks.AMETHYST_CLUSTER.getDefaultState()
                                .with(AmethystClusterBlock.FACING, Direction.DOWN));
                    }
                }
            }
        }
    }
}
