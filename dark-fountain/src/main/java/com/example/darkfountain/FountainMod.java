package com.example.darkfountain;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ArmorMaterial;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;
import java.util.EnumMap;
import java.util.List;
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

    public static final Block DARK_GROUND = new DarkGroundBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.BLACK)
            .strength(1.5f)
            .sounds(BlockSoundGroup.DEEPSLATE)
            .luminance(state -> 4));

    public static final Item SHARD = new Item(new Item.Settings());

    public static final ToolMaterial DARK_TOOLS = new ToolMaterial() {
        @Override public int getDurability() { return 1561; }
        @Override public float getMiningSpeedMultiplier() { return 8.0f; }
        @Override public float getAttackDamage() { return 3.0f; }
        @Override public TagKey<Block> getInverseTag() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getEnchantability() { return 18; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.ofItems(SHARD); }
    };

    public static final RegistryEntry<ArmorMaterial> DARK_ARMOR = Registry.registerReference(
            Registries.ARMOR_MATERIAL, id("dark_shard"),
            new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                        map.put(ArmorItem.Type.BOOTS, 3);
                        map.put(ArmorItem.Type.LEGGINGS, 6);
                        map.put(ArmorItem.Type.CHESTPLATE, 8);
                        map.put(ArmorItem.Type.HELMET, 3);
                        map.put(ArmorItem.Type.BODY, 11);
                    }),
                    18,
                    SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE,
                    () -> Ingredient.ofItems(SHARD),
                    List.of(new ArmorMaterial.Layer(id("dark_shard"))),
                    2.0f,
                    0.05f));

    public static final Item DARK_SWORD = new DarkSwordItem(DARK_TOOLS, new Item.Settings()
            .attributeModifiers(net.minecraft.item.SwordItem.createAttributeModifiers(DARK_TOOLS, 3, -2.4f)));
    public static final Item DARK_BOW = new DarkBowItem(new Item.Settings().maxDamage(600));
    public static final Item DARK_HELMET = new DarkArmorItem(DARK_ARMOR, ArmorItem.Type.HELMET,
            new Item.Settings().maxDamage(ArmorItem.Type.HELMET.getMaxDamage(37)));
    public static final Item DARK_CHESTPLATE = new DarkArmorItem(DARK_ARMOR, ArmorItem.Type.CHESTPLATE,
            new Item.Settings().maxDamage(ArmorItem.Type.CHESTPLATE.getMaxDamage(37)));
    public static final Item DARK_LEGGINGS = new DarkArmorItem(DARK_ARMOR, ArmorItem.Type.LEGGINGS,
            new Item.Settings().maxDamage(ArmorItem.Type.LEGGINGS.getMaxDamage(37)));
    public static final Item DARK_BOOTS = new DarkArmorItem(DARK_ARMOR, ArmorItem.Type.BOOTS,
            new Item.Settings().maxDamage(ArmorItem.Type.BOOTS.getMaxDamage(37)));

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
        Registry.register(Registries.BLOCK, id("dark_ground"), DARK_GROUND);
        Registry.register(Registries.ITEM, id("dark_shard"), SHARD);
        Registry.register(Registries.ITEM, id("dark_sword"), DARK_SWORD);
        Registry.register(Registries.ITEM, id("dark_bow"), DARK_BOW);
        Registry.register(Registries.ITEM, id("dark_helmet"), DARK_HELMET);
        Registry.register(Registries.ITEM, id("dark_chestplate"), DARK_CHESTPLATE);
        Registry.register(Registries.ITEM, id("dark_leggings"), DARK_LEGGINGS);
        Registry.register(Registries.ITEM, id("dark_boots"), DARK_BOOTS);
        ServerTickEvents.END_SERVER_TICK.register(DarkTerrain::tick);
        ServerTickEvents.END_SERVER_TICK.register(DarkGear::tick);
        DarkGear.register();
        Registry.register(Registries.SOUND_EVENT, id("fountain_seal"), SEAL_SOUND);
        ServerTickEvents.END_SERVER_TICK.register(DarkWorld::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DarkWorld.clear());
        Registry.register(Registries.SOUND_EVENT, id("fountain_open"), OPEN_SOUND);
        Registry.register(Registries.SOUND_EVENT, id("fountain_loop"), LOOP_SOUND);
        Registry.register(Registries.SOUND_EVENT, id("great_shine"), SHINE_SOUND);
        darkWorld = Registry.registerReference(Registries.STATUS_EFFECT, id("dark_world"), new DarkWorldEffect());

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(KNIFE));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.add(SHARD));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(DARK_SWORD);
            entries.add(DARK_BOW);
            entries.add(DARK_HELMET);
            entries.add(DARK_CHESTPLATE);
            entries.add(DARK_LEGGINGS);
            entries.add(DARK_BOOTS);
        });
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
