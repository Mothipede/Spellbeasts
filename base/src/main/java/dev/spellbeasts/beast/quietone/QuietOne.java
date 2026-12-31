package dev.spellbeasts.beast.quietone;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.util.WarningParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Quiet One, the spell boss of the caves: the first of the Hushmoths. The dark behind it is full of eyes, and one after another
 * shoots. Whoever doesn't look at it when it hangs behind them, with their own heart in their ears, gets kissed. Caught out at that, it falls to the ground.
 */
public final class QuietOne extends SpellBoss {
    static final Attack SWOOP = new Attack("swoop", 22, 14, 24, 11, 10);
    static final Attack BEAT = new Attack("beat", 18, 8, 18, 6.5F, 9);
    static final Attack GALE = new Attack("gale", 24, 6, 18, 8, 4);
    static final Attack STARE = new Attack("stare", 32, 64, 16, 0, 7);
    static final Attack KISS = new Attack("kiss", 24, 3, 20, 2.5F, 12);
    /** Falls apart into dust and small moths, and is somewhere else. */
    static final Attack SCATTER = new Attack("scatter", 20, 0, 16, 0, 0);

    /** Wraps itself up and calls moths from all round, which bring it new life until somebody hits it. */
    static final Attack MEND = new Attack("mend", 20, 60, 14, 0, 0);

    static final int CAUGHT_FOR = 80;

    // Swoop
    private static final double SWOOP_SPEED = 0.85;
    private static final float SWOOP_WIDTH = 1.4F;

    /** Between its way and those of its likenesses, in degrees. */
    private static final float APART = 26;

    // Beat
    private static final int CLOUDS = 9;
    private static final double UNDER_ITS_WINGS = 2.6;

    // Gale
    private static final float WHIRLS_APART = 34;
    private static final double WHIRL_GOES = 12;
    private static final int WHIRL_FOR = 34;
    private static final int LIFTED = 14;

    // Stare
    private static final int EYE_COUNT = 9;
    private static final double GREAT_EYE = 7;
    private static final double STARE_REACH = 18;
    /** One eye after another shoots. Each shows this long before where. */
    private static final int SHOOTS_EVERY = 6;
    private static final int AIMS_FOR = 15;
    private static final int BEAM_FOR = 7;
    private static final float BEAM_RADIUS = 1.3F;
    private static final float GREAT_BEAM_RADIUS = 2.4F;
    /** How near the middle of the screen it has to be, as a cosine. */
    private static final double LOOKS = 0.6;
    private static final int DAZED = 60;

    // Kiss
    private static final int FIRST_BEAT = 4;
    private static final int SECOND_BEAT = 13;
    /** From then on it stays where it is, and whoever looks at it has caught it. */
    static final int SETTLES = 12;
    private static final double GLIDES = 0.95;
    private static final double BEHIND = 2.3;
    private static final int KISS_PAUSE = 8 * 20;

    // Mend
    /** Only once it has less than this part of its health, and then it gets this much back if nobody stops it. */
    private static final float MENDS_BELOW = 0.6F;
    private static final float MENDS = 0.25F;
    private static final int MENDS_EVERY = 5;
    private static final int MEND_PAUSE = 25 * 20;
    private static final double MOTHS_FROM = 9;

    private static final int SWARM = 70;
    private static final int SWARM_FLIES = 22;
    private static final double APPEARS_AT = 7;
    private static final double CLOSE = 3.6;

    private final List<FloorLine> lines = new ArrayList<>();
    /** Where the eyes in the dark are, in the order in which they shoot. */
    private final List<Vec3> eyes = new ArrayList<>();
    /** What it does next, once it has come out of the dust. */
    private boolean isToKiss;

    QuietOne(EntityType<? extends QuietOne> entityType, Level level) {
        super(entityType, level);
    }

    /** It doesn't touch the ground. */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean isSeen = hasLineOfSight(target);
        if (isToKiss) {
            isToKiss = false;
            return KISS;
        }
        return choose()
                .add(distance < CLOSE + 1, BEAT, isCrowded() ? 9 : 4)
                .add(isSeen && distance < GALE.reach() - 2, GALE, 2)
                .add(isSeen && distance > 2.5 && distance < SWOOP.reach(), SWOOP, 6)
                .add(isSeen && distance < STARE_REACH - 4, STARE, hasRested(STARE, KISS_PAUSE) ? 4 : 0)
                .add(isSeen && distance < 10 && hasRested(KISS, KISS_PAUSE), KISS, 4)
                .add(getHealth() < getMaxHealth() * MENDS_BELOW && hasRested(MEND, MEND_PAUSE), MEND, distance > CLOSE ? 12 : 5)
                .add(hasRested(SCATTER, KISS_PAUSE), SCATTER, isKeptAway() || isCrowded() || !isSeen ? 9 : 1)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == SCATTER ? 0 : isWeak() ? 12 : attack == BEAT ? 16 : 26;
    }

    @Override
    protected float turnSpeed() {
        return currentAttack() == BEAT || currentAttack() == STARE || currentAttack() == MEND || currentAttack() == SCATTER ? 0 : 14;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP ? AIM_LOCK + distance / SWOOP_SPEED / 2 : AIM_LOCK;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        LivingEntity target = getTarget();
        if (attack == SWOOP) {
            tickSwoop(level, tick);
        } else if (attack == BEAT) {
            if (tick == 0) {
                playSound(QuietOneModule.UNFOLD, 1.5F, 1);
            } else if (tick == BEAT.windUp()) {
                playSound(QuietOneModule.SLAM, 2, 1);
                // The floor rolls away from under it, and small moths burst out over it on all sides.
                wave(position(), 0, 180, BEAT.reach(), 11, BEAT).appear();
                for (int i = 0; i < CLOUDS; i++) {
                    Vec3 out = Vec3.directionFromRotation(0, i * 360F / CLOUDS).scale(BEAT.reach() + 1);
                    Show.of(this, Show.Kind.SWARM, position().add(out), 0, 16).size(12).from(out.scale(-1)).appear();
                }
            }
            if (BEAT.isActive(tick)) {
                strikeAround(position(), UNDER_ITS_WINGS, BEAT);
            }
        } else if (attack == GALE) {
            tickGale(level, tick);
        } else if (attack == STARE) {
            tickStare(level, tick);
        } else if (attack == MEND) {
            tickMend(level, tick);
        } else if (target == null) {
            stopAttack();
        } else if (attack == KISS) {
            tickKiss(level, target, tick);
        } else {
            tickScatter(level, target, tick);
        }
    }

    private void tickSwoop(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.FLAP, 2, 1);
        } else if (tick == SWOOP.windUp() - AIM_LOCK) {
            // It comes with likenesses of itself, and with more of them when it is weak. All of them cut.
            int beside = isWeak() ? 2 : 1;
            for (int i = -beside; i <= beside; i++) {
                Vec3 way = aim().yRot((float) Math.toRadians(-i * APART));
                Vec3 end = wayTo(position(), way, SWOOP.reach());
                lines.add(FloorLine.draw(this, MarkLook.DUST, position(), end, SWOOP_WIDTH, AIM_LOCK + SWOOP.active()));
                if (i != 0) {
                    later(AIM_LOCK, () -> Show.of(this, Show.Kind.ECHO, position(), yawOf(way), SWOOP.active()).size(end.distanceTo(position())).wide(SWOOP_WIDTH)
                            .hits(victim -> strike(victim, SWOOP, strikeSource())).appear());
                }
            }
        } else if (tick == SWOOP.windUp()) {
            playSound(QuietOneModule.SWOOP_SOUND, 2, 1);
        }
        if (SWOOP.isActive(tick)) {
            dash(isEdgeAhead(SWOOP_SPEED, 1, 3) ? 0 : SWOOP_SPEED);
            strikeAround(position(), SWOOP_WIDTH + 0.4, SWOOP);
            level.sendParticles(dust(), getX(), getY() + 0.5, getZ(), 6, 0.7, 0.2, 0.7, 0.02);
        } else if (tick == SWOOP.windUp() + SWOOP.active()) {
            dash(0);
            lines.forEach(FloorLine::discard);
            lines.clear();
        }
    }

    private void tickGale(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.UNFOLD, 2, 1);
        } else if (tick == GALE.windUp()) {
            playSound(QuietOneModule.GALE_SOUND, 2, 1);
        }
        if (tick == GALE.windUp()) {
            for (int i = -1; i <= 1; i++) {
                Show.of(this, Show.Kind.TWISTER, position().add(aim()), yawOf(aim()) + i * WHIRLS_APART, WHIRL_FOR).size(WHIRL_GOES).wide(1.4).block(powder())
                        .hits(victim -> strike(victim, GALE)).appear();
            }
        }
        if (GALE.isActive(tick)) {
            for (int i = 0; i < 14; i++) {
                // Without a count the three offsets are a direction.
                Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * 1.4F);
                WarningParticles.send(level, i % 3 == 0 ? ParticleTypes.CLOUD : dust(), getX(), getY() + 0.4 + random.nextFloat() * 1.6, getZ(), 0, way.x, 0.05, way.z, 0.7);
            }
        }
    }

    /** It wraps itself up, then all its eyes are open, and those in the dark shoot one after another. */
    private void tickStare(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.UNFOLD, 2, 1);
            openEyes();
        } else if (tick == STARE.windUp() - 12) {
            playSound(QuietOneModule.RISE, 2, 1);
        } else if (tick == STARE.windUp()) {
            playSound(QuietOneModule.EYES, 3, 1);
        }
        int next = tick - STARE.windUp() + AIMS_FOR;
        if (next >= 0 && next % SHOOTS_EVERY == 0 && next / SHOOTS_EVERY < eyes.size() && getTarget() != null) {
            shoot(level, eyes.get(next / SHOOTS_EVERY), next / SHOOTS_EVERY == eyes.size() - 1 ? GREAT_BEAM_RADIUS : BEAM_RADIUS);
        }
    }

    /** One eye picks a spot, and its beam comes down there a little later. */
    private void shoot(ServerLevel level, Vec3 eye, float radius) {
        Vec3 at = floor(aimedPlace(STARE, getTarget()));
        GroundMark.place(this, STARE, GroundMark.Style.DUST, at, radius, AIMS_FOR);
        later(AIMS_FOR, () -> {
            // Nothing shoots any more once it has been stopped.
            if (currentAttack() != STARE) {
                return;
            }
            level.playSound(null, BlockPos.containing(at), QuietOneModule.BEAM, getSoundSource(), 2, radius > BEAM_RADIUS ? 0.8F : 1);
            Show.of(this, Show.Kind.BEAM, at, 0, BEAM_FOR).size(1).wide(radius * 0.8).from(eye.subtract(at)).appear();
            level.sendParticles(dust(), at.x, at.y + 0.2, at.z, 24, radius / 2, 0.2, radius / 2, 0.1);
            nextStrike();
            strikeAround(at, radius, STARE);
            wave(at, 0, 180, radius + 1, 5, STARE).hits(null).appear();
        });
    }

    /** The dark behind it opens its eyes as well: smaller ones all round, and a great one in the middle, which shoots last. */
    private void openEyes() {
        eyes.clear();
        Vec3 back = aim().scale(-1);
        for (int i = 0; i < EYE_COUNT; i++) {
            double across = (i + 0.5) / EYE_COUNT * 2 - 1;
            Vec3 at = position().add(back.yRot((float) (across * 1.7)).scale(6)).add(0, 1.8 + 4.5 * (1 - across * across) + random.nextFloat() * 1.2, 0);
            eye(at, 1.8 + random.nextFloat() * 1.6, 6 + 2 * i % 11);
        }
        eye(position().add(back.scale(4)).add(0, 4.6, 0), GREAT_EYE, 4);
    }

    /** Opens until the blow and shuts again when it has shot. */
    private void eye(Vec3 at, double size, int from) {
        Vec3 there = floor(at).add(above(floor(at), new Vec3(0, at.y - floor(at).y, 0)));
        int shuts = STARE.windUp() + eyes.size() * SHOOTS_EVERY + BEAM_FOR + 3;
        eyes.add(there);
        later(from, () -> Show.of(this, Show.Kind.EYE, there, yawOf(aim()), shuts - from).size(size).wide(STARE.windUp() - AIMS_FOR - from).appear());
    }

    private void tickMend(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.UNFOLD, 2, 1);
        }
        if (tick % 10 == 0 && tick < MEND.windUp() + MEND.active() - 10) {
            for (int i = 0; i < 3; i++) {
                Vec3 out = Vec3.directionFromRotation(0, random.nextInt(360)).scale(MOTHS_FROM);
                Show.of(this, Show.Kind.SWARM, position(), 0, 24).size(9).from(out.add(0, 1 + random.nextFloat() * 3, 0)).appear();
            }
            playSound(QuietOneModule.FLUTTER, 1.5F, 1);
        }
        if (MEND.isActive(tick) && (tick - MEND.windUp()) % MENDS_EVERY == 0) {
            heal(getMaxHealth() * MENDS * MENDS_EVERY / MEND.active());
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.8, getZ(), 2, 0.7, 0.6, 0.7, 0);
        }
    }

    /** Any blow scatters the moths that bring it new life. Fire and the like don't count. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() != null && currentAttack() == MEND) {
            stopAttack();
            playSound(QuietOneModule.BURST, 2, 1);
            puff(level);
        }
        return hurt;
    }

    private void tickKiss(ServerLevel level, LivingEntity target, int tick) {
        if (tick == FIRST_BEAT || tick == SECOND_BEAT) {
            level.playSound(null, target.blockPosition(), QuietOneModule.HEARTBEAT, getSoundSource(), 1.5F, tick == FIRST_BEAT ? 1 : 1.15F);
        }
        if (tick < SETTLES) {
            // Without a sound, round to the back of whoever it is after.
            Vec3 place = target.position().subtract(Vec3.directionFromRotation(0, target.getYHeadRot()).scale(BEHIND));
            glide(level, floor(place));
        } else if (tick < KISS.windUp() && target instanceof Player player && isLookedAtBy(player) && open(CAUGHT_FOR)) {
            damageCooldownTime = 0;
            playSound(QuietOneModule.FALL, 2, 1);
            return;
        }
        turnAim(target.position(), 40);
        if (tick == KISS.windUp()) {
            playSound(QuietOneModule.KISS_SOUND, 2, 1);
        }
        if (KISS.isActive(tick)) {
            dash(0.3);
            strikeInFront(KISS, 120);
        }
    }

    private void tickScatter(ServerLevel level, LivingEntity target, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.FLUTTER, 2, 1);
            Show.of(this, Show.Kind.SWARM, position(), 0, SCATTER.windUp()).size(SWARM / 2).appear();
        } else if (tick == SCATTER.windUp()) {
            playSound(QuietOneModule.BURST, 2, 1);
            puff(level);
            Vec3 before = position();
            // Somewhere round its target, and most of the time where they don't look.
            for (int i = 0; i < 12; i++) {
                float yaw = target.getYHeadRot() + 180 + (random.nextFloat() - 0.5F) * 25 * i;
                Vec3 place = floor(target.position().add(Vec3.directionFromRotation(0, yaw).scale(APPEARS_AT - i % 3)));
                if (isFree(level, place) && Math.abs(place.y - target.getY()) < 3) {
                    setPos(place);
                    isToKiss = true;
                    break;
                }
            }
            turnAim(target.position(), 180);
            puff(level);
            // What it fell apart into follows it there.
            Show.of(this, Show.Kind.SWARM, position(), 0, SWARM_FLIES).size(SWARM).from(before.subtract(position())).appear();
        }
    }

    private void puff(ServerLevel level) {
        level.sendParticles(dust(), getX(), getY() + 1.4, getZ(), 60, 0.8, 0.8, 0.8, 0.05);
        level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.4, getZ(), 60, 1.2, 1, 1.2, 0.1);
    }

    /** What falls from its wings. */
    private ParticleOptions dust() {
        return new BlockParticleOption(ParticleTypes.FALLING_DUST, powder());
    }

    private BlockState powder() {
        return (isRare() ? Blocks.GOLD_BLOCK : showsSecondSkin() ? Blocks.PACKED_MUD : Blocks.PURPUR_BLOCK).defaultBlockState();
    }

    private void glide(ServerLevel level, Vec3 place) {
        Vec3 way = place.subtract(position());
        Vec3 next = way.length() <= GLIDES ? place : position().add(way.normalize().scale(GLIDES));
        // Round the side of its prey, not through them.
        if (isFree(level, next)) {
            setPos(next);
        }
    }

    private boolean isFree(ServerLevel level, Vec3 place) {
        return level.noCollision(this, getBoundingBox().move(place.subtract(position())).deflate(0.2, 0.1, 0.2));
    }

    /** Whether this player has it near the middle of their screen, with nothing in between. */
    private boolean isLookedAtBy(Player player) {
        Vec3 to = getBoundingBox().getCenter().subtract(player.getEyePosition());
        return player.getViewVector(1).dot(to.normalize()) > LOOKS && player.hasLineOfSight(this);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == GALE) {
            victim.addEffect(new MobEffectInstance(MobEffects.LEVITATION, LIFTED, 5), this);
        } else if (attack == KISS) {
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DAZED), this);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DAZED, 1), this);
        }
    }
}
