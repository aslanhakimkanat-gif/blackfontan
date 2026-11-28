package com.example.darkfountain;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/** ПКМ по земле в темноте: открыть фонтан. ПКМ по фонтану: закрыть. */
public class DarkKnifeItem extends Item {
    private static final int MAX_LIGHT = 7; // светлее этого фонтан не открыть

    public DarkKnifeItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos clicked = context.getBlockPos();
        PlayerEntity player = context.getPlayer();
        if (player == null || !player.getAbilities().allowModifyWorld) {
            return ActionResult.PASS;
        }

        if (world.getBlockState(clicked).isOf(FountainMod.FOUNTAIN)) {
            if (!world.isClient) {
                world.removeBlock(clicked, false);
                world.playSound(null, clicked, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1f, 0.7f);
            }
            return ActionResult.success(world.isClient);
        }

        BlockPos above = clicked.up();
        if (context.getSide() != Direction.UP
                || !world.getBlockState(clicked).isSideSolidFullSquare(world, clicked, Direction.UP)
                || !world.getBlockState(above).isReplaceable()) {
            return ActionResult.PASS;
        }

        if (world instanceof ServerWorld serverWorld) {
            // Проверяет сервер: учитываются и факелы, и дневной свет.
            if (serverWorld.getLightLevel(above) > MAX_LIGHT) {
                player.sendMessage(Text.literal("Здесь слишком светло. Нужно тёмное место."), true);
                return ActionResult.FAIL;
            }
            world.setBlockState(above, FountainMod.FOUNTAIN.getDefaultState());
            burst(serverWorld, above);
            player.getItemCooldownManager().set(this, 60);
        }
        return ActionResult.success(world.isClient);
    }

    /** Эффект открытия: гром, взрыв чернил и короткая темнота. */
    private static void burst(ServerWorld world, BlockPos pos) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.2;
        double z = pos.getZ() + 0.5;
        world.playSound(null, pos, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.BLOCKS, 0.7f, 0.6f);
        world.spawnParticles(ParticleTypes.SQUID_INK, x, y, z, 150, 0.4, 0.2, 0.4, 0.35);
        world.spawnParticles(ParticleTypes.END_ROD, x, y, z, 80, 0.2, 0.2, 0.2, 0.3);
        for (ServerPlayerEntity nearby : world.getPlayers()) {
            if (nearby.squaredDistanceTo(pos.toCenterPos()) < 16 * 16) {
                nearby.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 60, 0));
            }
        }
    }
}
