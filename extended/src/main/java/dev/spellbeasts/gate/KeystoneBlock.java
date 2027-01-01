package dev.spellbeasts.gate;

import java.util.Locale;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One of the four locks around a portal to the Bookwild. What they do together is in {@link Gate}. */
public final class KeystoneBlock extends Block implements EntityBlock {
    public enum Lock implements StringRepresentable {
        EMPTY,
        /** Somebody has turned their key in it. */
        TURNED,
        /** The portal beside it is open. */
        OPEN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Lock> LOCK = EnumProperty.create("lock", Lock.class);

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final DustParticleOptions SPARK = new DustParticleOptions(0xEE4431, 0.6F);

    KeystoneBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LOCK, Lock.EMPTY).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOCK, FACING);
    }

    // The key sticks out into the block above, and the game only looks for what is inside a block's own space. So these two look for the key.
    static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos lock = player.isSpectator() ? null : keyInView(player, level, hit.getLocation());
            return lock == null || lock.equals(hit.getBlockPos()) ? InteractionResult.PASS
                : level.getBlockState(lock).useItemOn(player.getItemInHand(hand), level, player, hand, new BlockHitResult(Vec3.atCenterOf(lock), Direction.UP, lock, false));
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
            BlockPos lock = player.isSpectator() ? null : keyInView(player, level, Vec3.atCenterOf(pos));
            if (lock == null || lock.equals(pos)) {
                return InteractionResult.PASS;
            }
            level.getBlockState(lock).attack(level, lock, player);
            return InteractionResult.SUCCESS;
        });
    }

    /** The lock whose key somebody looks at, if it is nearer than what they would touch otherwise. */
    private static @Nullable BlockPos keyInView(Player player, Level level, Vec3 otherwise) {
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getViewVector(1).scale(player.blockInteractionRange()));
        double nearest = eye.distanceToSqr(otherwise);
        BlockPos found = null;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(eye).offset(-5, -6, -5), BlockPos.containing(eye).offset(5, 5, 5))) {
            if (level.getBlockState(pos).is(GateModule.KEYSTONE) && level.getBlockEntity(pos) instanceof KeystoneBlockEntity lock && !lock.key().isEmpty()) {
                double away = new AABB(pos).deflate(0.25, 0, 0.25).move(0, 1, 0).contract(0, 0.25, 0).clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
                if (away < nearest) {
                    nearest = away;
                    found = pos.immutable();
                }
            }
        }
        return found;
    }

    /** The strip on its top lies across for whoever places it, unless the bricks beside it are there already. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return alongTheRing(defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise()), context.getLevel(), context.getClickedPos());
    }

    /** The strip runs along the ring, from one brick to the other. Once the key has turned, it points at the portal. */
    private static BlockState alongTheRing(BlockState state, LevelReader level, BlockPos pos) {
        Direction along = state.getValue(FACING), across = along.getClockWise();
        return hasBricks(level, pos, across) && !hasBricks(level, pos, along) ? state.setValue(FACING, across) : state;
    }

    private static boolean hasBricks(LevelReader level, BlockPos pos, Direction side) {
        return level.getBlockState(pos.relative(side)).is(Blocks.POLISHED_BLACKSTONE_BRICKS) || level.getBlockState(pos.relative(side.getOpposite())).is(Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KeystoneBlockEntity(pos, state);
    }

    /**
     * First the key goes in, with the next click it turns, and with another one it comes out again. The lock stays as it was then, so one
     * key is enough for every lock. Sneaking takes out a key that hasn't turned. Also called with an empty hand.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        boolean isLocked = state.getValue(LOCK) == Lock.EMPTY;
        if (!(world.getBlockEntity(pos) instanceof KeystoneBlockEntity lock) || lock.key().isEmpty() && !(isLocked && stack.is(GateModule.RUNE_KEY))) {
            return super.useItemOn(stack, state, world, pos, user, hand, hit);
        }
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player) || !lock.isResting()) {
            return InteractionResult.SUCCESS;
        }
        if (lock.key().isEmpty()) {
            lock.put(stack.split(1));
            level.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, 1, 0.8F);
        } else if (isLocked && !player.isSecondaryUseActive()) {
            turn(level, pos, lock);
        } else {
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.4F, 0.8F);
            player.getInventory().placeItemBackInInventory(lock.take(), Prediction.SERVER_ONLY);
        }
        return InteractionResult.SUCCESS;
    }

    /** Hitting the key turns it too. */
    @Override
    protected void attack(BlockState state, Level world, BlockPos pos, Player player) {
        if (world instanceof ServerLevel level && state.getValue(LOCK) == Lock.EMPTY && level.getBlockEntity(pos) instanceof KeystoneBlockEntity lock
            && !lock.key().isEmpty() && lock.isResting()) {
            turn(level, pos, lock);
        }
    }

    private void turn(ServerLevel level, BlockPos pos, KeystoneBlockEntity lock) {
        lock.turn();
        level.playSound(null, pos, GateModule.KEY_TURNS, SoundSource.BLOCKS, 1, 1);
        level.scheduleTick(pos, this, KeystoneBlockEntity.TURNS);
    }

    /** Either the key has come round, or the breath has had its moment of silence. Only {@link Gate#breathe} asks for that. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof KeystoneBlockEntity lock && lock.isTurning()) {
            lock.turned();
            level.setBlockAndUpdate(pos, state.setValue(LOCK, Lock.TURNED));
            Gate.onKeyTurned(level, pos);
            return;
        }
        BlockPos middle = Gate.middleBeside(level, pos);
        if (middle != null) {
            Gate.open(level, middle);
        }
    }

    /** Once the portal is gone, it is locked again. It also turns to fit into the ring. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        boolean isLeftAlone = state.getValue(LOCK) == Lock.OPEN
            && Direction.Plane.HORIZONTAL.stream().noneMatch(side -> level.getBlockState(pos.relative(side)).is(GateModule.PORTAL));
        return alongTheRing(isLeftAlone ? state.setValue(LOCK, Lock.EMPTY) : state, level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LOCK) == Lock.EMPTY) {
            return;
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(SPARK, pos.getX() + 0.2 + 0.6 * random.nextDouble(), pos.getY() + 1.05,
                pos.getZ() + 0.2 + 0.6 * random.nextDouble(), 0, 0.05, 0);
        }
        if (state.getValue(LOCK) == Lock.TURNED && random.nextInt(60) == 0) {
            // Deeper and fuller with every key.
            int turned = Gate.turnedAround(level, pos);
            level.playLocalSound(pos, GateModule.KEYSTONE_HUMS, SoundSource.BLOCKS, 0.25F + 0.15F * turned, 1.1F - 0.15F * turned, false);
        }
    }
}
