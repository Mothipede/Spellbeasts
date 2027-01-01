package dev.spellbeasts.beast;

import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.util.Daytime;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.jspecify.annotations.Nullable;

/**
 * What Extended adds to every beast: it can sleep, and a Shifter can turn into it.
 */
public final class ExtendedBeast extends BeastExtra {
    private final SleepGoal sleepGoal;

    /** The Shifter that has turned into it, or null. */
    private @Nullable Shapeshifter shapeOf;

    public ExtendedBeast(BeastEntity beast) {
        super(beast);
        sleepGoal = new SleepGoal(beast, this);
    }

    public static ExtendedBeast of(BeastEntity beast) {
        return (ExtendedBeast) beast.extra();
    }

    private BeastTraits traits() {
        return BeastTraits.of(beast.beastType());
    }

    // Life in the wild

    @Override
    protected void addGoals(GoalSelector goals) {
        goals.addGoal(3, sleepGoal);
    }

    /** Some only want to be left alone in the wild. */
    @Override
    protected int noticeRange() {
        return traits().noticeRange();
    }

    @Override
    public boolean keepsToLair() {
        return beast.hasHome();
    }

    /** Some learn an attack only at a higher level. */
    @Override
    public boolean knowsEverything() {
        return false;
    }

    // Sleeping

    @Override
    protected void disturb() {
        sleepGoal.disturb();
    }

    /** Every morning at home, so that whoever comes early gets a first blow. */
    boolean isTimeToSleep() {
        return traits().sleeps() && beast.hasHome() && beast.onGround() && beast.isWithinHome()
                && beast.level() instanceof ServerLevel level && Daytime.hasDays(level) && Daytime.isBetween(level, 23000, 6100);
    }

    // The end

    @Override
    protected boolean onDying() {
        if (shapeOf != null) {
            shapeOf.onShapeBeaten(beast);
            vanish();
            return true;
        }
        return false;
    }

    // Here only for a while

    /**
     * Makes this one of the shapes of a Shifter. It exists only for that fight, and leaves nothing. Called before it gets its
     * level.
     */
    public void standFor(Shapeshifter shapeshifter) {
        shapeOf = shapeshifter;
    }

    /** A shape isn't a beast of its own, so beating it gives nothing. */
    @Override
    protected boolean isBorrowed() {
        return shapeOf != null;
    }

    /** A shape fights like the boss it stands for. */
    @Override
    protected boolean isBoss() {
        return shapeOf != null;
    }

    @Override
    protected float maxHealthAt(int beastLevel, float usual) {
        return shapeOf != null ? usual * shapeOf.shapeHealth() : usual;
    }

    /** Whoever hits a shape is in the fight with the shapeshifter. */
    @Override
    protected float damageBy(DamageSource source, float damage) {
        if (shapeOf != null && source.getEntity() instanceof ServerPlayer player) {
            shapeOf.bar().hitBy(player);
        }
        return super.damageBy(source, damage);
    }

    @Override
    protected float damageOf(float usual) {
        return shapeOf != null ? usual * shapeOf.shapeDamage() : usual;
    }

    private void vanish() {
        ((ServerLevel) beast.level()).sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
        beast.discard();
    }
}
