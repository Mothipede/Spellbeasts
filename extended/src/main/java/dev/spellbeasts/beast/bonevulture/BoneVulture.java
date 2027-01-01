package dev.spellbeasts.beast.bonevulture;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.WingControl;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A bearded vulture. It lives on bones, and breaks them by letting them fall from high up. It does the same to people: its swoop
 * throws them into the air, and from then on every fall hurts them more.
 *
 * <p><b>Its trick is its greed.</b> The great bone that it lets fall stays there for a while. If somebody takes it, the vulture comes
 * straight down to get it back, and thinks of nothing else.
 */
public final class BoneVulture extends BeastEntity {
    static final Attack SWOOP = new Attack("swoop", 20, 12, 30, 0.4F, 7);
    /** Lets a {@link GreatBone} fall. The reach is that of the bone where it lands. */
    static final Attack DROP = new Attack("drop", 24, 2, 22, 1.7F, 13);
    /** Five small ones that it shakes out of its feathers, one after another. */
    static final Attack BONES = new Attack("bones", 20, 45, 20, 1.3F, 10);
    static final Attack PECK = new Attack("peck", 12, 3, 12, 1.8F, 9);

    /** Blocks a tick, about as fast as a sprinting player. */
    private static final double FLIGHT_SPEED = 5.6 / 20;
    private static final double CIRCLE = 6;
    /** Above its target's feet, as it circles. */
    private static final double HEIGHT = 5;
    /** At a quarter of its health it can't get higher than this, where a sword reaches it. */
    private static final double HEIGHT_WHEN_WEAK = 1.4;

    private static final double SWOOP_SPEED = 1;
    private static final double SWOOPS_WITHIN = 14;
    /** Blocks. Enough for the fall to hurt, and more so with its curse. */
    private static final double THROWS_UP = 5;

    private static final double DROPS_FROM = 7;
    /** Under a roof lower than this it keeps its bone. */
    private static final double NEEDS_ABOVE = 4;
    private static final int DROP_PAUSE = 120;
    /** Its aim is fixed this many ticks before it lets go, and it takes the bone some more to fall. */
    private static final int DROP_LOCK = 4;
    private static final int BONE_FALLS_FOR = 9;

    private static final int BONES_EVERY = 9;
    /** For so many ticks a ring shows where the next one lands. */
    private static final int BONE_SHOWS_FOR = 18;
    private static final double BONES_FALL_FROM = 6;
    /** Every other one doesn't fall on its target but this far beside it. */
    private static final double BESIDE = 2.4;

    private static final double GREEDY_SPEED = 0.8;
    /** After so long it comes down wherever it is, if something is in its way. */
    private static final int GREEDY_FOR = 40;
    private static final int GNAWING = 90;

    /** Where a swoop goes, fixed when the aim locks, and how. */
    private Vec3 aimedAt = Vec3.ZERO;
    private Vec3 way = Vec3.ZERO;
    /** Whether it is still on its way down in a swoop. */
    private boolean swooping;
    /** Where its small bones are about to land, and in which tick of the attack. */
    private final Map<Vec3, Integer> boneFalls = new HashMap<>();
    /** Where somebody has taken its bone, or null. */
    private @Nullable Vec3 bonePlace;
    private int greedyTicks;

    /** Client: how much it is flying, 0 to 1, now and a tick ago, so that wings open and fold smoothly. */
    private float flight;
    private float flightBefore;

    public BoneVulture(EntityType<? extends BoneVulture> type, Level level) {
        super(type, level);
        moveControl = new WingControl<>(this, FLIGHT_SPEED, 20);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level);
        flying.setCanFloat(true);
        return flying;
    }

    // What it does next

    /** On the ground it hacks at whoever is near. From the air it swoops, and now and then lets its bone fall. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (bonePlace != null || !hasLineOfSight(target)) {
            return null;
        }
        boolean isBeside = distance < PECK.reach() + getBbWidth() / 2 && Math.abs(target.getY() - getY()) < 1.5;
        return choose()
                .add(isBeside, PECK, 6)
                .add(!isBeside && distance < SWOOPS_WITHIN, SWOOP, 3)
                .add(!isBeside && distance < SWOOPS_WITHIN && headroom(target) >= NEEDS_ABOVE && hasRested(DROP, DROP_PAUSE), DROP, 4)
                .add(!isBeside && distance < SWOOPS_WITHIN && headroom(target) >= NEEDS_ABOVE && hasRested(BONES, DROP_PAUSE), BONES, 4)
                .pick();
    }

    /** After a swoop it sits there for a moment more, and whoever dodged can get at it. */
    @Override
    protected int restAfter(Attack attack) {
        return attack == SWOOP ? 45 : 30;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (bonePlace != null || tickCount % 10 != 0) {
            return;
        }
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize().yRot(getId() % 2 == 0 ? 0.9F : -0.9F);
        Vec3 next = target.position().add(out.scale(isWeak() ? CIRCLE / 2 : CIRCLE));
        getNavigation().moveTo(next.x, target.getY() + Math.min(isWeak() ? HEIGHT_WHEN_WEAK : HEIGHT, headroom(target)), next.z, 1);
    }

    /** How high above its target's feet there is room for it, up to {@link #DROPS_FROM}. */
    private double headroom(LivingEntity target) {
        Vec3 eyes = target.getEyePosition();
        Vec3 up = clip(eyes, eyes.add(0, DROPS_FROM, 0));
        return Math.max(0.5, up.y - target.getY() - getBbHeight());
    }

    /** Where a line between two points meets the first block, or its end. */
    private Vec3 clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return hasLineOfSight(target) || super.canReach(target);
    }

    // Attacks

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP ? AIM_LOCK + distance / SWOOP_SPEED : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SWOOP) {
            tickSwoop(level, tick);
        } else if (attack == DROP) {
            tickDrop(level, tick);
        } else if (attack == BONES) {
            tickBones(level, tick);
        } else if (attack.isActive(tick)) {
            if (tick == attack.windUp()) {
                playSound(BoneVultureModule.PECK, 1, 1);
            }
            strikeInFront(attack, 80);
        }
    }

    /** Hangs in the air with its claws open, comes down in a straight line, and lands wherever that ends. */
    private void tickSwoop(ServerLevel level, int tick) {
        int windUp = SWOOP.windUp();
        if (tick == 0) {
            swooping = false;
            playSound(BoneVultureModule.CRY, 2, 1);
        }
        if (tick < windUp) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < windUp / 2 ? 0.08 : 0, 0));
        }
        if (tick == windUp - AIM_LOCK) {
            LivingEntity target = getTarget();
            aimedAt = target == null ? position().add(aim().scale(6)) : aimedPlace(SWOOP, target).add(0, 0.3, 0);
        } else if (tick == windUp) {
            way = aimedAt.subtract(position()).normalize().scale(SWOOP_SPEED);
            swooping = true;
            playSound(BoneVultureModule.SWOOP, 1.5F, 1);
        }
        if (!SWOOP.isActive(tick) || !swooping) {
            return;
        }
        if (getY() <= aimedAt.y) {
            // Skims over the ground from here on.
            way = new Vec3(way.x, Math.max(0, way.y), way.z);
        }
        setDeltaMovement(way);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SWOOP.reach(), 0.2, SWOOP.reach()))) {
            strike(victim, SWOOP);
        }
        if (horizontalCollision || tick == windUp + SWOOP.active() - 1) {
            swooping = false;
            setDeltaMovement(way.scale(0.2));
        }
    }

    /** Climbs until it is over its target with the bone in its claws, and lets go. */
    private void tickDrop(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(BoneVultureModule.WINGS, 1.5F, 0.8F);
        }
        if (tick < DROP.windUp() - DROP_LOCK && target != null) {
            // Over the place where they will be if they just keep going.
            Vec3 to = ahead(target, DROP.windUp() - tick + BONE_FALLS_FOR).add(0, headroom(target), 0).subtract(position());
            setDeltaMovement(to.normalize().scale(Math.min(0.75, to.length() * 0.35)));
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.3));
        }
        if (tick >= DROP.windUp() - DROP_LOCK && tick < DROP.windUp()) {
            showRing(level, clip(position(), position().subtract(0, 3 * DROPS_FROM, 0)), DROP.reach());
        } else if (tick == DROP.windUp()) {
            level.addFreshEntity(new GreatBone(level, this, position(), false));
            playSound(BoneVultureModule.LETS_GO, 1.2F, 1);
        }
    }

    /** The ground where a bone is about to land. */
    private static void showRing(ServerLevel level, Vec3 ground, double radius) {
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            WarningParticles.send(level, ParticleTypes.CRIT, ground.x + Math.cos(angle) * radius, ground.y + 0.1,
                    ground.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Hovers and lets small bones rain: one where its target is going, one beside it, and so on. */
    private void tickBones(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            boneFalls.clear();
            playSound(BoneVultureModule.CRY, 1.6F, 0.8F);
        }
        setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < 10 ? 0.06 : 0, 0));
        int ticks = tick - BONES.windUp() + BONE_SHOWS_FOR;
        if (target != null && ticks >= 0 && ticks % BONES_EVERY == 0 && ticks / BONES_EVERY < 5) {
            Vec3 place = ahead(target, BONE_SHOWS_FOR);
            if (ticks / BONES_EVERY % 2 == 1) {
                // To the side of the way it runs, never back towards it.
                Vec3 way = place.subtract(target.position()).multiply(1, 0, 1);
                Vec3 side = way.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, random.nextFloat() * 360) : way.normalize().yRot(Mth.HALF_PI);
                place = place.add(side.scale(random.nextBoolean() ? BESIDE : -BESIDE));
            }
            boneFalls.put(clip(place.add(0, 1, 0), place.subtract(0, DROPS_FROM, 0)), tick + BONE_SHOWS_FOR);
        }
        boneFalls.forEach((place, lands) -> {
            if (tick < lands && tick % 3 == 0) {
                showRing(level, place, BONES.reach());
            }
            if (tick == lands - BONE_FALLS_FOR) {
                level.addFreshEntity(new GreatBone(level, this, clip(place.add(0, 0.2, 0), place.add(0, BONES_FALL_FROM, 0)), true));
                playSound(BoneVultureModule.LETS_GO, 0.8F, 1.4F);
            }
        });
        boneFalls.values().removeIf(lands -> tick > lands + 2);
    }

    /** The middles of the rings that show where its small bones are about to land. */
    public Collection<Vec3> bonePlaces() {
        return currentAttack() == BONES ? List.copyOf(boneFalls.keySet()) : List.of();
    }

    /** Called by a small bone as it hits the ground. */
    void smallBoneLands(GreatBone bone) {
        strikeAround(bone.position(), BONES.reach(), BONES);
    }

    /** Called by its bone as that hits the ground. */
    void boneLands(ServerLevel level, GreatBone bone) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                bone.getX(), bone.getY() + 0.2, bone.getZ(), 30, 0.6, 0.2, 0.6, 0.1);
        nextStrike();
        strikeAround(bone.position(), DROP.reach(), DROP);
    }

    /** Called by its bone when somebody has taken that. It drops everything and comes down there. */
    void boneTaken(Vec3 place) {
        if (isAlive() && !isOpen()) {
            stopAttack();
            getNavigation().stop();
            swooping = false;
            bonePlace = place;
            greedyTicks = 0;
            playSound(BoneVultureModule.CRY, 2, 1.3F);
        }
    }

    /** Flies to where its bone was, and once it is there it has eyes for nothing else. */
    private void getBoneBack(Vec3 place) {
        Vec3 to = place.subtract(position());
        if (to.length() < 1.5 || ++greedyTicks > GREEDY_FOR) {
            bonePlace = null;
            setDeltaMovement(Vec3.ZERO);
            open(GNAWING);
        } else {
            setDeltaMovement(to.normalize().scale(GREEDY_SPEED));
            lookAt(EntityAnchorArgument.Anchor.FEET, place);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SWOOP) {
            Targets.lift(victim, THROWS_UP);
        }
    }

    // Flying

    /** It stays up while it fights and while it is on its way somewhere, but not after a swoop, and not while it is open. */
    private boolean keepsUp() {
        if (isOpen() || isDeadOrDying()) {
            return false;
        }
        Attack attack = currentAttack();
        if (attack == SWOOP) {
            return attackTicks() < SWOOP.windUp() + SWOOP.active();
        }
        return bonePlace != null || attack == DROP || attack == BONES || attack == null && getNavigation().isInProgress();
    }

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel) {
            setNoGravity(keepsUp());
            if (bonePlace != null && isAlive()) {
                getBoneBack(bonePlace);
            }
        } else {
            flightBefore = flight;
            flight = Math.clamp(flight + (onGround() ? -0.2F : 0.2F), 0, 1);
        }
        super.aiStep();
        if (!level().isClientSide() && !onGround() && !isOpen()) {
            if (!isNoGravity() && getDeltaMovement().y < 0) {
                // Glides down to land.
                setDeltaMovement(getDeltaMovement().multiply(1, 0.7, 1));
            }
            if (tickCount % 16 == 0 && currentAttack() == null) {
                playSound(BoneVultureModule.WINGS, 0.4F, 1);
            }
        }
    }

    @Override
    protected boolean omnidirectionalAirMover() {
        return isNoGravity();
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    /** Client: how much it is flying in this frame, 0 to 1. */
    public float flight(float partialTicks) {
        return flightBefore + (flight - flightBefore) * partialTicks;
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}
