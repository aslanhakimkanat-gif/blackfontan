package com.example.darkfountain;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public class FountainMod implements ModInitializer {
    public static final String MOD_ID = "darkfountain";

    public static final Block FOUNTAIN = new DarkFountainBlock(AbstractBlock.Settings.create()
            .noCollision()
            .nonOpaque()
            .strength(0.5f)
            .luminance(state -> 7)
            .dropsNothing());

    public static final Block SEALED = new SealedFountainBlock(AbstractBlock.Settings.create()
            .noCollision()
            .nonOpaque()
            .strength(0.5f)
            .dropsNothing());

    public static final Item KNIFE = new DarkKnifeItem(new Item.Settings().maxCount(1));

    public static RegistryEntry<StatusEffect> darkWorld;

    public static final SoundEvent OPEN_SOUND = SoundEvent.of(id("fountain_open"));
    public static final SoundEvent LOOP_SOUND = SoundEvent.of(id("fountain_loop"));
    public static final SoundEvent SEAL_SOUND = SoundEvent.of(id("fountain_seal"));
    public static final SoundEvent SHINE_SOUND = SoundEvent.of(id("great_shine"));

    @Override
    public void onInitialize() {
        Registry.register(Registries.BLOCK, id("dark_fountain"), FOUNTAIN);
        Registry.register(Registries.BLOCK, id("sealed_fountain"), SEALED);
        Registry.register(Registries.ITEM, id("dark_knife"), KNIFE);
        Registry.register(Registries.SOUND_EVENT, id("fountain_seal"), SEAL_SOUND);
        ServerTickEvents.END_SERVER_TICK.register(DarkWorld::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DarkWorld.clear());
        Registry.register(Registries.SOUND_EVENT, id("fountain_open"), OPEN_SOUND);
        Registry.register(Registries.SOUND_EVENT, id("fountain_loop"), LOOP_SOUND);
        Registry.register(Registries.SOUND_EVENT, id("great_shine"), SHINE_SOUND);
        darkWorld = Registry.registerReference(Registries.STATUS_EFFECT, id("dark_world"), new DarkWorldEffect());

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(KNIFE));
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
