package dev.spellbeasts.beast.anvilback;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoveSimulationType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The stone an Anvilback or Grandmother Shell rolls: comes up out of the ground, rolls in a straight line and falls
 * apart. Takes and leaves no blocks. Server and client move it the same way, from the direction it is sent with.
 */
public final class Boulder extends Entity {
    public static final float SIZE = 0.9F;
    /** How long it takes to come out of the ground, at the end of the wind-up. */
    public static final int RISES_IN = 6;
    private static final double SPEED = Anvilback.BOULDER.reach() / Anvilback.BOULDER.active();
    /** How far down it looks for stone, for example under the sand of a desert. */
    private static final int DEPTH = 6;

    private BlockState stone = Blocks.STONE.defaultBlockState();
    /** Its direction and speed along the ground. The game's own movement stops at the first obstacle. */
    private Vec3 path = Vec3.ZERO;
    /** Server only, like the next one. */
    private @Nullable LivingEntity thrower;
    /** Hurts whoever it rolls into, and says whether that stops it. */
    private Predicate<LivingEntity> onHit = victim -> false;

    // For the renderer: how far it has rolled, now and a tick ago.
    private float rolled;
    private float rolledBefore;

    public Boulder(EntityType<? extends Boulder> type, Level level) {
        super(type, level);
    }

    /**
     * Brings one up in front of the thrower.
     *
     * @param onHit hurts whoever it rolls into, and says whether that stops it
     * @return false if there is no room
     */
    public static boolean raise(ServerLevel level, LivingEntity thrower, Vec3 aim, Predicate<LivingEntity> onHit) {
        Boulder boulder = new Boulder(AnvilbackModule.BOULDER, level);
        Vec3 at = thrower.position().add(aim.scale(thrower.getBbWidth() / 2 + SIZE));
        boulder.setPos(at);
        if (!level.noCollision(boulder)) {
            // The ground may rise in front of it.
            boulder.setPos(at.add(0, 1, 0));
            if (!level.noCollision(boulder)) {
                return false;
            }
        }
        boulder.thrower = thrower;
        boulder.onHit = onHit;
        boulder.stone = stoneBelow(level, boulder.blockPosition());
        boulder.path = aim.scale(SPEED);
        boulder.setDeltaMovement(boulder.path);
        boulder.playSound(boulder.stone.getSounds(level).breakSound(), 1, 0.6F);
        return level.addFreshEntity(boulder);
    }

    /** How long one takes to roll this far, after it has come up. */
    public static double ticksFor(double distance) {
        return distance / SPEED;
    }

    /** The first real stone in the ground here, so that it is terracotta in the badlands and sandstone in the desert. */
    private static BlockState stoneBelow(ServerLevel level, BlockPos pos) {
        for (int i = 1; i <= DEPTH; i++) {
            BlockState state = level.getBlockState(pos.below(i));
            if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.isCollisionShapeFullBlock(level, pos.below(i)) && !state.hasBlockEntity()) {
                return state;
            }
        }
        return Blocks.STONE.defaultBlockState();
    }

    @Override
    public void tick() {
        super.tick();
        rolledBefore = rolled;
        if (tickCount <= RISES_IN) {
            return;
        }
        setDeltaMovement(path.x, onGround() ? 0 : getDeltaMovement().y, path.z);
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        rolled += (float) SPEED;
        if (level() instanceof ServerLevel level) {
            tickRolling(level);
        }
    }

    private void tickRolling(ServerLevel level) {
        BlockSoundSet sounds = stone.getSounds(level);
        if (tickCount % 4 == 0) {
            playSound(sounds.stepSound(), 0.8F, 0.6F);
        }
        boolean stopped = horizontalCollision || tickCount >= RISES_IN + Anvilback.BOULDER.active() || thrower == null || !thrower.isAlive();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.1), victim -> victim != thrower)) {
            stopped |= onHit.test(victim);
        }
        if (stopped) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone), getX(), getY(0.5), getZ(), 40, 0.25, 0.25, 0.25, 0.1);
            playSound(sounds.breakSound(), 1, 0.7F);
            discard();
        }
    }

    /** Some blocks have no sound of their own. */
    private void playSound(Optional<Holder<SoundEvent>> sound, float volume, float pitch) {
        sound.ifPresent(event -> playSound(event, volume, pitch));
    }

    public BlockState stone() {
        return stone;
    }

    /** How far it is out of the ground, 0 to 1. */
    public float risen(float partialTicks) {
        return Math.min((tickCount + partialTicks) / RISES_IN, 1);
    }

    /** How many blocks it has rolled. */
    public float rolled(float partialTicks) {
        return Mth.lerp(partialTicks, rolledBefore, rolled);
    }

    @Override
    public float maxUpStep() {
        return 1;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.08;
    }

    @Override
    public MoveSimulationType getMoveSimulationType() {
        return MoveSimulationType.SERVER_AND_CLIENT;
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

    // Never saved, see AnvilbackModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
