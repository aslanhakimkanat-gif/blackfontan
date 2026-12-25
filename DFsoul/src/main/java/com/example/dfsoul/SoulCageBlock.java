package com.example.dfsoul;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Клетка для душ: ПКМ душой запирает её, ПКМ пустой рукой достаёт обратно. */
public class SoulCageBlock extends Block {
    public static final BooleanProperty HAS_SOUL = BooleanProperty.of("has_soul");
    private static final VoxelShape SHAPE = Block.createCuboidShape(3, 0, 3, 13, 14, 13);

    public SoulCageBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(HAS_SOUL, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(HAS_SOUL);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        ItemStack held = player.getStackInHand(Hand.MAIN_HAND);
        ServerWorld sw = (ServerWorld) world;
        if (state.get(HAS_SOUL)) {
            if (!held.isEmpty()) {
                player.sendMessage(Text.literal("Чтобы достать душу, освободите руку"), true);
                return ActionResult.CONSUME;
            }
            world.setBlockState(pos, state.with(HAS_SOUL, false));
            player.getInventory().offerOrDrop(new ItemStack(SoulMod.SOUL));
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 1.4f);
            sw.spawnParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    20, 0.2, 0.2, 0.2, 0.1);
        } else if (held.isOf(SoulMod.SOUL)) {
            if (!player.getAbilities().creativeMode) {
                held.decrement(1);
            }
            world.setBlockState(pos, state.with(HAS_SOUL, true));
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 1f, 0.8f);
            world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 1.5f, 0.6f);
            sw.spawnParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    25, 0.25, 0.3, 0.25, 0.05);
            sw.spawnParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    3, 0.2, 0.1, 0.2, 0.0);
        } else {
            player.sendMessage(Text.literal("Клетка пуста. ПКМ душой, чтобы запереть её"), true);
        }
        return ActionResult.CONSUME;
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && state.get(HAS_SOUL) && !world.isClient) {
            net.minecraft.util.ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(SoulMod.SOUL));
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
