package com.example.dfaddon;

import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** Связь с модом Dark Fountain без зависимости от его кода: только по идентификаторам. */
public final class Base {
    public static final String ID = "darkfountain";
    public static final RegistryKey<World> DARK_WORLD = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(ID, "dark_world"));
    private static final Identifier FOUNTAIN = Identifier.of(ID, "dark_fountain");
    private static final Identifier SEALED = Identifier.of(ID, "sealed_fountain");

    private Base() {}

    public static boolean isFountain(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock()).equals(FOUNTAIN);
    }

    public static boolean isSealed(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock()).equals(SEALED);
    }
}
