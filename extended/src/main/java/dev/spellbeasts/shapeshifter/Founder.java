package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.journal.Deed;
import dev.spellbeasts.runesilver.LastLevel;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The boss of the bosses, in the middle of the colosseum: the first of the shapeshifters, and no archivist. It turns into the
 * six spell bosses, one after another in the order of {@link Lands}, and each time the island of those lands is tied to the health
 * of the shape. After the last one it fights as itself.
 *
 * <p>Its own attacks: cuts that fly out like a fan, a sweep all round it, stones that fall where its enemy goes, and waves of the
 * floor. Whoever keeps away finds it right in front of them.
 */
public final class Founder extends Shapeshifter {
    // The times belong to the movements in art/models/extended/founder.model.
    static final Attack CUTS = new Attack("cuts", 16, 2, 16, 18, 14);
    static final Attack SWEEP = new Attack("sweep", 20, 14, 18, 7, 16);
    static final Attack RAIN = new Attack("rain", 50, 20, 0, 24, 14);
    static final Attack SLAM = new Attack("slam", 30, 14, 16, 16, 16);

    // How hard the fight is: 5 on the ladder of docs/FIGHTS.md for somebody in the best gear, and far too much in diamond.
    /** The health of the spell bosses it turns into, compared with wild ones. */
    private static final float SHAPE_HEALTH = 1;
    /** How hard everything hits, its own attacks too. */
    private static final float DAMAGE = 2.6F;

    /** How far from the middle of the arena it and its shapes may go, in blocks. */
    static final int STAYS_WITHIN = 36;
    private static final int CUT_FLIES = 14;
    private static final int STONE_EVERY = 8;
    private static final int STONE_FALLS = 22;
    private static final float STONE_RADIUS = 2.4F;
    private static final int WAVE_EVERY = 12;
    private static final double STEPS_FROM = 10;
    private static final int STEP_PAUSE = 100;

    /** Ticks for which it stands there before each shape, and the rune on its robe turns into that of the lands that the boss is from. */
    public static final int CHANGES_FOR = 70;
    /** Client: ticks until it has come together again after a boss. */
    public static final int COMES_BACK_FOR = 12;
    /** What breaks off it is white like its robe. */
    private static final int SCRAPS = 0xEAE4D9;

    private int steppedAt;
    /** Client: for how long it has been changing. */
    private int changing;
    /** Client: for how long it has been there again after the last boss. Whoever has just come sees it whole. */
    private int backFor = COMES_BACK_FOR;

    Founder(EntityType<? extends Founder> type, Level level) {
        super(type, level);
    }

    // Its shapes

    @Override
    protected List<BeastType<?>> chooseShapes() {
        return Arrays.stream(Lands.values()).<BeastType<?>>map(Lands::spellBoss).toList();
    }

    @Override
    public float shapeHealth() {
        return SHAPE_HEALTH;
    }

    @Override
    public float shapeDamage() {
        return DAMAGE;
    }

    @Override
    protected int changesFor() {
        return CHANGES_FOR;
    }

    @Override
    protected boolean isSeenChanging() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            changing = state() == State.CHANGING ? changing + 1 : 0;
            backFor = isInvisible() ? 0 : Math.min(backFor + 1, COMES_BACK_FOR);
        }
    }

    /** Client: for how many ticks it has been changing into the next boss, or 0. */
    public int changing() {
        return changing;
    }

    /** Client: for how many ticks it has been back, at most {@link #COMES_BACK_FOR}. */
    public int backFor() {
        return backFor;
    }

    /** Whether it fights as itself, after the last boss. */
    boolean isItself() {
        return state() == State.ITSELF;
    }

    @Override
    protected boolean isRareShape(int number) {
        return false;
    }

    /** The spell bosses that it turns into have auras of their own. */
    @Override
    public float auraWidth() {
        return isInvisible() ? 0 : getBbWidth();
    }

    @Override
    protected void glitter(ServerLevel level, int count) {
        level.sendParticles(new DustParticleOptions(SCRAPS, 1.2F), getX(), getY() + 1.6, getZ(), count, 0.6, 0.9, 0.6, 0);
    }

    @Override
    protected double wakesWithin() {
        return ColosseumModule.WAKING_DISTANCE;
    }

    /** All of the colosseum, up to where one arrives. */
    @Override
    protected double fightsWithin() {
        return 100;
    }

    @Override
    protected double shapesStayWithin() {
        return STAYS_WITHIN;
    }

    /** The shapes have a bar of their own. */
    @Override
    protected boolean showsBarWhileShaped() {
        return false;
    }

    /** In the fight its lands are those of its shape, which gives it their colour. While it waits, those of the first one. */
    @Override
    protected void lookAround(ServerLevel level) {
        setLands(Lands.values()[0]);
    }

    private Lands island() {
        return Lands.values()[Math.min(beaten(), Lands.values().length - 1)];
    }

    @Override
    protected void onShapeHealth(ServerLevel level, BeastEntity shape, float left) {
        // A beaten shape has been counted already.
        Lands island = left > 0 ? island() : Lands.values()[Math.max(0, beaten() - 1)];
        FounderFight.setIsland(level, island, left);
    }

    @Override
    protected void afterShape(ServerLevel level) {
        if (beaten() < Lands.values().length) {
            setLands(island());
            change(level);
        } else {
            // As itself, in the middle, and for everyone to see.
            enter(State.ITSELF);
            setTarget(level.getNearestPlayer(this, fightsWithin()));
            Burst.show(this, position(), 5);
            wave(position(), 0, 180, 14, 20, SLAM).hits(null).appear();
            playSound(ShapeshifterModule.WAKES, 4, 0.8F);
        }
    }

    @Override
    protected void onReset(ServerLevel level) {
        FounderFight.prepare(level);
    }

    /** What it turns into stays a surprise, so the bestiary isn't told. */
    @Override
    protected void onNewShape(BeastType<?> shape, List<ServerPlayer> fighters) {
    }

    @Override
    protected void onWin(ServerLevel level, List<ServerPlayer> winners) {
        winners.forEach(LastLevel::give);
        winners.forEach(Deed.FOUNDER_BEATEN::done);
        FounderFight.won(level);
    }

    // Itself

    @Override
    protected float damageOf(Attack attack) {
        return super.damageOf(attack) * DAMAGE;
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance > STEPS_FROM && tickCount - steppedAt > STEP_PAUSE) {
            stepTo(target);
            return CUTS;
        }
        return choose()
                .add(distance < SWEEP.reach(), SWEEP, isCrowded() ? 10 : 5)
                .add(distance < CUTS.reach(), CUTS, 5)
                .add(distance < SLAM.reach() - 3, SLAM, 4)
                .add(hasRested(RAIN, 200), RAIN, 4)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 8 : 18;
    }

    /** Gone, and there again five blocks in front of its enemy. */
    private void stepTo(LivingEntity target) {
        steppedAt = tickCount;
        Vec3 from = position();
        Vec3 away = from.subtract(target.position()).multiply(1, 0, 1).normalize();
        Vec3 to = floor(target.position().add(away.scale(5)));
        Burst.show(this, from, 2);
        teleportTo(to.x, to.y, to.z);
        setDeltaMovement(Vec3.ZERO);
        Burst.show(this, to, 2);
        playSound(ShapeshifterModule.CUT, 2, 0.6F);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        int since = tick - attack.windUp();
        if (tick == 0) {
            playSound(ShapeshifterModule.VOICE, 2, attack == SLAM ? 0.7F : 1);
        }
        if (attack == CUTS && since == 0) {
            playSound(ShapeshifterModule.CUT, 2, 1);
            int side = isWeak() ? 3 : 2;
            for (int i = -side; i <= side; i++) {
                Show.of(this, Show.Kind.SLASH, position().add(0, 0.6, 0), yawOf(aim()) + i * 24, CUT_FLIES).size(CUTS.reach()).wide(1.4)
                        .hits(victim -> strike(victim, CUTS)).appear();
            }
        } else if (attack == SWEEP) {
            if (since == 0) {
                playSound(ShapeshifterModule.SWEEP, 2, 1);
            }
            if (attack.isActive(tick)) {
                strikeInFront(SWEEP, 200);
            }
            if (since == attack.active()) {
                wave(position(), yawOf(aim()), 70, 12, 14, SWEEP).appear();
            }
        } else if (attack == RAIN && tick >= 10 && tick % STONE_EVERY == 2 && tick < attack.length() - 6 && getTarget() != null) {
            stone(level, floor(tick % (3 * STONE_EVERY) == 2 ? ahead(getTarget(), STONE_FALLS * 0.7) : getTarget().position()));
        } else if (attack == SLAM && since >= 0 && since % WAVE_EVERY == 0) {
            playSound(ShapeshifterModule.CRASH, 3, 1);
            wave(position(), 0, 180, SLAM.reach(), 20, SLAM).appear();
            for (int i = 0; i < 10; i++) {
                Vec3 out = Vec3.directionFromRotation(0, i * 36);
                spike(position().add(out.scale(2.4)), yawOf(out), 2.2, 24);
            }
        }
    }

    private void stone(ServerLevel level, Vec3 at) {
        GroundMark.place(this, null, GroundMark.Style.GOLD, at, STONE_RADIUS, STONE_FALLS);
        Show.of(this, Show.Kind.FALL, at, 0, STONE_FALLS).size(2.2).block(ground(at)).from(above(at, new Vec3(3, 16, 3))).appear();
        later(STONE_FALLS, () -> {
            level.playSound(null, net.minecraft.core.BlockPos.containing(at), ShapeshifterModule.CRASH, getSoundSource(), 2, 1.2F);
            nextStrike();
            strikeAround(at, STONE_RADIUS, RAIN);
            wave(at, 0, 180, STONE_RADIUS + 1, 6, RAIN).hits(null).appear();
        });
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SWEEP || attack == SLAM) {
            toss(victim, victim.position().subtract(position()), 0.9);
        }
    }
}
