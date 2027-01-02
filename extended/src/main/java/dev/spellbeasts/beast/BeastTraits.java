package dev.spellbeasts.beast;

import dev.spellbeasts.curse.DeathCurse;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * What Extended knows about a beast on top of its {@link BeastType}. Make one with {@link #add}.
 *
 * @param noticeRange how close a player may come before it attacks unprovoked, in blocks; 0 means never
 * @param spawns      when it can appear by itself, or null if only something else brings it (lairs, a cursed night, commands)
 * @param swims       whether it appears on open water too, and not only on land
 * @param curse       whether it is a curse beast, which curses players
 * @param inBookwildCaves whether it roams the caves of the Bookwild, whatever land is above. The lands it roams are its biomes
 * @param sleeps      whether the owner of a lair sleeps in the morning
 */
public record BeastTraits(int noticeRange, @Nullable SpawnRule spawns, boolean swims,
                          boolean curse, boolean inBookwildCaves, boolean sleeps) {
    private static final BeastTraits NONE = new Builder().build();
    private static final Map<BeastType<?>, BeastTraits> ALL = new HashMap<>();

    /** Of a beast that nobody has described here: it only comes from its lair. */
    public static BeastTraits of(BeastType<?> type) {
        return ALL.getOrDefault(type, NONE);
    }

    public static void add(BeastType<?> type, Consumer<Builder> traits) {
        Builder builder = new Builder();
        traits.accept(builder);
        ALL.put(type, builder.build());
        if (builder.curse) {
            DeathCurse.KIN.add(type.id());
        }
    }

    /** Everything without a comment is explained at {@link BeastTraits}. */
    public static final class Builder {
        private int noticeRange = 24;
        private @Nullable SpawnRule spawns;
        private boolean swims;
        private boolean curse;
        private boolean inBookwildCaves;
        private boolean sleeps;

        public Builder noticesWithin(int blocks) {
            noticeRange = blocks;
            return this;
        }

        public Builder spawns(SpawnRule rule) {
            spawns = rule;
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

        public Builder inBookwildCaves() {
            inBookwildCaves = true;
            return this;
        }

        /** Its renderer then needs an animation for sleeping. */
        public Builder sleepsInTheMorning() {
            sleeps = true;
            return this;
        }

        private BeastTraits build() {
            return new BeastTraits(noticeRange, spawns, swims, curse, inBookwildCaves, sleeps);
        }
    }
}
