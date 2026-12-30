package dev.spellbeasts.item;

import java.util.Locale;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import org.jspecify.annotations.Nullable;

/** The weapons in which some beasts do one thing more than in the rest of the family, as others do in one piece of armour. */
public enum WeaponKind {
    SPEAR(Family.MELEE),
    MACE(Family.MELEE),
    BOW(Family.RANGED),
    CROSSBOW(Family.RANGED);

    private final Family family;

    WeaponKind(Family family) {
        this.family = family;
    }

    /** Which of them this item is, or null for everything else. */
    public static @Nullable WeaponKind of(ItemStack stack) {
        if (stack.is(ItemTags.SPEARS)) {
            return SPEAR;
        }
        if (stack.getItem() instanceof MaceItem) {
            return MACE;
        }
        if (stack.getItem() instanceof BowItem) {
            return BOW;
        }
        return stack.getItem() instanceof CrossbowItem ? CROSSBOW : null;
    }

    /** The family whose usual power it has as well. */
    public Family family() {
        return family;
    }

    /** Lower-case name for text keys, for example {@code spear}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
