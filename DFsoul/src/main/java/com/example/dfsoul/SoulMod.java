package com.example.dfsoul;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/** Аддон к Dark Fountain: можно вытащить душу (H, 3 секунды) и запереть её в клетке. */
public class SoulMod implements ModInitializer {
    public static final String MOD_ID = "dfsoul";

    public static final Block SOUL_CAGE = new SoulCageBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.IRON_GRAY)
            .nonOpaque()
            .strength(2.5f)
            .sounds(BlockSoundGroup.METAL)
            .luminance(state -> state.get(SoulCageBlock.HAS_SOUL) ? 5 : 0));
    public static final Item SOUL = new SoulItem(new Item.Settings().maxCount(1));

    @Override
    public void onInitialize() {
        Registry.register(Registries.BLOCK, id("soul_cage"), SOUL_CAGE);
        Registry.register(Registries.ITEM, id("soul_cage"), new BlockItem(SOUL_CAGE, new Item.Settings()));
        Registry.register(Registries.ITEM, id("soul"), SOUL);
        SoulSystem.register();
        ServerTickEvents.END_SERVER_TICK.register(SoulSystem::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SoulSystem.clear());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(SOUL_CAGE));
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
