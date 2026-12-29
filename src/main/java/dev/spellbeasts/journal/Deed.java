package dev.spellbeasts.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.Optional;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Something a player can do in this mod that an advancement can ask for, with the trigger {@code spellbeasts:deed}:
 * {@code {"deed": "trick_solved", "at_least": 8}}.
 */
public enum Deed implements StringRepresentable {
    /** The first page of the journal was written. */
    JOURNAL_BEGUN("journal_begun"),
    /** Stepped on a beast's print. */
    TRACKED("tracked"),
    /** Heated an item. */
    HEATED("heated"),
    /** Hit a beast that is weak enough for a chained book. */
    WEAKENED("weakened"),
    /** Killed a beast cold. */
    POWER_LOST("power_lost"),
    /** Took a beast into any item. */
    BOUND("bound"),
    /** Took a beast into a tool, a shield, a rod or armour. */
    BOUND_IN_GEAR("bound_in_gear"),
    /** Has two beasts in one item that make a pair. */
    PAIRED("paired"),
    /** Raised a beast with essence. */
    FED("fed"),
    /** Saw a trick work. Counts the beasts whose trick is known. */
    TRICK_SOLVED("trick_solved"),
    /** Took back a beast that had broken out of the player's gear. */
    WON_BACK("won_back"),
    /** Caught a beast in a chained book. */
    CHAINED("chained"),
    /** Went into the Bookwild. */
    BOOKWILD_ENTERED("bookwild_entered"),
    /** Fought a Keymaster until he fell. */
    KEYMASTER_BEATEN("keymaster_beaten"),
    /** Was in the arena when an Elder fell. */
    ELDER_BEATEN("elder_beaten"),
    /** Improved a kind of block with a hammer. */
    HAMMER_USED("hammer_used"),
    /** Has taken every beast there is. */
    ALL_TAKEN("all_taken");

    private static final Trigger TRIGGER = new Trigger();
    private final String name;

    Deed(String name) {
        this.name = name;
    }

    static void register() {
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, Spellbeasts.id("deed"), TRIGGER);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public void done(ServerPlayer player) {
        done(player, 1);
    }

    /** @param count how often, for deeds that count */
    void done(ServerPlayer player, int count) {
        TRIGGER.trigger(player, this, count);
    }

    /** The one trigger behind all advancements of this mod. */
    private static final class Trigger extends SimpleCriterionTrigger<Condition> {
        @Override
        public Codec<Condition> codec() {
            return Condition.CODEC;
        }

        private void trigger(ServerPlayer player, Deed deed, int count) {
            trigger(player, condition -> condition.deed == deed && count >= condition.atLeast);
        }
    }

    /** What an advancement asks for. */
    private record Condition(Optional<Holder<LootItemCondition>> player, Deed deed, int atLeast)
            implements SimpleCriterionTrigger.SimpleInstance {
        private static final Codec<Condition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Condition::player),
                StringRepresentable.fromEnum(Deed::values).fieldOf("deed").forGetter(Condition::deed),
                Codec.INT.optionalFieldOf("at_least", 1).forGetter(Condition::atLeast)
        ).apply(instance, Condition::new));
    }
}
