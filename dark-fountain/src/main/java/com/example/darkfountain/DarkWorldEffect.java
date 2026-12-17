package com.example.darkfountain;

import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

/** «Тёмный мир»: +20% к скорости и урону. */
public class DarkWorldEffect extends StatusEffect {
    public DarkWorldEffect() {
        super(StatusEffectCategory.BENEFICIAL, 0x2A0A45);
        addAttributeModifier(EntityAttributes.GENERIC_MOVEMENT_SPEED, FountainMod.id("dark_speed"),
                0.2, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(EntityAttributes.GENERIC_ATTACK_DAMAGE, FountainMod.id("dark_damage"),
                0.2, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
