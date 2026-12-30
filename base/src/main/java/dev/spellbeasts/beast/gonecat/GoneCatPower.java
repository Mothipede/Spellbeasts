package dev.spellbeasts.beast.gonecat;

import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.Hit;
import dev.spellbeasts.power.Hurt;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.util.ByLevel;
import net.minecraft.tags.DamageTypeTags;

/** Hides a player who stands still, see {@link Hiding}. In return, one who moves is hurt more. */
final class GoneCatPower extends BeastPower {
    /** How long one has to stand still, in seconds. */
    static final ByLevel WAIT = new ByLevel(3, 2.5F, 2, 1.75F, 1.5F, 1, 0.5F);
    private static final ByLevel AMBUSH = new ByLevel(2, 3, 4, 5, 6, 7.5F, 10);
    private static final ByLevel SOFT_LANDING = new ByLevel(0.3F, 0.4F, 0.5F, 0.6F, 0.75F, 0.9F, 1);
    private static final float HURT_MORE = 1.2F;

    @Override
    public void wornTick(PowerUse use) {
        Hiding.of(use.player()).keep(use.world().getGameTime(), use.level());
    }

    @Override
    public void onHit(PowerUse use, Hit hit) {
        ambush(use, hit);
    }

    @Override
    public void onProjectileHit(PowerUse use, Hit hit) {
        ambush(use, hit);
    }

    private static void ambush(PowerUse use, Hit hit) {
        if (Hiding.of(use.player()).useAmbush(use.world().getGameTime())) {
            hit.add(use.at(AMBUSH));
        }
    }

    @Override
    public void onHurt(PowerUse use, Hurt hurt) {
        if (hurt.source().is(DamageTypeTags.IS_FALL)) {
            hurt.multiply(1 - use.at(SOFT_LANDING));
        }
    }

    @Override
    public void carriedHurt(PowerUse use, Hurt hurt) {
        // Whoever falls is always moving, which would make the armour's number wrong.
        if (!hurt.source().is(DamageTypeTags.IS_FALL) && Hiding.of(use.player()).isMoving(use.world().getGameTime())) {
            hurt.multiply(HURT_MORE);
        }
    }

    @Override
    protected Object[] giftNumbers(int level) {
        return new Object[] {WAIT.text(level)};
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE, RANGED -> new Object[] {AMBUSH.text(level)};
            case ARMOUR -> new Object[] {Math.round(SOFT_LANDING.at(level) * 100)};
            case TOOLS, GUARD -> new Object[0];
        };
    }
}
