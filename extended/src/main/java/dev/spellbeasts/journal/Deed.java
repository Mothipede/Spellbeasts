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
 * {@code {"deed": "tracked"}}.
 */
public enum Deed implements StringRepresentable {
    /** Stepped on a beast's print. */
    TRACKED("tracked"),
    /** Went into the Bookwild. */
    BOOKWILD_ENTERED("bookwild_entered"),
    /** Was in the fight when The Founder was beaten. */
    FOUNDER_BEATEN("founder_beaten");

    private static final Trigger TRIGGER = new Trigger();
    private final String name;

    Deed(String name) {
        this.name = name;
    }

    public static void register() {
        Registry.register(BuiltInRegistries.TRIGGER_TYPES, Spellbeasts.id("deed"), TRIGGER);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public void done(ServerPlayer player) {
        TRIGGER.trigger(player, this);
    }

    /** The one trigger behind all advancements of this mod. */
    private static final class Trigger extends SimpleCriterionTrigger<Condition> {
        @Override
        public Codec<Condition> codec() {
            return Condition.CODEC;
        }

        private void trigger(ServerPlayer player, Deed deed) {
            trigger(player, condition -> condition.deed == deed);
        }
    }

    /** What an advancement asks for. */
    private record Condition(Optional<Holder<LootItemCondition>> player, Deed deed) implements SimpleCriterionTrigger.SimpleInstance {
        private static final Codec<Condition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Condition::player),
                StringRepresentable.fromEnum(Deed::values).fieldOf("deed").forGetter(Condition::deed)
        ).apply(instance, Condition::new));
    }
}
