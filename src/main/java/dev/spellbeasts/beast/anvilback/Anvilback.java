package dev.spellbeasts.beast.anvilback;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Weapon;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A walking bunker. Its shell stops nearly everything, its head half. When it rears up to stamp, its belly is bare: hit
 * that hard enough and it topples onto its back.
 */
public class Anvilback extends BeastEntity {
    static final Attack STAMP = new Attack("stamp", 34, 12, 30, 6, 10.5F);
    static final Attack BUTT = new Attack("butt", 14, 4, 16, 2.5F, 6.5F);
    static final Attack BOULDER = new Attack("boulder", 22, 32, 20, 16, 8);

    private static final double STAMP_WITHIN = 4;
    /** From the end of one stamp to the next. Leaves room for a headbutt in between. */
    private static final int STAMP_PAUSE = 90;
    private static final double BOULDER_FROM = 5;
    /** In degrees. Between the moment its aim is fixed and the blow, a player walks just out of this. */
    private static final float BUTT_WIDTH = 40;

    /** From this tick of the stamp until it comes down, its belly shows. */
    private static final int BELLY_FROM = 10;
    /** This part of its health, lost through the belly in one stamp, topples it. */
    private static final float TOPPLES_AT = 0.2F;
    private static final int TOPPLED = 100;
    /**
     * The ring hits this many ticks after it has passed under someone, and only if they didn't leave the ground in all
     * that time. A jump that looked right to the player still counts when it reaches the server late.
     */
    private static final int RING_GRACE = 3;

    /** Cosine of 60 degrees: the front is the third of the circle that it faces. */
    private static final double FRONT = 0.5;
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
    private float bellyDamage;
    /** Everyone who has jumped over the current ring. */
    private final Set<Entity> jumpedOver = new HashSet<>();

    // Client: how far it has rolled onto its back, 0 to 1, now and a tick ago.
    private float rolled;
    private float rolledBefore;

    public Anvilback(EntityType<? extends Anvilback> type, Level level) {
        super(type, level);
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance <= STAMP_WITHIN && level().getGameTime() >= nextStampAt) {
            return STAMP;
        }
        if (distance < BUTT.reach() + getBbWidth() / 2 && isInFront(target.position().subtract(position()))) {
            return BUTT;
        }
        return distance >= BOULDER_FROM && distance < BOULDER.reach() && hasLineOfSight(target) ? BOULDER : null;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == STAMP) {
            tickStamp(level, tick);
        } else if (attack == BUTT) {
            if (tick == attack.windUp()) {
                playSound(AnvilbackModule.BUTT);
            }
            if (attack.isActive(tick)) {
                strikeInFront(attack, BUTT_WIDTH);
            }
        } else {
            tickBoulder(level, tick);
        }
    }

    private void tickStamp(ServerLevel level, int tick) {
        int ringTick = tick - STAMP.windUp();
        if (tick == 0) {
            bellyDamage = 0;
            jumpedOver.clear();
            playSound(AnvilbackModule.REAR);
        } else if (ringTick >= 0 && ringTick < STAMP.active() + RING_GRACE) {
            if (ringTick == 0) {
                playSound(AnvilbackModule.SLAM);
            }
            tickRing(level, ringTick);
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

    /** How far the ring has run, in blocks from the middle of the beast. */
    private static double ringRadius(int ringTick) {
        return STAMP.reach() * (ringTick + 1) / STAMP.active();
    }

    private void tickRing(ServerLevel level, int ringTick) {
        double reached = Math.min(ringRadius(ringTick), STAMP.reach());
        double due = ringRadius(ringTick - RING_GRACE);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STAMP.reach(), 1, STAMP.reach()))) {
            double distance = victim.position().subtract(position()).horizontalDistance();
            // A rider stands and jumps on the feet of the horse.
            Entity feet = victim.getRootVehicle();
            // It runs along the ground: it doesn't climb a pillar of two blocks.
            if (distance > reached || Math.abs(feet.getY() - getY()) >= 2) {
                continue;
            }
            // Boats and minecarts can't jump, whatever they say about the ground.
            if (!feet.onGround() && !(feet instanceof VehicleEntity)) {
                jumpedOver.add(victim);
            } else if (distance <= due && !jumpedOver.contains(victim) && hasLineOfSight(victim)) {
                strike(victim, STAMP);
            }
        }
    }

    private void tickBoulder(ServerLevel level, int tick) {
        // The three times its left foot scrapes over the ground, as in the animation.
        if (tick == 5 || tick == 12 || tick == 19) {
            Vec3 foot = position().add(aim().scale(0.9)).add(aim().yRot(Mth.HALF_PI).scale(0.6));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), foot.x, foot.y + 0.1, foot.z, 8, 0.2, 0.05, 0.2, 0.1);
            playSound(AnvilbackModule.RAKE);
        }
        // By then the aim no longer follows the target, so the stone comes up where it will roll from.
        if (tick == BOULDER.windUp() - Boulder.RISES_IN && !Boulder.raise(level, this, aim())) {
            stopAttack();
        }
    }

    /** Called when its boulder rolls into someone. @return whether that stops the boulder */
    boolean onBoulderHit(LivingEntity victim) {
        return strike(victim, BOULDER) || victim.isBlocking();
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
        if (!comesFromTheFront(source)) {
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
        return shownAttack() == STAMP && attackTicks() >= BELLY_FROM && attackTicks() <= STAMP.windUp();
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
        // No red flash and no flinch for a blow on the shell.
        if (!isBlowOnShell(source)) {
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
            if (isAlive()) {
                // If it dies on its back, it stays there.
                rolled = Math.clamp(rolled + (isOpen() ? ROLL_SPEED : -ROLL_SPEED), 0, 1);
            }
            int ringTick = shownAttack() == STAMP ? attackTicks() - STAMP.windUp() : -1;
            if (ringTick >= 0 && ringTick < STAMP.active()) {
                showRing(ringRadius(ringTick));
            }
        }
    }

    /** How far it lies on its back, 0 to 1. Client only. */
    public float rolled(float partialTicks) {
        return Mth.lerp(partialTicks, rolledBefore, rolled);
    }

    /** Throws up the ground along the ring. Done by each client, so it moves smoothly and costs no network traffic. */
    private void showRing(double radius) {
        int points = 8 + (int) (radius * 12);
        for (int i = 0; i < points; i++) {
            double angle = (i + random.nextDouble()) * Mth.TWO_PI / points;
            throwUpGround(getX() + Math.cos(angle) * radius, getZ() + Math.sin(angle) * radius);
        }
    }

    private void throwUpGround(double x, double z) {
        for (int down = 1; down >= -2; down--) {
            BlockPos pos = BlockPos.containing(x, getY() + down, z);
            BlockState state = level().getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level(), pos);
            if (!shape.isEmpty()) {
                // These stay low, so the edge that has to be jumped is easy to see.
                level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        x, pos.getY() + shape.max(Direction.Axis.Y) + 0.1, z, 0, 0.2, 0);
                return;
            }
        }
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
