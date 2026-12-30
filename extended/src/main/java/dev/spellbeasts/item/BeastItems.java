package dev.spellbeasts.item;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.hammer.Tempering;
import dev.spellbeasts.power.Weapon;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The only place that reads or changes the beasts and the heat of an item.
 *
 * <p>Works on both sides, but call the methods that change a stack on the server only.
 */
public final class BeastItems {
    /** Items that can be heated and can hold beasts. */
    public static final TagKey<Item> HOLDS_BEASTS = tag("holds_beasts");
    public static final TagKey<Item> CAPACITY_2 = tag("capacity_2");
    public static final TagKey<Item> CAPACITY_3 = tag("capacity_3");
    public static final TagKey<Item> CAPACITY_5 = tag("capacity_5");

    /** What came of putting a beast into an item. */
    public enum BindResult {
        /** The beast took a free place. */
        ADDED,
        /** A weaker beast of the same type made way for it. */
        REPLACED,
        /** It joined an equal beast, which went up a level. */
        MERGED,
        /** The item already holds this beast, at least as strong. Nothing changed. */
        WEAKER,
        /** No free place. Nothing changed. */
        FULL,
        /** This kind of item can't hold beasts. Nothing changed. */
        NOT_A_HOLDER;

        /** Whether the beast is now in the item. */
        public boolean bound() {
            return this == ADDED || this == REPLACED || this == MERGED;
        }
    }

    // Beasts

    public static boolean canHold(ItemStack stack) {
        return stack.is(HOLDS_BEASTS);
    }

    /** How many beasts fit into this stack; 0 if it can't hold any. */
    public static int capacity(ItemStack stack) {
        if (!canHold(stack)) return 0;
        // An item holds no beast twice, so this is as many as there can ever be.
        if (isOpenToEveryBeast(stack)) return BeastTypes.all().size();
        int extra = Tempering.extraPlaces(stack);
        if (stack.is(CAPACITY_5)) return 5 + extra;
        if (stack.is(CAPACITY_3)) return 3 + extra;
        if (stack.is(CAPACITY_2)) return 2 + extra;
        return 1 + extra;
    }

    /** Whether it has killed Hundredhide, and so can hold one of every beast. */
    public static boolean isOpenToEveryBeast(ItemStack stack) {
        return stack.has(ModComponents.EVERY_HIDE);
    }

    /** Gives it room for one of every beast, for good. */
    public static void openToEveryBeast(ItemStack stack) {
        stack.set(ModComponents.EVERY_HIDE, Unit.INSTANCE);
    }

    /** The beasts in this stack, oldest first. Never null, can't be changed, may contain unknown types. */
    public static List<BoundBeast> beasts(ItemStack stack) {
        return stack.getOrDefault(ModComponents.BEASTS, BoundBeasts.EMPTY).beasts();
    }

    public static boolean hasBeasts(ItemStack stack) {
        return !beasts(stack).isEmpty();
    }

    @Nullable
    public static BoundBeast get(ItemStack stack, Identifier type) {
        return stack.getOrDefault(ModComponents.BEASTS, BoundBeasts.EMPTY).get(type);
    }

    /** The level of this beast in the stack, or 0 if it isn't there. */
    public static int level(ItemStack stack, Identifier type) {
        BoundBeast beast = get(stack, type);
        return beast == null ? 0 : beast.level();
    }

    public static int freePlaces(ItemStack stack) {
        return Math.max(0, capacity(stack) - beasts(stack).size());
    }

    /**
     * Puts a beast into the item by the rules for a hot kill: a free place is needed, except when the item already holds
     * the same beast. Then the stronger one stays, and two equal ones become one a level higher, up to V.
     */
    public static BindResult bind(ItemStack stack, BoundBeast beast) {
        if (stack.isEmpty() || !canHold(stack)) {
            return BindResult.NOT_A_HOLDER;
        }
        BoundBeast old = get(stack, beast.type());
        if (old == null) {
            if (freePlaces(stack) == 0) {
                return BindResult.FULL;
            }
            put(stack, beast);
            return BindResult.ADDED;
        }
        if (beast.isStrongerThan(old)) {
            put(stack, beast);
            return BindResult.REPLACED;
        }
        if (old.level() == beast.level() && old.elder() == beast.elder() && old.level() < BoundBeast.MAX_MERGED_LEVEL) {
            // A name outlives this, whichever of the two has it.
            put(stack, (old.name().isPresent() ? old : beast).oneHigher());
            return BindResult.MERGED;
        }
        return BindResult.WEAKER;
    }

    /** Sets a beast without asking about capacity, replacing one of the same type. For commands and special rewards. */
    public static void put(ItemStack stack, BoundBeast beast) {
        store(stack, stack.getOrDefault(ModComponents.BEASTS, BoundBeasts.EMPTY).with(beast));
    }

    /** Takes a beast out. Returns it, or null if it wasn't there. */
    @Nullable
    public static BoundBeast remove(ItemStack stack, Identifier type) {
        BoundBeasts all = stack.getOrDefault(ModComponents.BEASTS, BoundBeasts.EMPTY);
        BoundBeast beast = all.get(type);
        if (beast != null) {
            store(stack, all.without(type));
        }
        return beast;
    }

    /** The strongest known beast in this stack, or null if there is none. @param elders whether it may be an Elder */
    public static @Nullable BoundBeast strongest(ItemStack stack, boolean elders) {
        BoundBeast best = null;
        for (BoundBeast beast : beasts(stack)) {
            if ((elders || !beast.elder()) && beast.resolve() != null && (best == null || beast.isStrongerThan(best))) {
                best = beast;
            }
        }
        return best;
    }

    // Marks

    /** Marks this stack, so that {@link #takeMark} finds it wherever the player has put it. Returns the mark, never 0. */
    public static long mark(ItemStack stack) {
        long mark = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        stack.set(ModComponents.MARK, mark);
        return mark;
    }

    /** Also true for the copy of a bow that an arrow carries. */
    public static boolean hasMark(ItemStack stack, long mark) {
        return stack.getOrDefault(ModComponents.MARK, 0L) == mark;
    }

    /**
     * Finds the marked stack and takes the mark off: among the player's things, on their mouse pointer, or in a trident they
     * have thrown in this level. Null if the player no longer has it.
     */
    public static @Nullable ItemStack takeMark(ServerLevel level, Player player, long mark) {
        List<ItemStack> places = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            places.add(player.getInventory().getItem(slot));
        }
        places.add(player.containerMenu.getCarried());
        level.getEntities(EntityTypes.TRIDENT, trident -> trident.getOwner() == player).forEach(trident -> places.add(trident.getWeaponItem()));
        for (ItemStack stack : places) {
            if (hasMark(stack, mark)) {
                stack.remove(ModComponents.MARK);
                return stack;
            }
        }
        return null;
    }

    private static void store(ItemStack stack, BoundBeasts beasts) {
        if (beasts.beasts().isEmpty()) {
            stack.remove(ModComponents.BEASTS);
            stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        } else {
            stack.set(ModComponents.BEASTS, beasts);
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
    }

    // Heat

    public static boolean isHot(ItemStack stack, Level level) {
        return heatLeft(stack, level) > 0;
    }

    /** Ticks until the stack is cold; 0 if it is cold already. */
    public static long heatLeft(ItemStack stack, Level level) {
        Heat heat = stack.get(ModComponents.HEAT);
        return heat == null ? 0 : Math.max(0, heat.coolsAt() - level.getGameTime());
    }

    /** Heats the stack for the full time from the config. Returns false if this item can't be heated. */
    public static boolean heat(ItemStack stack, Level level) {
        return heat(stack, level, ExtendedConfig.get().heatSeconds * 20);
    }

    public static boolean heat(ItemStack stack, Level level, int ticks) {
        if (stack.isEmpty() || !canHold(stack)) {
            return false;
        }
        Heat old = stack.get(ModComponents.HEAT);
        long mark = old == null ? ThreadLocalRandom.current().nextLong() : old.mark();
        stack.set(ModComponents.HEAT, new Heat(level.getGameTime() + ticks, mark));
        return true;
    }

    /** Takes away this many ticks of heat. Returns true if that made the item cold. */
    public static boolean coolBy(ItemStack stack, Level level, int ticks) {
        Heat heat = stack.get(ModComponents.HEAT);
        if (heat == null) {
            return false;
        }
        if (heat.coolsAt() - ticks <= level.getGameTime()) {
            quench(stack);
            return true;
        }
        stack.set(ModComponents.HEAT, new Heat(heat.coolsAt() - ticks, heat.mark()));
        return false;
    }

    /** Makes the item cold. */
    public static void quench(ItemStack stack) {
        stack.remove(ModComponents.HEAT);
    }

    /**
     * The real item behind this weapon, where it is now, so that changes to it last. It may have moved since it hit: into another
     * slot, or from the ground into the player's hand, and the game makes a new stack each time. Null if the player no longer has
     * it.
     */
    public static @Nullable ItemStack original(Weapon weapon) {
        return weapon.projectile() instanceof ThrownTrident trident && !trident.isRemoved() ? trident.getWeaponItem()
                : findOriginal(weapon.player(), weapon.stack());
    }

    /**
     * Finds the stack that {@code copy} was copied from while it was hot, in the player's inventory or on their mouse
     * pointer. Returns null if the player no longer has it.
     */
    @Nullable
    public static ItemStack findOriginal(Player player, ItemStack copy) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isSame(stack, copy)) {
                return stack;
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        return isSame(carried, copy) ? carried : null;
    }

    private static boolean isSame(ItemStack stack, ItemStack copy) {
        Heat heat = stack.get(ModComponents.HEAT);
        Heat wanted = copy.get(ModComponents.HEAT);
        return heat != null && wanted != null && heat.mark() == wanted.mark() && stack.is(copy.getItem());
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, Spellbeasts.id(path));
    }

    private BeastItems() {
    }
}
