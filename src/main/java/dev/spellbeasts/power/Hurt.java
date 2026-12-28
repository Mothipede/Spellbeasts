package dev.spellbeasts.power;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** A player with beasts in the armour is about to be hurt. Before the vanilla armour. */
public final class Hurt {
    private final DamageSource source;
    private float amount;

    Hurt(DamageSource source, float amount) {
        this.source = source;
        this.amount = amount;
    }

    public DamageSource source() {
        return source;
    }

    /** The creature that hit the player by hand, or null. */
    public @Nullable LivingEntity meleeAttacker() {
        return source.isDirect() && source.getEntity() instanceof LivingEntity attacker ? attacker : null;
    }

    public float amount() {
        return amount;
    }

    /** Changes the damage: 0.8 takes a fifth away, 0 stops it. */
    public void multiply(float factor) {
        amount *= factor;
    }
}
