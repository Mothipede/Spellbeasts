package dev.spellbeasts.item;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TridentItem;

/** The five groups of items. A beast does one good thing for each of them. */
public enum Family {
    /** Sword, axe, mace, spear or trident used on a creature. */
    MELEE,
    /** Bow, crossbow or thrown trident. */
    RANGED,
    /** Pickaxe, axe, shovel or hoe used on a block. */
    TOOLS,
    /** Shield or fishing rod. */
    GUARD,
    /** Helmet, chestplate, leggings, boots or elytra. */
    ARMOUR;

    /** The families this item belongs to. An axe is both melee and a tool, a trident both melee and ranged. */
    public static Set<Family> of(ItemStack stack) {
        EnumSet<Family> families = EnumSet.noneOf(Family.class);
        boolean trident = stack.getItem() instanceof TridentItem;
        if (trident || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS)
                || stack.getItem() instanceof MaceItem) {
            families.add(MELEE);
        }
        if (trident || stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            families.add(RANGED);
        }
        if (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
            families.add(TOOLS);
        }
        if (stack.getItem() instanceof ShieldItem || stack.getItem() instanceof FishingRodItem) {
            families.add(GUARD);
        }
        if (stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR)
                || stack.is(ItemTags.FOOT_ARMOR) || stack.has(DataComponents.GLIDER)) {
            families.add(ARMOUR);
        }
        return families;
    }

    /** Lower-case name for text keys, for example {@code melee}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
