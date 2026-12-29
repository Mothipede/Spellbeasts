package dev.spellbeasts.beast.rockbeetle;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A stone of the Gritbeetle: either it flies straight, or it hangs from the ceiling for a moment and falls. It looks like the
 * block it came from, but takes and leaves none. Server and client move it the same way, from the direction it is sent with.
 */
public final class BeetleStone extends Entity {
    static final float SMALL = 0.45F;
    /** One that falls is as big as a block, nearly. */
    static final float BIG = 0.9F;
    /** Blocks a tick. */
    static final double SPEED = 0.9;
    /** How long one from the ceiling shakes before it falls. With the fall itself this is the time to get away. */
    static final int HANGS = 20;
    /** How far around the place where it lands it hurts. */
    static final double LANDS_WITHIN = 1.2;
    private static final double GRAVITY = 0.08;
    /** It hits this much beside itself. */
    private static final double WIDE = 0.1;
    private static final int LONGEST_FALL = 60;

    private BlockState stone = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    /** Its way in a tick, or zero for one that falls. */
    private Vec3 path = Vec3.ZERO;
    private double fallSpeed;

    // Server only.
    private @Nullable RockBeetle thrower;
    private @Nullable Attack attack;
    private double waysLeft;
    /** The ground below one that falls. */
    private double ground;

    public BeetleStone(EntityType<? extends BeetleStone> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Sends one off along the ground. @param way its direction, one block long */
    static void fling(ServerLevel level, RockBeetle thrower, Attack attack, BlockState stone, Vec3 from, Vec3 way) {
        BeetleStone flying = make(level, thrower, attack, stone);
        flying.path = way.scale(SPEED);
        flying.waysLeft = attack.reach();
        flying.setPos(from);
        flying.setDeltaMovement(flying.path);
        level.addFreshEntity(flying);
    }

    /** Loosens one above this place on the ground. @param height how far up it hangs, in blocks */
    static void drop(ServerLevel level, RockBeetle thrower, Attack attack, BlockState stone, Vec3 ground, double height) {
        BeetleStone falling = make(level, thrower, attack, stone);
        falling.ground = ground.y;
        falling.setPos(ground.add(0, height, 0));
        level.addFreshEntity(falling);
    }

    private static BeetleStone make(ServerLevel level, RockBeetle thrower, Attack attack, BlockState stone) {
        BeetleStone made = new BeetleStone(RockBeetleModule.STONE, level);
        made.thrower = thrower;
        made.attack = attack;
        made.stone = stone;
        return made;
    }

    /** Whether it comes from above. Works on both sides. */
    public boolean falls() {
        return path.equals(Vec3.ZERO);
    }

    public BlockState stone() {
        return stone;
    }

    /** How far it has turned, or in which direction it shakes, in radians. */
    public float turned(float partialTicks) {
        float age = tickCount + partialTicks;
        return !falls() ? age * 0.6F : age < HANGS ? Mth.sin(age * 2.6F) * 0.05F : 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel && (thrower == null || !thrower.isAlive())) {
            discard();
        } else if (falls()) {
            tickFalling();
        } else {
            tickFlying();
        }
    }

    private void tickFlying() {
        Vec3 next = position().add(path);
        Vec3 up = new Vec3(0, SMALL / 2, 0);
        boolean isStopped = level().clip(new ClipContext(position().add(up), next.add(up), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        if (!isStopped) {
            setPos(next);
        }
        if (level() instanceof ServerLevel level) {
            waysLeft -= SPEED;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WIDE).expandTowards(path.reverse()))) {
                isStopped |= thrower.stoneHits(victim, this, attack);
            }
            if (isStopped || waysLeft <= 0) {
                burst(level, 8);
            }
        }
    }

    private void tickFalling() {
        if (tickCount < HANGS) {
            if (level() instanceof ServerLevel level && tickCount % 2 == 0) {
                warn(level);
            }
            return;
        }
        fallSpeed += GRAVITY;
        if (!(level() instanceof ServerLevel level)) {
            // The server says where it ends.
            setPos(position().subtract(0, fallSpeed, 0));
            return;
        }
        setPos(getX(), Math.max(ground, getY() - fallSpeed), getZ());
        if (tickCount % 2 == 0) {
            warn(level);
        }
        if (getY() <= ground || tickCount > HANGS + LONGEST_FALL) {
            thrower.stoneLands(this, attack);
            burst(level, 40);
        }
    }

    /** Grit trickles down, and marks the ground as wide as it will hurt. */
    private void warn(ServerLevel level) {
        BlockParticleOption grit = new BlockParticleOption(ParticleTypes.BLOCK, stone);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, stone), getX(), getY(), getZ(), 2, 0.3, 0, 0.3, 0);
        for (int i = 0; i < 8; i++) {
            double angle = (i + (tickCount % 4) / 4.0) * Mth.TWO_PI / 8;
            WarningParticles.send(level, grit, getX() + Math.cos(angle) * LANDS_WITHIN, ground + 0.1, getZ() + Math.sin(angle) * LANDS_WITHIN,
                    1, 0, 0, 0, 0);
        }
    }

    private void burst(ServerLevel level, int amount) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone), getX(), getY() + 0.2, getZ(), amount, 0.25, 0.15, 0.25, 0.1);
        playSound(RockBeetleModule.CRACK, falls() ? 1.2F : 0.6F, falls() ? 0.7F : 1.1F);
        discard();
    }

    /** What a block that it bit off or shook loose looks like as a stone. */
    static BlockState lookOf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) && !state.hasBlockEntity() ? state : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, entity, Block.getId(stone));
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        stone = Block.stateById(packet.getData());
        path = getDeltaMovement();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    // Never saved, see RockBeetleModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
