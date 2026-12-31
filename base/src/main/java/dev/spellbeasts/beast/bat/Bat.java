package dev.spellbeasts.beast.bat;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.WingControl;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A great cave bat. It never lands: it circles low, screams along a straight line and rakes you with its feet as it comes through.
 * Its attacks lead into each other. The clap of its wings throws you to where a shriek reaches you, and a shriek that hits you
 * leaves you slow just as it dives.
 *
 * <p><b>Its trick is its own voice.</b> A shriek that finds nobody and meets a wall close by comes straight back into its ears:
 * it falls out of the air, open. So get a pillar between you, or lure it to a wall and step aside.
 *
 * <p>A rare one screams three times in one breath, and what misses you bounces off the walls. And it climbs over your head,
 * shuts its wings and drops on you with its hooks.
 */
public final class Bat extends BeastEntity {
    static final Attack SHRIEK = new Attack("shriek", 26, 10, 22, 15, 12);
    static final Attack SWOOP = new Attack("swoop", 20, 16, 20, 14, 13);
    static final Attack CLAP = new Attack("clap", 12, 5, 15, 2.6F, 9);
    /** Three screams, each {@link #BREATH} ticks after the last. */
    static final Attack ECHO = new Attack("echo", 30, 30, 24, 16, 11);
    /** A scream so wide that it is a cloud, for as long as its breath lasts. */
    static final Attack WAIL = new Attack("wail", 22, 26, 20, 6.5F, 8);
    /** Only a rare one has this. */
    static final Attack DROP = new Attack("drop", 34, 14, 30, 2.2F, 18);

    /** Blocks a tick, about as fast as a sprinting player. */
    private static final double FLIGHT_SPEED = 5.8 / 20;
    private static final double SWOOP_SPEED = 0.95;
    private static final double DROP_SPEED = 1.15;
    private static final double CIRCLE = 6;
    /** Above its target's feet: low enough that a sword gets there. */
    private static final double HEIGHT = 1.6;
    private static final double DROPS_FROM = 6;

    /** Blocks a tick that a scream travels, and how wide it is beside its line: at the mouth, and more with every block. */
    private static final double SOUND_SPEED = 2.2;
    private static final double SCREAM_WIDTH = 0.35;
    private static final double SCREAM_SPREAD = 0.045;
    private static final int BREATH = 10;
    /** Sound is fast, so its aim is fixed earlier than {@link #AIM_LOCK}: there has to be time to get out of the line. */
    private static final int HEARD = 9;
    private static final int DIVE_LOCK = 8;
    /** A wall at most this far off throws the scream back at it. */
    static final double WALL_WITHIN = 8;
    private static final int DEAFENED = 60;
    private static final int SLOWED = 40;
    private static final double CLAP_THROW = 0.95;
    /** It does each of its three greater attacks at most this often, in ticks. */
    private static final int GREAT_PAUSE = 180;
    private static final float WAIL_ANGLE = 60;
    /** Degrees a tick that the wail follows its target: whoever flies or runs round it gets out of it. */
    private static final float WAIL_TURNS = 2;

    private static final ParticleOptions SOUND = new DustParticleOptions(0xFFD9A8, 1);
    private static final ParticleOptions RARE_SOUND = new DustParticleOptions(0x6FF0E4, 1);

    /** It goes on at once: its last attack has set up the next one. */
    private boolean presses;
    /** Weak: whether it has just dived for the second time. */
    private boolean divedTwice;

    private Vec3 way = Vec3.ZERO;
    private Vec3 target = Vec3.ZERO;
    private boolean moving;
    private boolean isAimed;
    private @Nullable Scream scream;

    /** A scream on its way: where its front is, and how far it has come. */
    private static final class Scream {
        private Vec3 at;
        private Vec3 way;
        private double travelled;
        private boolean bounced;
        private boolean hit;

        private Scream(Vec3 at, Vec3 way) {
            this.at = at;
            this.way = way;
        }
    }

    public Bat(EntityType<? extends Bat> type, Level level) {
        super(type, level);
        moveControl = new WingControl<>(this, FLIGHT_SPEED, 25);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level);
        flying.setCanFloat(true);
        return flying;
    }

    // What it does next

    /**
     * Whoever comes close is clapped away, and the shriek that then finds them slows them for the dive. It dives rather at
     * those who stay near, and screams at those who keep away. A rare one drops on whoever stands there and waits.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity prey, double distance) {
        if (!hasLineOfSight(prey)) {
            return null;
        }
        if (presses) {
            return distance < 11 ? SWOOP : null;
        }
        boolean canDoMore = lastAttack() != null && distance < 11;
        return choose()
                .add(distance < CLAP.reach() && Math.abs(prey.getY() - getY()) < 2.5, CLAP, isCrowded() ? 8 : 4)
                .add(distance < 12, SHRIEK, lastAttack() == CLAP ? 9 : distance > 5 ? 4 : 2)
                .add(distance < 11, SWOOP, distance > 5 ? 2 : 3)
                .add(canDoMore && hasRested(ECHO, GREAT_PAUSE), ECHO, isKeptAway() ? 7 : 4)
                .add(canDoMore && distance < WAIL.reach() && hasRested(WAIL, GREAT_PAUSE), WAIL, isCrowded() ? 7 : 4)
                .add(canDoMore && isRare() && hasRested(DROP, GREAT_PAUSE) && headroom(prey) >= 3.5, DROP, isCrowded() ? 7 : 4)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return presses ? 2 : attack == CLAP ? 14 : 26;
    }

    @Override
    protected void moveInFight(LivingEntity prey, double distance) {
        if (tickCount % 8 != 0) {
            return;
        }
        Vec3 out = position().subtract(prey.position()).multiply(1, 0, 1).normalize();
        // The other way round every few seconds, so that nobody can just turn on the spot.
        float turn = (tickCount / 90 + getId()) % 2 == 0 ? 0.9F : -0.9F;
        Vec3 next = prey.position().add(out.yRot(turn).scale(CIRCLE));
        getNavigation().moveTo(next.x, prey.getY() + Math.min(HEIGHT, headroom(prey)), next.z, 1);
    }

    /** How high above its prey's feet there is room for it, up to {@link #DROPS_FROM}. */
    private double headroom(LivingEntity prey) {
        Vec3 eyes = prey.getEyePosition();
        Vec3 up = clip(eyes, eyes.add(0, DROPS_FROM, 0)).getLocation();
        return Math.max(0.5, up.y - prey.getY() - getBbHeight());
    }

    private BlockHitResult clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    /** It gets everywhere, but it has to see you. */
    @Override
    protected boolean canReach(LivingEntity prey) {
        return hasLineOfSight(prey) || super.canReach(prey);
    }

    // Attacks

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            moving = false;
            isAimed = false;
            presses = false;
            scream = null;
        }
        if (attack == SHRIEK || attack == ECHO) {
            tickScreams(level, attack, tick);
        } else if (attack == SWOOP) {
            tickSwoop(level, tick);
        } else if (attack == CLAP) {
            tickClap(level, tick);
        } else if (attack == WAIL) {
            tickWail(level, tick);
        } else {
            tickDrop(level, tick);
        }
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP ? DIVE_LOCK + distance / SWOOP_SPEED : attack == SHRIEK || attack == ECHO ? HEARD + distance / SOUND_SPEED : 0;
    }

    /** Keeps facing where it will scream or dive, so that one can see it. */
    @Override
    protected float turnSpeed() {
        return isAimed ? 0 : super.turnSpeed();
    }

    /** Hangs in the air and draws breath. The aim is fixed when its ears are widest, and then the sound runs along that line. */
    private void tickScreams(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            playSound(BatModule.BREATH, 1.6F, attack == ECHO ? 0.8F : 1);
        }
        hover();
        ParticleOptions sound = isRare() ? RARE_SOUND : SOUND;
        int since = tick - attack.windUp();
        if (since < -HEARD && tick % 3 == 0) {
            Vec3 mouth = mouth();
            WarningParticles.send(level, sound, mouth.x, mouth.y, mouth.z, 2, 0.3, 0.3, 0.3, 0);
        }
        int breath = attack == ECHO ? BREATH : attack.length();
        if (since >= -HEARD && since < attack.active() - HEARD && Math.floorMod(since + HEARD, breath) == 0) {
            LivingEntity prey = getTarget();
            way = prey == null ? aim() : aimedPlace(attack, prey).add(0, prey.getBbHeight() * 0.6, 0).subtract(mouth()).normalize();
            isAimed = true;
            turnAim(mouth().add(way.scale(8)), 90);
            // The line it will take, for whoever looks closely.
            for (int i = 1; i < 8; i++) {
                Vec3 at = mouth().add(way.scale(i));
                WarningParticles.send(level, sound, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        if (since >= 0 && since < attack.active() && since % breath == 0) {
            nextStrike();
            scream = new Scream(mouth(), way);
            playSound(BatModule.SHRIEK, 2, attack == ECHO ? 1.1F + since * 0.01F : 1);
        }
        if (scream != null) {
            travel(level, attack, scream, sound);
        }
    }

    private void travel(ServerLevel level, Attack attack, Scream sound, ParticleOptions particle) {
        Vec3 end = sound.at.add(sound.way.scale(SOUND_SPEED));
        BlockHitResult wall = clip(sound.at, end);
        boolean meetsWall = wall.getType() != HitResult.Type.MISS;
        end = wall.getLocation();
        double length = end.distanceTo(sound.at);
        double width = SCREAM_WIDTH + SCREAM_SPREAD * sound.travelled;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(sound.at, end).inflate(width + 0.2), this::mayStrike)) {
            AABB body = victim.getBoundingBox().inflate(width);
            if (body.contains(sound.at) || body.clip(sound.at, end).isPresent()) {
                // Not from its body: off a wall the sound comes from somewhere else.
                sound.hit |= sound.bounced ? strike(victim, attack, strikeSource()) : strike(victim, attack);
            }
        }
        ring(level, particle, sound.at.lerp(end, 0.5), sound.way, width);
        ring(level, particle, end, sound.way, width);
        sound.travelled += length;
        sound.at = end;
        if (sound.hit || sound.travelled > attack.reach()) {
            scream = null;
        } else if (meetsWall) {
            Direction face = wall.getDirection();
            // It skims along floors and ceilings.
            boolean upright = face.getAxis().isHorizontal();
            if (upright && !sound.bounced && sound.travelled <= WALL_WITHIN) {
                comesBack(level, end);
            } else if (attack == ECHO && !sound.bounced) {
                sound.bounced = true;
                Vec3 normal = face.getUnitVec3();
                sound.way = sound.way.subtract(normal.scale(2 * sound.way.dot(normal)));
                sound.at = end.add(normal.scale(0.05));
                level.playSound(null, end.x, end.y, end.z, BatModule.BOUNCE, getSoundSource(), 1, 1);
            } else {
                scream = null;
            }
        }
    }

    /** The trick: it hears itself. */
    private void comesBack(ServerLevel level, Vec3 from) {
        scream = null;
        level.playSound(null, from.x, from.y, from.z, BatModule.BOUNCE, getSoundSource(), 1.5F, 0.8F);
        Vec3 back = getEyePosition().subtract(from);
        for (int i = 0; i < 4; i++) {
            ring(level, isRare() ? RARE_SOUND : SOUND, from.add(back.scale(i / 4.0)), back.normalize(), 0.7 - 0.12 * i);
        }
        open(DEAFENED);
    }

    /** A ring of sound across its way. */
    private static void ring(ServerLevel level, ParticleOptions particle, Vec3 middle, Vec3 way, double radius) {
        Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(way);
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI / 5;
            Vec3 at = middle.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            WarningParticles.send(level, particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    private Vec3 mouth() {
        return getEyePosition().add(aim().scale(0.5));
    }

    /** Rises, fixes its aim and comes through you in a straight line. */
    private void tickSwoop(ServerLevel level, int tick) {
        int windUp = SWOOP.windUp();
        if (tick == 0) {
            playSound(BatModule.CHATTER, 1.5F, 1);
        }
        if (tick < windUp) {
            setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < windUp / 2 ? 0.07 : 0, 0));
        }
        if (tick == windUp - DIVE_LOCK) {
            LivingEntity prey = getTarget();
            target = prey == null ? position().add(aim().scale(6)) : aimedPlace(SWOOP, prey).add(0, 0.5, 0);
            isAimed = true;
            turnAim(target, 90);
        } else if (tick == windUp) {
            way = target.subtract(position()).normalize().scale(SWOOP_SPEED);
            moving = true;
            playSound(BatModule.WINGS, 1.5F, 1);
        }
        if (SWOOP.isActive(tick) && moving) {
            if (getY() <= target.y) {
                way = new Vec3(way.x, Math.max(0, way.y), way.z);
            }
            setDeltaMovement(way);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.35, 0.2, 0.35), this::mayStrike)) {
                strike(victim, SWOOP);
            }
            if (horizontalCollision) {
                moving = false;
            }
        } else if (tick > windUp) {
            hover();
        }
        if (tick == SWOOP.length() - 1) {
            divedTwice = isWeak() && !divedTwice;
            if (divedTwice) {
                // Badly hurt, it turns round and comes again at once.
                presses = true;
            }
        }
    }

    /** Both wings at once, on whoever has come too close. It throws them to where it wants them. */
    private void tickClap(ServerLevel level, int tick) {
        hover();
        if (tick == CLAP.windUp()) {
            playSound(BatModule.CLAP, 1.5F, 1);
            Vec3 at = mouth().add(aim());
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.3, at.z, 12, 0.3, 0.3, 0.3, 0.12);
        }
        if (CLAP.isActive(tick)) {
            strikeInFront(CLAP, 130);
        }
    }

    /** Its mouth stays open, and the sound fills everything in front of it. */
    private void tickWail(ServerLevel level, int tick) {
        hover();
        ParticleOptions sound = isRare() ? RARE_SOUND : SOUND;
        if (tick == 0) {
            playSound(BatModule.BREATH, 1.6F, 0.6F);
        } else if (tick == WAIL.windUp()) {
            playSound(BatModule.SHRIEK, 2, 0.6F);
        }
        if (tick < WAIL.windUp()) {
            // Two lines where the edges of it will be.
            for (int side = -1; side <= 1; side += 2) {
                Vec3 at = mouth().add(edgeOfWail(side).scale(WAIL.reach() * (tick % 6 + 1) / 6));
                WarningParticles.send(level, sound, at.x, at.y - 0.6, at.z, 1, 0, 0, 0, 0);
            }
        } else if (WAIL.isActive(tick)) {
            // Three rings of sound run through the cone one behind the other.
            for (int i = 0; i < 3; i++) {
                double out = 1 + (tick + i * 3) % 9 * 0.65;
                ring(level, sound, mouth().add(aim().scale(out)), aim(), out * Math.tan(Math.toRadians(WAIL_ANGLE / 2)));
            }
            if (getTarget() != null) {
                turnAim(getTarget().position(), WAIL_TURNS);
            }
            strikeInFront(WAIL, WAIL_ANGLE);
        }
    }

    private Vec3 edgeOfWail(int side) {
        return aim().yRot((float) Math.toRadians(side * WAIL_ANGLE / 2));
    }

    /** Climbs until it is over its prey, marks the place, and falls on it with both hooks. They stick in the ground for a while. */
    private void tickDrop(ServerLevel level, int tick) {
        int windUp = DROP.windUp();
        LivingEntity prey = getTarget();
        if (tick == 0) {
            playSound(BatModule.CHATTER, 1.5F, 0.7F);
        }
        if (tick < windUp - AIM_LOCK) {
            if (prey != null) {
                Vec3 to = prey.position().add(0, headroom(prey), 0).subtract(position());
                setDeltaMovement(to.lengthSqr() > 0.25 ? to.normalize().scale(Math.min(0.5, to.length() * 0.3)) : to.scale(0.3));
            }
        } else if (tick < windUp) {
            setDeltaMovement(Vec3.ZERO);
            if (tick == windUp - AIM_LOCK) {
                target = clip(position(), position().subtract(0, 16, 0)).getLocation();
                playSound(BatModule.BREATH, 1.5F, 1.5F);
            }
        } else if (DROP.isActive(tick)) {
            if (tick == windUp) {
                moving = true;
                playSound(BatModule.WINGS, 1.5F, 0.7F);
            }
            if (moving) {
                setDeltaMovement(0, -DROP_SPEED, 0);
                if (onGround() || getY() <= target.y + 0.1 || tick == windUp + DROP.active() - 1) {
                    moving = false;
                    setDeltaMovement(Vec3.ZERO);
                    playSound(BatModule.THUD, 1.5F, 1);
                    BlockState ground = level.getBlockState(BlockPos.containing(position()).below());
                    if (!ground.isAir()) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 40, 1, 0.1, 1, 0.1);
                    }
                    strikeAround(position(), DROP.reach(), DROP);
                }
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        if (tick >= windUp - AIM_LOCK && (tick < windUp || moving) && tick % 2 == 0) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8;
                WarningParticles.send(level, RARE_SOUND, target.x + Math.cos(angle) * DROP.reach(), target.y + 0.1,
                        target.z + Math.sin(angle) * DROP.reach(), 1, 0, 0, 0, 0);
            }
        }
    }

    private void hover() {
        setDeltaMovement(getDeltaMovement().scale(0.6));
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SHRIEK || attack == ECHO || attack == WAIL) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED, 1), this);
            if (attack == SHRIEK) {
                presses = true;
            }
        } else if (attack == CLAP) {
            toss(victim, victim.position().subtract(position()), CLAP_THROW);
        }
    }

    // Flying

    @Override
    public void aiStep() {
        if (!level().isClientSide()) {
            // Deaf or dead, it falls.
            setNoGravity(!isOpen() && !isDeadOrDying());
            if (isNoGravity() && currentAttack() == null) {
                setDeltaMovement(getDeltaMovement().multiply(1, 0.85, 1));
            }
        }
        super.aiStep();
        if (!level().isClientSide() && tickCount % 12 == 0 && isNoGravity() && currentAttack() == null) {
            playSound(BatModule.WINGS, 0.35F, 1.3F);
        }
    }

    @Override
    protected boolean omnidirectionalAirMover() {
        return isNoGravity();
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    // Sounds

    @Override
    public int getAmbientSoundInterval() {
        return 120;
    }
}
