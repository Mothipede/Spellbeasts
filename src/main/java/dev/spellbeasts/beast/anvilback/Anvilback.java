package dev.spellbeasts.beast.anvilback;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.power.Weapon;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A walking bunker. Its shell stops nearly everything, its head half. When it rears up to stamp, its belly is bare: hit
 * that hard enough and it topples onto its back. Under its chin it has a plough, as some real tortoises do to turn their rivals
 * over: with it it rams, and shoves its stone off. A rare one has the heat of the forge in its shell: it spins across the
 * ground with glowing spikes, pounds the hammer in its crown deeper with each of three stamps, and ploughs up three stones.
 */
public class Anvilback extends BeastEntity {
    static final Attack STAMP = new Attack("stamp", 34, 12, 30, 6, 17);
    static final Attack BUTT = new Attack("butt", 14, 4, 16, 2, 13);
    static final Attack BOULDER = new Attack("boulder", 22, 32, 20, 16, 14);
    /** Rare: into the shell, and three times across the ground at whoever is there. */
    static final Attack SPIN = new Attack("spin", 24, 66, 26, 10, 15);
    /** Rare: rears up as for a stamp, and pounds the ground three times. */
    static final Attack QUAKE = new Attack("quake", 34, 11, 53, 7, 14);
    /** Rare: three stones side by side. */
    static final Attack ROCKSLIDE = new Attack("rockslide", 26, 32, 20, 16, 13);

    private static final double STAMP_WITHIN = 4;
    /** From the end of one stamp to the next. Leaves room for a headbutt in between. */
    private static final int STAMP_PAUSE = 90;
    private static final double BOULDER_FROM = 5;
    /** It rams whoever is this near: the reach from its middle, the lurch, and half of its target. */
    private static final double BUTT_WITHIN = 3.3;
    /** It lurches forward with the blow: so fast, from so many ticks before it lands. */
    private static final double LURCH = 0.3;
    private static final int LURCH_TICKS = 2;
    /** The plough gets under people and throws them back, so high in blocks. */
    private static final double SCOOPS_UP = 0.9;
    private static final double SCOOPS_AWAY = 0.7;
    /** In degrees. Between the moment its aim is fixed and the blow, a player walks just out of this. */
    private static final float BUTT_WIDTH = 40;

    /** From this tick of the stamp until it comes down, its belly shows. */
    private static final int BELLY_FROM = 10;
    /** This part of its health, lost through the belly in one stamp, topples it. */
    private static final float TOPPLES_AT = 0.065F;
    private static final int TOPPLED = 80;

    /** Cosine of 60 degrees: the front is the third of the circle that it faces. */
    private static final double FRONT = 0.5;
    /** From one ring of a {@link #QUAKE} to the next: enough to land and jump again, and the ring before has run out by then. */
    private static final int QUAKE_EVERY = 14;
    /** From one stone of a {@link #ROCKSLIDE} to the next, in degrees. From 5 blocks on there is room between them. */
    private static final int STONES_APART = 24;

    /** From one rush of a {@link #SPIN} to the next, and how long a rush lasts. In between it turns on the spot. */
    private static final int SPIN_EVERY = 22;
    private static final int RUSH = 14;
    private static final double RUSH_SPEED = 0.7;
    private static final double THROWS_ASIDE = 0.8;
    /** How far the spikes stand out of its hitbox while it spins. */
    private static final double SPIKES = 0.45;
    /** Whoever touches the hot metal of a rare one burns for so long, in seconds. */
    private static final float BURNS = 3;
    /** Each blow of a {@link #QUAKE} is that much harder than the one before, because the hammer goes deeper. */
    private static final float HARDER = 0.15F;

    /** How long the shell rings after a blow, in ticks. */
    private static final float RINGS_FOR = 12;

    private static final int EXTRA_WEAR = 4;
    private static final float HELPER_TAKES = 0.3F;
    private static final double DRAWS_WITHIN = 8;
    /** Ticks. Longer than the pause between two pulls, and soon over once it is gone. */
    private static final long ANGRY_FOR = 40;
    /** How much it rolls over in a tick when it topples or gets up. */
    private static final float ROLL_SPEED = 1 / 8F;

    /** Where a hit lands, and how much of it gets through. */
    private enum Part {
        BELLY(1), HEAD(0.5F), SHELL(0.1F);

        private final float share;

        Part(float share) {
            this.share = share;
        }
    }

    private long nextStampAt;
    /** Whether this is the second of two stamps in a row, which it does when it is weak. */
    private boolean secondStamp;
    /** Whether this stone aims ahead of its target. */
    private boolean cutsOff;
    private float bellyDamage;
    private final GroundRing ring = new GroundRing(this, STAMP);
    private final List<GroundRing> quake = List.of(new GroundRing(this, QUAKE), new GroundRing(this, QUAKE, QUAKE_EVERY),
            new GroundRing(this, QUAKE, 2 * QUAKE_EVERY));
    /** A rare one: how many attacks it has made. After two that all of them can do come two that only it can. */
    private int turns;

    // Client: how far it has rolled onto its back, 0 to 1, now and a tick ago.
    private float rolled;
    private float rolledBefore;
    /** Client: how many ticks its shell still rings from the last blow on it. */
    private float ringing;
    /** How many blows of this quake have landed. */
    private int blows;

    public Anvilback(EntityType<? extends Anvilback> type, Level level) {
        super(type, level);
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance <= STAMP_WITHIN && level().getGameTime() >= nextStampAt) {
            return rareTurn() ? QUAKE : STAMP;
        }
        if (distance < BUTT_WITHIN && isInFront(target.position().subtract(position()))) {
            return BUTT;
        }
        if (distance < BOULDER_FROM || distance >= BOULDER.reach() || !hasLineOfSight(target)) {
            return null;
        }
        return !rareTurn() ? BOULDER : turns % 4 == 2 ? SPIN : ROCKSLIDE;
    }

    private boolean rareTurn() {
        return isRare() && turns % 4 >= 2;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            turns++;
        }
        if (attack == STAMP) {
            tickStamp(level, tick);
        } else if (attack == QUAKE) {
            tickQuake(level, tick);
        } else if (attack == SPIN) {
            tickSpin(level, tick);
        } else if (attack == BUTT) {
            if (tick == attack.windUp()) {
                playSound(AnvilbackModule.BUTT);
            }
            if (tick >= attack.windUp() - LURCH_TICKS && tick < attack.windUp()) {
                dash(LURCH);
            }
            if (attack.isActive(tick)) {
                strikeInFront(attack, BUTT_WIDTH);
            }
        } else {
            tickBoulder(level, attack, tick);
        }
    }

    /**
     * Only its stone and its shell are quick enough to cut off somebody's way. Every second stone does, so just running on is a
     * gamble. The spin always does.
     */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == SPIN) {
            return AIM_LOCK + distance / RUSH_SPEED;
        }
        return attack == BOULDER && cutsOff ? AIM_LOCK + Boulder.ticksFor(distance) : 0;
    }

    private void tickStamp(ServerLevel level, int tick) {
        ring.tick(level, tick);
        if (tick == 0) {
            bellyDamage = 0;
            playSound(AnvilbackModule.REAR);
        } else if (tick == STAMP.windUp()) {
            playSound(AnvilbackModule.SLAM);
        } else if (tick == STAMP.length() - 1) {
            if (isWeak() && !secondStamp) {
                secondStamp = true;
                startAttack(STAMP);
            } else {
                secondStamp = false;
                nextStampAt = level.getGameTime() + STAMP_PAUSE;
            }
        }
    }

    /** Three rings, and each has to be jumped by itself. */
    private void tickQuake(ServerLevel level, int tick) {
        int ticks = tick - QUAKE.windUp();
        if (tick == 0) {
            bellyDamage = 0;
            playSound(AnvilbackModule.REAR);
        } else if (ticks >= 0 && ticks < quake.size() * QUAKE_EVERY && ticks % QUAKE_EVERY == 0) {
            // Whoever one ring has hit can be hit by the next.
            nextStrike();
            playSound(AnvilbackModule.SLAM);
            blows = ticks / QUAKE_EVERY + 1;
            // Embers from under the hammer.
            playSound(AnvilbackModule.HAMMER, 0.6F, 0.6F + 0.15F * blows);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY(1), getZ(), 4 * blows, 0.2, 0, 0.2, 0);
        } else if (tick == QUAKE.length() - 1) {
            nextStampAt = level.getGameTime() + STAMP_PAUSE;
        }
        quake.forEach(one -> one.tick(level, tick));
    }

    /** Draws everything in and rushes at its target three times, with a stop in between to take aim again. */
    private void tickSpin(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(AnvilbackModule.REAR);
        }
        if (!SPIN.isActive(tick)) {
            return;
        }
        int ticks = (tick - SPIN.windUp()) % SPIN_EVERY;
        if (ticks == 0) {
            nextStrike();
            playSound(AnvilbackModule.SPIN);
        }
        if (ticks < RUSH) {
            dash(RUSH_SPEED);
            Vec3 back = position().subtract(aim().scale(0.8));
            level.sendParticles(ParticleTypes.LAVA, back.x, back.y + 0.3, back.z, 1, 0.3, 0.1, 0.3, 0);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SPIKES))) {
                strike(victim, SPIN);
            }
            return;
        }
        // Grinds to a halt.
        setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
        LivingEntity target = getTarget();
        if (target != null && ticks <= SPIN_EVERY - AIM_LOCK) {
            turnAim(aimedPlace(SPIN, target), 180);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (attack == SPIN) {
            // Out of its way, or it would push them along in front of it.
            toss(victim, away, THROWS_ASIDE);
        } else if (attack == BUTT) {
            toss(victim, away, SCOOPS_AWAY);
            Targets.lift(victim, SCOOPS_UP);
        }
        if (isRare() && (attack == SPIN || attack == BUTT)) {
            victim.igniteForSeconds(BURNS);
        }
    }

    @Override
    protected float damageOf(Attack attack) {
        return super.damageOf(attack) * (attack == QUAKE ? 1 + HARDER * (blows - 1) : 1);
    }

    /** One stone, or three side by side. */
    private void tickBoulder(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            cutsOff = !cutsOff;
        }
        // The three times its left foot scrapes over the ground, or the plough works its way in, as in the animations.
        boolean ploughs = attack == ROCKSLIDE;
        if (ploughs ? tick == 12 || tick == 16 || tick == 20 : tick == 5 || tick == 12 || tick == 17) {
            Vec3 at = position().add(aim().scale(ploughs ? 1.6 : 0.9)).add(aim().yRot(Mth.HALF_PI).scale(ploughs ? 0 : 0.6));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), at.x, at.y + 0.1, at.z, ploughs ? 20 : 8,
                    ploughs ? 0.4 : 0.2, 0.05, 0.2, 0.1);
            playSound(AnvilbackModule.RAKE);
        }
        // By then the aim no longer follows the target, so the stone comes up where it will roll from.
        if (tick == attack.windUp() - Boulder.RISES_IN) {
            boolean raised = Boulder.raise(level, this, aim(), victim -> onBoulderHit(victim, attack));
            if (attack == ROCKSLIDE) {
                for (int side : new int[] {-STONES_APART, STONES_APART}) {
                    Vec3 way = aim().yRot((float) Math.toRadians(side));
                    raised |= Boulder.raise(level, this, way, victim -> onBoulderHit(victim, attack));
                }
            }
            if (!raised) {
                stopAttack();
            }
        }
    }

    /** Called when its boulder rolls into someone. @return whether that stops the boulder */
    private boolean onBoulderHit(LivingEntity victim, Attack attack) {
        return strike(victim, attack) || victim.isBlocking();
    }

    // The shell

    /** Whether this direction, seen from its middle, lies in front of it. */
    private boolean isInFront(Vec3 direction) {
        Vec3 flat = direction.multiply(1, 0, 1);
        return flat.lengthSqr() > 1.0E-4 && flat.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) >= FRONT;
    }

    /** Where this damage lands right now. Works on both sides, so that the client knows when not to flash red. */
    private Part partHitBy(DamageSource source) {
        if (isOpen() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return Part.BELLY;
        }
        // Its head is inside while it spins.
        if (shownAttack() == SPIN || !comesFromTheFront(source)) {
            return Part.SHELL;
        }
        return isRearing() ? Part.BELLY : Part.HEAD;
    }

    private boolean comesFromTheFront(DamageSource source) {
        // A projectile may be anywhere around the hitbox when it hits, so what counts is where it came from.
        if (source.getDirectEntity() instanceof Projectile projectile && projectile.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4) {
            return isInFront(projectile.getDeltaMovement().reverse());
        }
        return source.getSourcePosition() != null && isInFront(source.getSourcePosition().subtract(position()));
    }

    private boolean isRearing() {
        return (shownAttack() == STAMP || shownAttack() == QUAKE) && attackTicks() >= BELLY_FROM && attackTicks() <= STAMP.windUp();
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return super.damageTaken(source, amount) * (isHelper() ? HELPER_TAKES : partHitBy(source).share);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Part part = partHitBy(source);
        boolean stamping = isRearing();
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, amount);
        if (!hurt || isHelper()) {
            return hurt;
        }
        if (part == Part.SHELL) {
            if (source.getEntity() == null) {
                // A cactus or lava. Without the pause between two hits it would hurt more than on bare skin.
                return true;
            }
            onShellHit(level, source);
            // Arrows and tridents fly back off it.
            return !(source.getDirectEntity() instanceof Projectile);
        }
        if (part == Part.BELLY && stamping) {
            bellyDamage += before - getHealth();
            if (bellyDamage >= getMaxHealth() * TOPPLES_AT) {
                open(TOPPLED);
            }
        }
        return true;
    }

    /** Whether a creature or player has just hit the shell, and not fire, a cactus or the like. */
    private boolean isBlowOnShell(DamageSource source) {
        return source.getEntity() != null && partHitBy(source) == Part.SHELL;
    }

    /** Shows that this was no use: sparks, a clang, and a worn weapon. */
    private void onShellHit(ServerLevel level, DamageSource source) {
        // Nobody's pointless hit on the shell may protect the belly from the next one.
        damageCooldownTime = 0;
        if (source.getSourcePosition() == null) {
            return;
        }
        Vec3 from = source.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize().scale(getBbWidth() * 0.55);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + from.x, getY(0.75), getZ() + from.z, 10, 0.1, 0.1, 0.1, 0.6);
        Weapon weapon = Weapon.of(source);
        if (weapon != null && weapon.projectile() == null) {
            // Leaves the last bit to the blow itself, or the weapon would break in the middle of it.
            weapon.stack().hurtWithoutBreaking(EXTRA_WEAR, weapon.player());
        }
    }

    @Override
    public void handleDamageEvent(DamageSource source) {
        // No red flash and no flinch for a blow on the shell. It rings like a bell instead.
        if (isBlowOnShell(source)) {
            ringing = RINGS_FOR;
        } else {
            super.handleDamageEvent(source);
        }
    }

    @Override
    public boolean open(int ticks) {
        boolean opened = super.open(ticks);
        if (opened) {
            secondStamp = false;
            playSound(AnvilbackModule.SLAM);
            ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()),
                    getX(), getY() + 0.2, getZ(), 30, 0.8, 0.2, 0.8, 0.1);
        }
        return opened;
    }

    // What the client shows

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            rolledBefore = rolled;
            ringing = Math.max(ringing - 1, 0);
            if (isAlive()) {
                // If it dies on its back, it stays there.
                rolled = Math.clamp(rolled + (isOpen() ? ROLL_SPEED : -ROLL_SPEED), 0, 1);
            }
            ring.show();
            quake.forEach(GroundRing::show);
            if (isRare() && isAlive() && random.nextInt(8) == 0) {
                // The forge in its shell.
                level().addParticle(random.nextBoolean() ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE,
                        getRandomX(0.4), getY(0.95), getRandomZ(0.4), 0, 0.02, 0);
            }
        }
    }

    /** How far it lies on its back, 0 to 1. Client only. */
    public float rolled(float partialTicks) {
        return Mth.lerp(partialTicks, rolledBefore, rolled);
    }

    /** How much its shell still rings from a blow, 1 to 0. Client only. */
    public float ringing(float partialTicks) {
        return Math.max(ringing - partialTicks, 0) / RINGS_FOR;
    }

    // Helping from a book

    @Override
    protected void tickHelping(ServerLevel level, ServerPlayer owner) {
        if (tickCount % 10 != 0) {
            return;
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DRAWS_WITHIN), mob -> mob.getTarget() == owner)) {
            mob.setTarget(this);
            // Piglins and others like them keep their target somewhere else.
            Brain<?> brain = mob.getBrain();
            if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
                brain.setMemory(MemoryModuleType.ATTACK_TARGET, this);
            }
            // Piglins forget a target at once if they aren't angry at it.
            if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED)) {
                brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, getUUID(), ANGRY_FOR);
            }
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY(1.1), mob.getZ(), 1, 0, 0, 0, 0);
        }
    }

    // Body

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(AnvilbackModule.STEP);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return AnvilbackModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isBlowOnShell(source) ? AnvilbackModule.CLANG : AnvilbackModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return AnvilbackModule.DEATH;
    }
}
