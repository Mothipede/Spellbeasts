package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.DifficultyScale;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

/**
 * What a cursed player suffers from until the curse is lifted, each after one of the curse beasts. They are effects of the
 * game, so a player sees them in the inventory like any other.
 */
public final class Affliction {
    private static final Map<String, Affliction> ALL = new LinkedHashMap<>();
    /** What a beast leaves, by the path of its id, if that isn't the one named after it. */
    private static final Map<String, Affliction> LEFT_BY = new HashMap<>();
    static final Codec<Affliction> CODEC = Codec.STRING.comapFlatMap(
            name -> ALL.containsKey(name) ? DataResult.success(ALL.get(name)) : DataResult.error(() -> "Unknown affliction " + name),
            Affliction::name);

    /** Something hangs on to them: slower. */
    public static final Affliction CLINGER = new Affliction("clinger", 0xB7A3A0, (effect, id) ->
            effect.addAttributeModifier(Attributes.MOVEMENT_SPEED, id, -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Something drinks from them: two hearts fewer. */
    public static final Affliction GONE_CAT = new Affliction("gone_cat", 0x5F6B7A, (effect, id) ->
            effect.addAttributeModifier(Attributes.MAX_HEALTH, id, -4, AttributeModifier.Operation.ADD_VALUE));
    /** Something eats with them: hungry twice as fast, see {@link DeathCurse#exhaustion}. */
    public static final Affliction GLUTTON_HOUND = new Affliction("glutton_hound", 0xC4574E, (effect, id) -> { });

    /** What a beast without an affliction of its own may leave. */
    static final List<Affliction> LEFT_BY_ANY = List.of(CLINGER, GONE_CAT, GLUTTON_HOUND);

    private final String name;
    private final Holder<MobEffect> effect;

    /** @param change gives the effect what it changes about whoever has it, under this id */
    private Affliction(String name, int color, BiConsumer<MobEffect, Identifier> change) {
        this.name = name;
        Identifier id = Spellbeasts.id("curse_of_the_" + name);
        MobEffect made = new CurseEffect(color);
        change.accept(made, id);
        effect = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, id, made);
        ALL.put(name, this);
    }

    /**
     * Makes one for a beast of a mod built on this one. No other beast leaves it. It needs the text
     * {@code effect.spellbeasts.curse_of_the_<name>} and an icon.
     *
     * @param change gives the effect what it changes about whoever has it, under this id
     */
    public static Affliction leftOnlyBy(Identifier beast, int color, BiConsumer<MobEffect, Identifier> change) {
        return leftOnlyBy(beast, beast.getPath(), color, change);
    }

    /** As above, but under a name of its own, because there is one named after the beast already. */
    public static Affliction leftOnlyBy(Identifier beast, String name, int color, BiConsumer<MobEffect, Identifier> change) {
        Affliction made = new Affliction(name, color, change);
        made.alsoLeftBy(beast);
        return made;
    }

    /** From now on this beast leaves this one, and not the one named after it. */
    public void alsoLeftBy(Identifier beast) {
        LEFT_BY.put(beast.getPath(), this);
    }

    /** The one that this beast leaves, or null if it has none of its own. */
    public static @Nullable Affliction of(Identifier beast) {
        return LEFT_BY.getOrDefault(beast.getPath(), ALL.get(beast.getPath()));
    }

    public Holder<MobEffect> effect() {
        return effect;
    }

    /**
     * Gives the player the effect if they don't have it for this long, and all of it: milk leaves the effect alone, but not what it changes.
     * One that lasts until they win is weaker on the easier difficulties, also when the difficulty changes later. One that runs out
     * is shorter there instead, see {@link DeathCurse#prolong}.
     *
     * @param ticks how long it still lasts, or {@link MobEffectInstance#INFINITE_DURATION}
     */
    void keepOn(ServerPlayer player, int ticks) {
        MobEffectInstance now = player.getEffect(effect);
        // The game keeps the longer of the two, so this never cuts it short.
        if (now == null || !now.isInfiniteDuration() && (ticks == MobEffectInstance.INFINITE_DURATION || ticks > now.getDuration())) {
            player.addEffect(new MobEffectInstance(effect, ticks, 0, false, false, true));
        }
        float strength = ticks == MobEffectInstance.INFINITE_DURATION ? DifficultyScale.ofLasting(player.level().getDifficulty()) : 1;
        effect.value().createModifiers(0, (attribute, onHard) -> {
            AttributeInstance changed = player.getAttribute(attribute);
            AttributeModifier modifier = weakened(onHard, strength);
            if (changed != null && !modifier.equals(changed.getModifier(modifier.id()))) {
                changed.addOrReplacePermanentModifier(modifier);
            }
        });
    }

    private static AttributeModifier weakened(AttributeModifier modifier, float strength) {
        double amount = modifier.amount() * strength;
        // Hearts come in halves.
        return new AttributeModifier(modifier.id(), modifier.operation() == AttributeModifier.Operation.ADD_VALUE ? Math.round(amount) : amount,
                modifier.operation());
    }

    /** The word in the ids of its effect and its texts. Mostly the same as in the id of the beast. */
    public String name() {
        return name;
    }

    /** Only because the game lets nobody else make one. */
    private static final class CurseEffect extends MobEffect {
        private CurseEffect(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }
}
