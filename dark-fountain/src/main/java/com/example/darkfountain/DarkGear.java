package com.example.darkfountain;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Тёмное снаряжение работает только там, где темно (уровень света 7 и меньше). */
public final class DarkGear {
    private DarkGear() {}

    public static boolean isDark(World world, BlockPos pos) {
        world.calculateAmbientDarkness();
        return world.getLightLevel(pos) <= 7;
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof PersistentProjectileEntity arrow && arrow.getOwner() instanceof PlayerEntity owner) {
                boolean bow = owner.getMainHandStack().getItem() instanceof DarkBowItem
                        || owner.getOffHandStack().getItem() instanceof DarkBowItem;
                if (bow && isDark(world, owner.getBlockPos())) {
                    arrow.setDamage(arrow.getDamage() + 2.0);
                    arrow.setCritical(true);
                }
            }
        });
        // В Тёмном мире с монстров падают осколки.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof HostileEntity && entity.getWorld() instanceof ServerWorld w
                    && w.getRegistryKey().equals(DarkWorld.KEY) && w.random.nextFloat() < 0.4f) {
                entity.dropStack(new ItemStack(FountainMod.SHARD));
            }
        });
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % 10 != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!isDark(player.getWorld(), player.getBlockPos())) {
                continue;
            }
            if (player.getMainHandStack().getItem() instanceof DarkSwordItem) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 40, 0, true, false, true));
            }
            int pieces = 0;
            for (ItemStack stack : player.getArmorItems()) {
                if (stack.getItem() instanceof DarkArmorItem) {
                    pieces++;
                }
            }
            if (pieces >= 2) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, pieces == 4 ? 1 : 0, true, false, true));
            }
            if (pieces == 4) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 300, 0, true, false, true));
            }
        }
    }
}
