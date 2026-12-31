package dev.spellbeasts.runesilver;

import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Sharpness and Protection on runesilver have values of their own past their maximum. All other enchantments go on as the game counts.
 *
 * <p>Each list has what is added to the game's own value one level past the maximum, and two levels past it.
 */
public final class OwnValues {
    /** The game would give 3.5 and 4 damage. With these it is 5 and 7. */
    private static final float[] SHARPNESS = {1.5F, 3};

    // In the game's points, where one blocks 4% of the damage.
    private static final float POINT = 0.04F;
    /** The game would give 5 and 6 points for each piece. With these a full set blocks 85% and 90%. */
    private static final float[] PROTECTION = {0.3125F, -0.375F};
    /** How far each piece moves the limit of 20 points, so that a full set reaches those 85% and 90%. */
    private static final float[] PROTECTION_LIMIT = {0.3125F, 0.625F};
    private static final int GAME_LIMIT = 20;

    /** What Sharpness on this weapon adds to the damage that the game has worked out. */
    public static float sharpness(ServerLevel level, ItemStack weapon) {
        return value(level, weapon, Enchantments.SHARPNESS, SHARPNESS);
    }

    /** What Protection on worn runesilver adds to the points that the game has counted. */
    public static float protection(ServerLevel level, LivingEntity wearer, DamageSource source) {
        // Protection does nothing against these.
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? 0 : worn(level, wearer, PROTECTION);
    }

    /** How much of the damage is blocked by points past the game's limit. */
    public static float blockedPastLimit(ServerLevel level, LivingEntity wearer, float damage, float points) {
        return points <= GAME_LIMIT ? 0 : damage * POINT * Math.min(points - GAME_LIMIT, worn(level, wearer, PROTECTION_LIMIT));
    }

    private static float worn(ServerLevel level, LivingEntity wearer, float[] values) {
        float sum = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = wearer.getItemBySlot(slot);
            if (slot.isArmor() && !AnvilbackPower.isWornOut(stack)) {
                sum += value(level, stack, Enchantments.PROTECTION, values);
            }
        }
        return sum;
    }

    private static float value(ServerLevel level, ItemStack stack, ResourceKey<Enchantment> key, float[] values) {
        // A data pack may have taken it out of the game.
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).map(enchantment -> value(stack, enchantment, values)).orElse(0F);
    }

    private static float value(ItemStack stack, Holder<Enchantment> enchantment, float[] values) {
        int past = stack.getEnchantments().getLevel(enchantment) - enchantment.value().getMaxLevel();
        return past <= 0 || !Runesilver.isGear(stack) ? 0 : values[Math.min(past, values.length) - 1];
    }

    /** What is added to the damage of this Sharpness, for tooltips. */
    static float sharpnessDamage(ItemStack stack, Holder<Enchantment> sharpness) {
        return value(stack, sharpness, SHARPNESS);
    }

    /** What is added to the points of this Protection, for tooltips. */
    static float protectionPoints(ItemStack stack, Holder<Enchantment> protection) {
        return value(stack, protection, PROTECTION);
    }

    private OwnValues() {
    }
}
