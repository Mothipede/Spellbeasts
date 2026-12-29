package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.beast.Attack;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A quill of a {@link Rattlequill}. It flies in an arc, stays in the ground like an arrow, and flies back to its beast when it
 * is called. While it stands, a player pulls it out by walking over it. A quill that moves hurts, one that stands is harmless.
 */
public final class RattlequillSpine extends Projectile {
    static final float SIZE = 0.35F;
    /** How much faster it falls with every tick, in blocks a tick. */
    static final double GRAVITY = 0.06;
    private static final double RETURN_SPEED = 0.9;
    /** So much wider than it looks on its way back, on each side. In the air the game allows an arrow as much. */
    private static final double RETURN_MARGIN = 0.2;
    /** Longer than a beast needs for all its attacks. If it can't get at anyone for so long, it grows new ones. */
    private static final int LIFETIME = 600;
    private static final int VISIBLE_FROM = 48;
    static final DustParticleOptions DUST = new DustParticleOptions(0xE86A8C, 1);

    /** What it is doing. Clients are sent the number. */
    private enum State { FLYING, STANDING, TREMBLING, RETURNING }

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(RattlequillSpine.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> DATA_LONG = SynchedEntityData.defineId(RattlequillSpine.class, EntityDataSerializers.BOOLEAN);

    /** Client: how long ago it hit the ground. */
    public final AnimationState sticking = new AnimationState();

    /** The attack it belongs to. Server only, like everything below. */
    private @Nullable Attack attack;
    /** Where it will come down, if that has to be shown. */
    private @Nullable Vec3 mark;
    /** It has hit someone and only falls to the ground now. */
    private boolean isSpent;
    private int ticksLeft = LIFETIME;

    public RattlequillSpine(EntityType<? extends RattlequillSpine> type, Level level) {
        super(type, level);
    }

    /**
     * Shoots one in an arc.
     *
     * @param to    where it comes down if nothing is in its way
     * @param ticks how long it takes to get there
     * @param marks whether that place is shown on the ground
     * @param isLong whether it is one of the long ones of a rare beast
     */
    static RattlequillSpine shoot(ServerLevel level, Rattlequill beast, Attack attack, Vec3 from, Vec3 to, int ticks, boolean marks,
                                  boolean isLong) {
        RattlequillSpine quill = new RattlequillSpine(RattlequillModule.SPINE, level);
        quill.setOwner(beast);
        quill.attack = attack;
        quill.entityData.set(DATA_LONG, isLong);
        quill.mark = marks ? to : null;
        quill.snapTo(from.x, from.y, from.z);
        // It falls by one, two, three ... times the gravity, and that together has to be made up for.
        Vec3 way = to.subtract(from).scale(1.0 / ticks).add(0, GRAVITY * (ticks + 1) / 2, 0);
        quill.setDeltaMovement(way);
        quill.pointAlong(way);
        level.addFreshEntity(quill);
        return quill;
    }

    private State state() {
        return State.values()[entityData.get(DATA_STATE)];
    }

    private void setState(State state) {
        entityData.set(DATA_STATE, state.ordinal());
        // Place and speed have changed with it, and clients shouldn't have to wait for them.
        needsSync = true;
    }

    /** Whether it is one of the long quills of a rare beast. It only looks longer. Works on both sides. */
    public boolean isLong() {
        return entityData.get(DATA_LONG);
    }

    /** Whether it is in the ground, where a player can pull it out. Works on both sides. */
    public boolean isStanding() {
        return state() == State.STANDING || state() == State.TREMBLING;
    }

    /** Whether its beast is calling it. Works on both sides. */
    public boolean isCalled() {
        return state() == State.TREMBLING || state() == State.RETURNING;
    }

    /** Whether it trembles in the ground. Works on both sides. */
    public boolean isTrembling() {
        return state() == State.TREMBLING;
    }

    /** Its beast begins to call it. One that is still in the air by now goes on. */
    void tremble() {
        if (isStanding()) {
            setState(State.TREMBLING);
        }
    }

    /** Flies to its beast in a straight line, through whoever is in between. */
    void comeBack(Attack call, Vec3 goal) {
        attack = call;
        Vec3 way = goal.subtract(position()).normalize().scale(RETURN_SPEED);
        setDeltaMovement(way);
        pointAlong(way);
        setState(State.RETURNING);
    }

    // Every tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            // The same way as on the server. Only that one knows what the quill hits.
            if (state() == State.FLYING) {
                fall();
            }
            if (!isStanding()) {
                setPos(position().add(getDeltaMovement()));
            }
            return;
        }
        // A beast that was unloaded or caught isn't alive either.
        if (--ticksLeft <= 0 || !(getOwner() instanceof Rattlequill beast) || !beast.isAlive()) {
            discard();
            return;
        }
        switch (state()) {
            case FLYING -> fly((ServerLevel) level());
            case RETURNING -> flyBack((ServerLevel) level(), beast);
            default -> loosen();
        }
    }

    private void fly(ServerLevel level) {
        fall();
        if (mark != null && tickCount % 3 == 0) {
            level.sendParticles(DUST, mark.x, mark.y + 0.1, mark.z, 2, 0.12, 0, 0.12, 0);
        }
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() == HitResult.Type.MISS) {
            setPos(position().add(getDeltaMovement()));
        } else {
            onHit(hit);
        }
    }

    private void fall() {
        Vec3 way = getDeltaMovement().subtract(0, GRAVITY, 0);
        setDeltaMovement(way);
        pointAlong(way);
    }

    /** Somebody has dug away what it stood in. */
    private void loosen() {
        // The game asks the same for arrows. The hitbox itself begins just above the ground.
        if (tickCount % 10 == 0 && level().noCollision(new AABB(position(), position()).inflate(0.06))) {
            setDeltaMovement(Vec3.ZERO);
            isSpent = true;
            setState(State.FLYING);
        }
    }

    private void flyBack(ServerLevel level, Rattlequill beast) {
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        for (Entity victim : level.getEntities(this, getBoundingBox().expandTowards(getDeltaMovement()).inflate(1), beast::mayPrick)) {
            if (victim.getBoundingBox().inflate(RETURN_MARGIN).clip(from, to).isPresent()) {
                beast.prick((LivingEntity) victim, this, attack);
            }
        }
        boolean isHome = beast.getBoundingBox().inflate(0.3).contains(to);
        // Half a block up, so that it gets out of the ground where that isn't flat.
        boolean isBlocked = level.clip(new ClipContext(from.add(0, 0.5, 0), to.add(0, 0.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        if (isHome || isBlocked) {
            playSound(RattlequillModule.STICK, 0.5F, 1.4F);
            discard();
        } else {
            setPos(to);
        }
    }

    // What it hits

    /** On the server only, and nothing that its beast wouldn't hurt: it flies past villagers and pets. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        return !isSpent && getOwner() instanceof Rattlequill beast && beast.mayPrick(entity) && super.canHitEntity(entity);
    }

    /** Whether that hurts or a shield stops it, it drops to the ground there, so that it can be pulled out like the others. */
    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (getOwner() instanceof Rattlequill beast) {
            beast.prick((LivingEntity) hit.getEntity(), this, attack);
        }
        isSpent = true;
        setDeltaMovement(Vec3.ZERO);
        setPos(hit.getLocation());
        needsSync = true;
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        playSound(RattlequillModule.STICK, 0.6F, 0.9F + getRandom().nextFloat() * 0.2F);
        if (getOwner() instanceof Rattlequill beast && beast.isHelper()) {
            // Nobody calls these back, and nobody has to pull them out.
            discard();
            return;
        }
        // Not inside the block, where it would be dark.
        setPos(hit.getLocation().subtract(getDeltaMovement().normalize().scale(0.05)));
        setDeltaMovement(Vec3.ZERO);
        mark = null;
        setState(State.STANDING);
    }

    /** The game calls this for everything that a player walks into, as for arrows. */
    @Override
    public void playerTouch(Player player) {
        if (player instanceof ServerPlayer && isStanding() && isAlive() && getOwner() instanceof Rattlequill beast) {
            beast.quillPulled(this);
            // Shows it flying into the player, like an item.
            ((ServerLevel) level()).getChunkSource().sendToTrackingPlayers(this, new ClientboundTakeItemEntityPacket(getId(), player.getId(), 1));
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY(0.5), getZ(), 4, 0.1, 0.1, 0.1, 0.1);
            discard();
        }
    }

    // Appearance

    /** As mobs count it, with the tip ahead. The game counts arrows the other way round. */
    private void pointAlong(Vec3 way) {
        setYRot((float) Math.toDegrees(Mth.atan2(-way.x, way.z)));
        setXRot((float) Math.toDegrees(-Mth.atan2(way.y, way.horizontalDistance())));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STATE.equals(accessor) && state() == State.STANDING) {
            sticking.start(tickCount);
        }
    }

    /** Things this small usually vanish long before the beast does. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < VISIBLE_FROM * VISIBLE_FROM;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, State.FLYING.ordinal());
        builder.define(DATA_LONG, false);
    }
}
