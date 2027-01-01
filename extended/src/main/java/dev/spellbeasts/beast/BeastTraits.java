package dev.spellbeasts.beast;

import dev.spellbeasts.curse.DeathCurse;
import dev.spellbeasts.power.BeastPower;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * What Extended knows about a beast on top of its {@link BeastType}. Make one with {@link #add}.
 *
 * @param power       what it does in an item
 * @param noticeRange how close a player may come before it attacks unprovoked, in blocks; 0 means never
 * @param spawns      when it can appear by itself, or null if only something else brings it (curses, lairs, commands)
 * @param underground whether it appears in caves instead of on the surface. Without it, the ice caves are still open to a
 *                    beast that has them among its biomes
 * @param swims       whether it appears on open water too, and not only on land
 * @param curse       a curse refuses to help from a book
 * @param onlyInBookwild whether it is one of the curse beasts that belong to the Bookwild: it has no power that anyone could catch,
 *                    and never comes in a cursed night
 * @param inBookwildCaves whether it roams the caves of the Bookwild, whatever land is above. The lands it roams are its biomes
 * @param bait        what it comes to eat when a player throws it on the ground, or null if nothing tempts it
 * @param sleeps      whether one that came by night sleeps from sunrise until it leaves
 */
public record BeastTraits(BeastPower power, int noticeRange, @Nullable SpawnRule spawns, boolean underground, boolean swims,
                          boolean curse, boolean onlyInBookwild, boolean inBookwildCaves, @Nullable Item bait, boolean sleeps) {
    private static final BeastTraits NONE = new Builder().build();
    private static final Map<BeastType<?>, BeastTraits> ALL = new HashMap<>();

    /** Of a beast that nobody has described here: it has no power, and only comes from its lair. */
    public static BeastTraits of(BeastType<?> type) {
        return ALL.getOrDefault(type, NONE);
    }

    public static void add(BeastType<?> type, Consumer<Builder> traits) {
        Builder builder = new Builder();
        traits.accept(builder);
        ALL.put(type, builder.build());
        if (builder.curse) {
            // Beating one of the curse beasts lifts what another did.
            DeathCurse.KIN.add(type.id());
        }
    }

    /** Everything without a comment is explained at {@link BeastTraits}. */
    public static final class Builder {
        private BeastPower power = new BeastPower();
        private int noticeRange = 24;
        private @Nullable SpawnRule spawns;
        private boolean underground;
        private boolean swims;
        private boolean curse;
        private boolean onlyInBookwild;
        private boolean inBookwildCaves;
        private @Nullable Item bait;
        private boolean sleeps;

        public Builder power(BeastPower power) {
            this.power = power;
            return this;
        }

        public Builder noticesWithin(int blocks) {
            noticeRange = blocks;
            return this;
        }

        public Builder spawns(SpawnRule rule) {
            spawns = rule;
            return this;
        }

        public Builder underground() {
            underground = true;
            return this;
        }

        public Builder swims() {
            swims = true;
            return this;
        }

        public Builder curse() {
            curse = true;
            return this;
        }

        public Builder onlyInBookwild() {
            onlyInBookwild = true;
            return this;
        }

        public Builder inBookwildCaves() {
            inBookwildCaves = true;
            return this;
        }

        /** Its renderer then needs an animation for eating. */
        public Builder bait(Item bait) {
            this.bait = bait;
            return this;
        }

        /** Its renderer then needs an animation for sleeping. */
        public Builder sleepsAtSunrise() {
            sleeps = true;
            return this;
        }

        private BeastTraits build() {
            return new BeastTraits(power, noticeRange, spawns, underground, swims, curse, onlyInBookwild, inBookwildCaves, bait, sleeps);
        }
    }
}
