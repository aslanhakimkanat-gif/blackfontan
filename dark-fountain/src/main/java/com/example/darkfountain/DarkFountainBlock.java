package com.example.darkfountain;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public class DarkFountainBlock extends Block {
    private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 2, 15);
    private static final int HEIGHT = 24;        // высота фонтана в блоках
    private static final double RADIUS = 10;     // радиус действия эффекта
    private static final int DELAY = 2;          // тиков между обновлениями

    public DarkFountainBlock(Settings settings) {
        super(settings);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (!world.isClient) {
            world.scheduleBlockTick(pos, this, DELAY);
        }
    }

    @Override
    public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        long time = world.getTime();

        // Чёрный столб, наверху расходится в стороны.
        for (int h = 0; h < HEIGHT; h++) {
            double spread = h < HEIGHT - 6 ? 0.18 : 0.18 + (h - (HEIGHT - 6)) * 0.35;
            world.spawnParticles(ParticleTypes.SQUID_INK, x, pos.getY() + h + 0.5, z,
                    4, spread, 0.3, spread, 0.01);
        }

        // Белые искры по спирали вокруг столба.
        for (int i = 0; i < 6; i++) {
            double h = (time * 0.3 + i * 4) % HEIGHT;
            double angle = time * 0.25 + i * Math.PI / 3;
            world.spawnParticles(ParticleTypes.END_ROD,
                    x + Math.cos(angle) * 0.8, pos.getY() + h, z + Math.sin(angle) * 0.8,
                    1, 0, 0, 0, 0);
        }

        // Раз в секунду выдаём эффект игрокам рядом.
        if (time % 20 < DELAY) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (player.squaredDistanceTo(pos.toCenterPos()) < RADIUS * RADIUS) {
                    player.addStatusEffect(new StatusEffectInstance(
                            FountainMod.darkWorld, 100, 0, true, false, true));
                }
            }
        }

        world.scheduleBlockTick(pos, this, DELAY);
    }
}
