package dev.spellbeasts.power;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import org.jspecify.annotations.Nullable;

/** One hit by a player with a weapon that holds beasts, before armour. All beasts in the weapon share it. */
public final class Hit {
    /** Beasts add at most this much to one hit. */
    private static final float MOST_EXTRA = 20;

    private final LivingEntity target;
    private final DamageSource source;
    private final float damage;
    private final float charge;
    private final boolean critical;
    private float extra;
    private boolean cancelled;
    private final List<Runnable> afterwards = new ArrayList<>();

    Hit(LivingEntity target, DamageSource source, float damage, float charge, boolean critical) {
        this.target = target;
        this.source = source;
        this.damage = damage;
        this.charge = charge;
        this.critical = critical;
    }

    public LivingEntity target() {
        return target;
    }

    public DamageSource source() {
        return source;
    }

    /** What the weapon does by itself, with enchantments, before armour. */
    public float damage() {
        return damage;
    }

    /** How far the attack was charged, 0 to 1. Always 1 for projectiles. */
    public float charge() {
        return charge;
    }

    /** A falling blow, or an arrow shot at full draw. */
    public boolean critical() {
        return critical;
    }

    /** The arrow or trident that hit, or null for a blow. */
    public @Nullable Projectile projectile() {
        return source.getDirectEntity() instanceof Projectile projectile ? projectile : null;
    }

    /** Adds damage before armour. A blow that wasn't fully charged adds less, as in vanilla. */
    public void add(float amount) {
        extra += amount * charge;
    }

    /** Runs this once the hit has landed. Do everything here that must not happen when a shield stops the hit. */
    public void afterwards(Runnable action) {
        afterwards.add(action);
    }

    /** Stops the hit altogether. */
    public void cancel() {
        cancelled = true;
    }

    boolean isCancelled() {
        return cancelled;
    }

    float extra() {
        return Math.min(extra, MOST_EXTRA);
    }

    List<Runnable> afterwards() {
        return afterwards;
    }
}
