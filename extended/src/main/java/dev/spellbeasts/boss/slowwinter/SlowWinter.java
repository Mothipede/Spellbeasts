package dev.spellbeasts.boss.slowwinter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.IceShards;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.boss.MarkLook;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.Heating;
import dev.spellbeasts.power.Weapon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * An old polar bear under a coat of ice. Only a red-hot item breaks the coat, and the bear does what it can to keep everything
 * cold: its breath puts out the fires, and when it gets up again nobody's blade is hot any more.
 */
public final class SlowWinter extends Boss {
    static final Attack PAW = new Attack("paw", 16, 4, 4, 3.5F, 9);
    /** Always follows the first one. */
    static final Attack OTHER_PAW = new Attack("other_paw", 14, 4, 18, 3.5F, 9);
    static final Attack SLIDE = new Attack("slide", 22, 20, 20, 15, 12);
    /** Out of a slide that has ended at a wall. */
    static final Attack REBOUND = new Attack("rebound", 14, 20, 20, 15, 12);
    static final Attack BREATH = new Attack("breath", 24, 40, 18, 9, 3);
    /** Hurts nobody. The slide follows at once. */
    static final Attack KERB = new Attack("kerb", 14, 0, 0, 0, 0);
    static final Attack SHAKE = new Attack("shake", 18, 46, 10, 14, 6);

    private static final float WITH_COAT = 0.35F;
    /** So many fires go out when its coat grows again. */
    private static final int FIRES_OUT = 2;

    // Paws
    private static final float PAW_DEGREES = 120;
    /** It comes along with each blow, so stepping back isn't enough. */
    private static final double PAW_STEP = 0.4;

    // Slide
    private static final double SLIDE_SPEED = SLIDE.reach() / SLIDE.active();
    private static final double SLIDE_HALF_WIDTH = 1.2;
    /** Wider by half a player, so that whoever stands beside the line is safe. */
    private static final float LANE_HALF_WIDTH = 1.5F;
    /** Less than this in a tick means that something solid is in the way. */
    private static final double STUCK = 0.2;

    // Breath
    private static final float BREATH_DEGREES = 50;
    /** How far it turns while it breathes, in degrees a tick. Whoever runs round it close by is faster. */
    private static final float BREATH_TURN = 3;
    private static final int BREATH_EVERY = 10;
    /** It begins on the side that its target runs to: so many ticks ahead of them. */
    private static final int BREATH_AHEAD = 14;
    private static final int CHILL = 50;

    // Kerb
    private static final int KERB_PIECES = 5;
    private static final float KERB_HALF_WIDTH = 0.5F;
    /** So many ticks of running in front of its target. They would reach it soon after it has risen. */
    private static final int KERB_AHEAD = 18;
    /** For someone who stands still it rises this many blocks behind them. */
    private static final double KERB_BEHIND = 3;

    /** Null before its first tick and after its end. */
    private @Nullable Fires fires;
    private final IceShards shards = new IceShards(this, SHAKE, this::startFan);
    /** Whether this phase still has to begin with what is new in it. */
    private boolean isNewPhase;
    private boolean wasOpen;
    private Vec3 slidFrom = Vec3.ZERO;
    /** Shows where the slide will go. Only there from the start of its wind-up on. */
    private @Nullable FloorLine lane;
    /** The middle of the kerb it is about to raise, and the direction in which the kerb runs. */
    private Vec3 kerbAt = Vec3.ZERO;
    private Vec3 kerbAlong = Vec3.ZERO;

    SlowWinter(EntityType<? extends SlowWinter> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected float share(DamageSource source) {
        return isOpen() ? 1.5F : WITH_COAT;
    }

    // The coat of ice

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Asked first, because the blow can end the phase and wake it out of being open.
        boolean isHotBlow = !isOpen() && isFromHotItem(level, source);
        boolean isHurt = super.hurtServer(level, source, damage);
        if (isHurt && isHotBlow && isAlive() && open(OPEN)) {
            playSound(SlowWinterModule.ICE_BREAKS, 3, 0.7F);
            level.sendParticles(IceShards.ICE, getX(), getY(0.7), getZ(), 80, 0.8, 0.5, 0.8, 0.1);
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY(0.7), getZ(), 30, 0.8, 0.5, 0.8, 0.05);
        }
        return isHurt;
    }

    private static boolean isFromHotItem(ServerLevel level, DamageSource source) {
        Weapon weapon = Weapon.of(source);
        ItemStack item = weapon == null ? null : BeastItems.original(weapon);
        return item != null && BeastItems.isHot(item, level);
    }

    /** It has got up again. Another opening takes another trip to a fire, and not to the nearest one. */
    private void growCoat(ServerLevel level) {
        playSound(SlowWinterModule.COAT_GROWS, 3, 1);
        level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(0.6), getZ(), 120, 3, 1, 3, 0.1);
        if (arena() != null) {
            level.getPlayers(player -> arena().contains(player.position())).forEach(Heating::quenchAll);
            fires.blowOutNearest(position(), FIRES_OUT);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive()) {
            if (fires == null && arena() != null) {
                fires = new Fires(level, arena());
            }
            if (wasOpen && !isOpen()) {
                growCoat(level);
            }
            wasOpen = isOpen();
            if (fires != null) {
                fires.tick();
            }
        }
    }

    // Attacks

    @Override
    protected void onPhase(ServerLevel level, int phase) {
        super.onPhase(level, phase);
        isNewPhase = phase > 1;
        playSound(SlowWinterModule.ROAR, 3, 1);
    }

    @Override
    protected List<Attack> options(LivingEntity target, double distance) {
        if (isNewPhase) {
            return List.of(phase() == LAST_PHASE ? SLIDE : KERB);
        }
        List<Attack> options = new ArrayList<>();
        if (distance < PAW.reach() + 1) {
            options.add(PAW);
        } else {
            options.add(SLIDE);
            if (phase() > 1) {
                options.add(KERB);
            }
        }
        if (distance < BREATH.reach()) {
            options.add(BREATH);
        }
        if (phase() > 1 && distance < SHAKE.reach()) {
            options.add(SHAKE);
        }
        return options;
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == SLIDE || attack == REBOUND) {
            return AIM_LOCK + distance / SLIDE_SPEED;
        }
        return attack == BREATH ? BREATH_AHEAD : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        super.tickAttack(level, attack, tick);
        if (attack != PHASE_CHANGE) {
            isNewPhase = false;
        }
        if (attack == PAW || attack == OTHER_PAW) {
            tickPaw(attack, tick);
        } else if (attack == SLIDE || attack == REBOUND) {
            tickSlide(level, attack, tick);
        } else if (attack == BREATH) {
            tickBreath(level, tick);
        } else if (attack == KERB) {
            tickKerb(level, tick);
        } else if (attack == SHAKE) {
            tickShake(level, tick);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SLIDE || attack == REBOUND) {
            toss(victim, aim(), 0.6);
        } else if (attack == BREATH) {
            victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze(), victim.getTicksFrozen() + CHILL));
            if (victim instanceof ServerPlayer player) {
                Heating.quenchAll(player);
            }
        }
    }

    private void tickPaw(Attack paw, int tick) {
        if (paw == PAW && tick == 0) {
            playSound(SlowWinterModule.VOICE, 2, 1);
        } else if (tick == paw.windUp()) {
            playSound(SlowWinterModule.SWING, 2, 1);
        }
        if (paw.isActive(tick)) {
            dash(PAW_STEP);
            strikeInFront(paw, PAW_DEGREES);
        } else if (paw == PAW && tick == PAW.length() - 1) {
            startAttack(OTHER_PAW);
        }
    }

    // Slide

    private void tickSlide(ServerLevel level, Attack slide, int tick) {
        int slid = tick - slide.windUp();
        if (slid < 0) {
            if (tick == 0) {
                playSound(SlowWinterModule.ROAR, 2, 1.1F);
                lane = FloorLine.draw(this, MarkLook.FROST, position(), laneEnd(slide), LANE_HALF_WIDTH, slide.windUp());
            } else {
                lane.place(position(), laneEnd(slide));
            }
        } else if (slide.isActive(tick)) {
            if (slid == 0) {
                playSound(SlowWinterModule.SLIDE, 2, 1);
                lane.discard();
            } else if (horizontalCollision && position().subtract(slidFrom).horizontalDistance() < STUCK) {
                hitWall(slide);
                return;
            }
            slidFrom = position();
            dash(SLIDE_SPEED);
            level.getEntitiesOfClass(IceKerb.class, getBoundingBox().inflate(1)).forEach(IceKerb::shatter);
            strikeAround(position(), SLIDE_HALF_WIDTH, slide);
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.2, getZ(), 8, 0.7, 0.1, 0.7, 0.05);
        } else if (tick == slide.length() - 1 && phase() == LAST_PHASE) {
            startAttack(BREATH);
        }
    }

    private void hitWall(Attack slide) {
        playSound(SlowWinterModule.CRASH, 2, 1);
        setDeltaMovement(Vec3.ZERO);
        if (slide == SLIDE && phase() > 1) {
            startAttack(REBOUND);
        } else {
            endEarly();
        }
    }

    private Vec3 laneEnd(Attack slide) {
        return position().add(aim().scale(slide.reach()));
    }

    // Breath

    private void tickBreath(ServerLevel level, int tick) {
        Vec3 mouth = position().add(aim().scale(1.6)).add(0, 1.2, 0);
        if (tick == 0) {
            playSound(SlowWinterModule.INHALE, 2, 1);
        } else if (tick < BREATH.windUp()) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 2, 0.4, 0.4, 0.4, 0);
        }
        if (!BREATH.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), BREATH_TURN);
        }
        if ((tick - BREATH.windUp()) % BREATH_EVERY == 0) {
            playSound(SlowWinterModule.BREATH, 2, 1);
            nextStrike();
            strikeInFront(BREATH, BREATH_DEGREES);
        }
        if (fires != null) {
            fires.blowOut(position(), aim(), BREATH.reach(), BREATH_DEGREES);
        }
        for (int i = 0; i < 8; i++) {
            // Without a count the three offsets are a direction.
            Vec3 way = aim().yRot((random.nextFloat() - 0.5F) * Mth.DEG_TO_RAD * BREATH_DEGREES).add(0, -0.1, 0);
            level.sendParticles(ParticleTypes.SNOWFLAKE, mouth.x, mouth.y, mouth.z, 0, way.x, way.y, way.z, 0.5);
        }
    }

    // Kerb

    private void tickKerb(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0 && target != null) {
            placeKerb(target);
            playSound(SlowWinterModule.COAT_GROWS, 2, 1.3F);
            Vec3 half = kerbAlong.scale(0.5 * KERB_PIECES);
            FloorLine.draw(this, MarkLook.FROST, kerbAt.subtract(half), kerbAt.add(half), KERB_HALF_WIDTH, KERB.length());
        }
        if (tick == KERB.length() - 1) {
            playSound(SlowWinterModule.CRASH, 2, 1.4F);
            for (int i = 0; i < KERB_PIECES; i++) {
                Vec3 at = kerbAt.add(kerbAlong.scale(i - (KERB_PIECES - 1) / 2.0));
                if (arena() != null && arena().contains(at)) {
                    IceKerb.raise(level, this, at);
                }
            }
            startAttack(SLIDE);
        }
    }

    /** Across the way its target runs, or behind them if they stand still. */
    private void placeKerb(LivingEntity target) {
        Vec3 way = ahead(target, KERB_AHEAD).subtract(target.position()).multiply(1, 0, 1);
        if (way.length() < 1.5) {
            way = target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(KERB_BEHIND);
        }
        Vec3 floor = arena() == null ? position() : arena().standAt(0, 1, 0);
        kerbAt = new Vec3(target.getX() + way.x, floor.y, target.getZ() + way.z);
        kerbAlong = way.normalize().yRot(Mth.HALF_PI);
    }

    // Shards

    private void tickShake(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(SlowWinterModule.COAT_GROWS, 2, 0.8F);
        }
        shards.tick(level, tick);
    }

    private void startFan(ServerLevel level, int fan) {
        playSound(SlowWinterModule.SHARDS, 2, 1 + 0.1F * fan);
    }

    // The end

    @Override
    public void die(DamageSource source) {
        super.die(source);
        tidyUp();
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        tidyUp();
    }

    private void tidyUp() {
        if (fires != null) {
            fires.reset();
            fires = null;
        }
    }
}
