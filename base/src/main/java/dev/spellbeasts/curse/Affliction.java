package dev.spellbeasts.curse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.spellbeasts.Spellbeasts;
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
    static final Codec<Affliction> CODEC = Codec.STRING.comapFlatMap(
            name -> ALL.containsKey(name) ? DataResult.success(ALL.get(name)) : DataResult.error(() -> "Unknown affliction " + name),
            Affliction::name);

    /** Something hangs on to them: slower. */
    public static final Affliction CLINGER = new Affliction("clinger", 0xB7A3A0, (effect, id) ->
            effect.addAttributeModifier(Attributes.MOVEMENT_SPEED, id, -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** A cat has nine lives, and this one took some of theirs: two hearts fewer. */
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
     * Makes one for a beast of a mod built on this one. No other beast leaves it. It needs the texts
     * {@code effect.spellbeasts.curse_of_the_<name>} and {@code spellbeasts.death_curse.<name>}, and an icon.
     *
     * @param change gives the effect what it changes about whoever has it, under this id
     */
    public static Affliction leftOnlyBy(Identifier beast, int color, BiConsumer<MobEffect, Identifier> change) {
        return new Affliction(beast.getPath(), color, change);
    }

    /** The one that is named after this beast, or null. */
    static @Nullable Affliction of(Identifier beast) {
        return ALL.get(beast.getPath());
    }

    public Holder<MobEffect> effect() {
        return effect;
    }

    /**
     * Gives the player the effect if they don't have it for this long, and all of it: milk leaves the effect alone, but not what it changes.
     *
     * @param ticks how long it still lasts, or {@link MobEffectInstance#INFINITE_DURATION}
     */
    void keepOn(ServerPlayer player, int ticks) {
        MobEffectInstance now = player.getEffect(effect);
        // The game keeps the longer of the two, so this never cuts it short.
        if (now == null || !now.isInfiniteDuration() && (ticks == MobEffectInstance.INFINITE_DURATION || ticks > now.getDuration())) {
            player.addEffect(new MobEffectInstance(effect, ticks, 0, false, false, true));
        }
        effect.value().createModifiers(0, (attribute, modifier) -> {
            AttributeInstance changed = player.getAttribute(attribute);
            if (changed != null && !changed.hasModifier(modifier.id())) {
                changed.addPermanentModifier(modifier);
            }
        });
    }

    /** The same word as in the id of the beast. */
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
