package dev.spellbeasts.gate;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** One of the four locks around a portal to the Bookwild. What they do together is in {@link Gate}. */
public final class KeyBlock extends Block {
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

    private static final DustParticleOptions SPARK = new DustParticleOptions(0xEE4431, 0.6F);

    KeyBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LOCK, Lock.EMPTY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOCK);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(GateModule.GATE_KEY) || state.getValue(LOCK) != Lock.EMPTY) {
            return super.useItemOn(stack, state, world, pos, user, hand, hit);
        }
        if (world instanceof ServerLevel level && user instanceof ServerPlayer player) {
            // The key stays with the player: one is enough for every portal.
            level.setBlockAndUpdate(pos, state.setValue(LOCK, Lock.TURNED));
            level.playSound(null, pos, GateModule.KEY_TURNS, SoundSource.BLOCKS, 1, 1);
            Gate.onKeyTurned(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** The breath has had its moment of silence. Only {@link Gate#breathe} asks for this. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos middle = Gate.middleBeside(level, pos);
        if (middle != null) {
            Gate.open(level, middle);
        }
    }

    /** Once the portal is gone, it is locked again. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        boolean isLeftAlone = state.getValue(LOCK) == Lock.OPEN
            && Direction.Plane.HORIZONTAL.stream().noneMatch(side -> level.getBlockState(pos.relative(side)).is(GateModule.PORTAL));
        return isLeftAlone ? state.setValue(LOCK, Lock.EMPTY) : state;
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
            level.playLocalSound(pos, GateModule.KEY_BLOCK_HUMS, SoundSource.BLOCKS, 0.25F + 0.15F * turned, 1.1F - 0.15F * turned, false);
        }
    }
}
