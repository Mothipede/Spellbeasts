package dev.spellbeasts.beast.quietone;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Quiet One, the spell boss of the caves: the first of the Hushmoths. All of its fight is about looking. Whoever looks into the
 * eyes on its wings when they open gets hurt, and whoever doesn't look at it when it hangs behind them, with their own heart in
 * their ears, gets kissed. Caught out at that, it falls to the ground.
 */
public final class QuietOne extends SpellBoss {
    static final Attack SWOOP = new Attack("swoop", 22, 14, 24, 11, 10);
    static final Attack REAP = new Attack("reap", 16, 6, 18, 3.4F, 9);
    static final Attack GALE = new Attack("gale", 24, 6, 18, 8, 4);
    static final Attack STARE = new Attack("stare", 32, 12, 16, 0, 9);
    static final Attack KISS = new Attack("kiss", 24, 3, 20, 2.5F, 12);
    /** Falls apart into dust and small moths, and is somewhere else. */
    static final Attack SCATTER = new Attack("scatter", 20, 0, 16, 0, 0);

    static final int CAUGHT_FOR = 80;

    // Swoop
    private static final double SWOOP_SPEED = 0.85;
    private static final float SWOOP_WIDTH = 1.4F;

    // Stare
    private static final double STARE_REACH = 18;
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

    private static final double APPEARS_AT = 7;
    private static final double CLOSE = 3.6;

    private @Nullable FloorLine line;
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
                .add(distance < CLOSE, REAP, isCrowded() ? 9 : 4)
                .add(isSeen && distance < GALE.reach() - 2, GALE, 2)
                .add(isSeen && distance > 2.5 && distance < SWOOP.reach(), SWOOP, 6)
                .add(isSeen && distance < STARE_REACH - 6, STARE, hasRested(STARE, KISS_PAUSE) ? 4 : 0)
                .add(isSeen && distance < 10 && hasRested(KISS, KISS_PAUSE), KISS, 4)
                .add(hasRested(SCATTER, KISS_PAUSE), SCATTER, isKeptAway() || isCrowded() || !isSeen ? 9 : 1)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == SCATTER ? 0 : isWeak() ? 12 : attack == REAP ? 16 : 26;
    }

    @Override
    protected float turnSpeed() {
        return currentAttack() == REAP || currentAttack() == SCATTER ? 0 : 14;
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
        } else if (attack == REAP) {
            if (tick == 0) {
                playSound(QuietOneModule.UNFOLD, 1.5F, 1);
            } else if (tick == REAP.windUp()) {
                playSound(QuietOneModule.CUT, 2, 1);
            }
            if (REAP.isActive(tick)) {
                strikeInFront(REAP, 360);
            }
        } else if (attack == GALE) {
            tickGale(level, tick);
        } else if (attack == STARE) {
            tickStare(level, tick);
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
            playSound(QuietOneModule.FLAP, 2, 0.8F);
        } else if (tick == SWOOP.windUp() - AIM_LOCK) {
            line = FloorLine.draw(this, MarkLook.DUST, position(), wayTo(position(), aim(), SWOOP.reach()), SWOOP_WIDTH, AIM_LOCK + SWOOP.active());
        } else if (tick == SWOOP.windUp()) {
            playSound(QuietOneModule.SWOOP_SOUND, 2, 1);
        }
        if (SWOOP.isActive(tick)) {
            dash(isEdgeAhead(SWOOP_SPEED, 1, 3) ? 0 : SWOOP_SPEED);
            strikeAround(position(), SWOOP_WIDTH + 0.4, SWOOP);
            level.sendParticles(dust(), getX(), getY() + 0.5, getZ(), 6, 0.7, 0.2, 0.7, 0.02);
        } else if (tick == SWOOP.windUp() + SWOOP.active()) {
            dash(0);
            if (line != null) {
                line.discard();
            }
        }
    }

    private void tickGale(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.UNFOLD, 2, 0.7F);
        } else if (tick == GALE.windUp()) {
            playSound(QuietOneModule.GALE_SOUND, 2, 1);
        }
        if (GALE.isActive(tick)) {
            strikeInFront(GALE, 80);
            for (int i = 0; i < 14; i++) {
                // Without a count the three offsets are a direction.
                Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * 1.4F);
                WarningParticles.send(level, i % 3 == 0 ? ParticleTypes.CLOUD : dust(), getX(), getY() + 0.4 + random.nextFloat() * 1.6, getZ(), 0, way.x, 0.05, way.z, 0.7);
            }
        }
    }

    /** It wraps itself up, and then all four of its eyes are open. */
    private void tickStare(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(QuietOneModule.UNFOLD, 2, 0.6F);
        } else if (tick == STARE.windUp() - 12) {
            playSound(QuietOneModule.RISE, 2, 1);
        } else if (tick == STARE.windUp()) {
            playSound(QuietOneModule.EYES, 3, 1);
        }
        if (STARE.isActive(tick)) {
            for (Player player : level.players()) {
                if (player.distanceTo(this) < STARE_REACH && isLookedAtBy(player)) {
                    strike(player, STARE);
                }
            }
        }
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
        } else if (tick == SCATTER.windUp()) {
            playSound(QuietOneModule.BURST, 2, 1);
            puff(level);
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
        }
    }

    private void puff(ServerLevel level) {
        level.sendParticles(dust(), getX(), getY() + 1.4, getZ(), 60, 0.8, 0.8, 0.8, 0.05);
        level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.4, getZ(), 60, 1.2, 1, 1.2, 0.1);
    }

    /** What falls from its wings. */
    private ParticleOptions dust() {
        return new BlockParticleOption(ParticleTypes.FALLING_DUST, (isRare() ? Blocks.GOLD_BLOCK : showsSecondSkin() ? Blocks.PACKED_MUD
                : Blocks.PURPUR_BLOCK).defaultBlockState());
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
            toss(victim, victim.position().subtract(position()), 1.3);
        } else if (attack == STARE || attack == KISS) {
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DAZED), this);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DAZED, 1), this);
        }
    }
}
