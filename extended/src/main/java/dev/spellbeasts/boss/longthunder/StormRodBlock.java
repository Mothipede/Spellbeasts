package dev.spellbeasts.boss.longthunder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the four rods in Long Thunder's arena. Using it raises it for a while and plays its note, also while the bird
 * sleeps, so that players can try them out. {@link Song} listens during the fight.
 */
final class StormRodBlock extends Block {
    /** Which rod this is, also as dots on its side: 1 to {@link LongThunderArena#RODS}. The cloud above has the same number. */
    static final IntegerProperty NUMBER = IntegerProperty.create("number", 1, LongThunderArena.RODS);
    static final BooleanProperty RAISED = BooleanProperty.create("raised");

    private static final int STAYS_UP = 10 * 20;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);
    /** Four notes that sound well in any order. */
    private static final float[] PITCHES = {0.63F, 0.84F, 1.06F, 1.41F};

    StormRodBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(NUMBER, 1).setValue(RAISED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NUMBER, RAISED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (world instanceof ServerLevel level) {
            LongThunder bird = LongThunder.awakeAround(level, pos);
            if (bird != null && bird.song().isPlaying()) {
                // First listen, then play.
                level.playSound(null, pos, LongThunderModule.ROD_STUCK, SoundSource.BLOCKS, 1, 1);
                return InteractionResult.SUCCESS;
            }
            setRaised(level, pos, true);
            playNote(level, pos, state.getValue(NUMBER));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.8, pos.getZ() + 0.5, 10, 0.1, 0.2, 0.1, 0.05);
            if (bird != null) {
                bird.song().answer(level, state.getValue(NUMBER));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Raises or lowers the rod at this place, if there is one. */
    static void setRaised(ServerLevel level, BlockPos pos, boolean raised) {
        BlockState state = level.getBlockState(pos);
        if (state.is(LongThunderModule.ROD)) {
            level.setBlock(pos, state.setValue(RAISED, raised), UPDATE_CLIENTS);
            // Forget when it would have gone down after an earlier use.
            level.getBlockTicks().clearArea(new BoundingBox(pos));
            if (raised) {
                level.scheduleTick(pos, state.getBlock(), STAYS_UP);
            }
        }
    }

    static boolean isRaised(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(LongThunderModule.ROD) && state.getValue(RAISED);
    }

    /**
     * Goes down by itself, but not while someone answers a song, because that would look like a mistake. The game saves
     * this tick with the chunk, so no rod stays up after a restart.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        LongThunder bird = LongThunder.awakeAround(level, pos);
        if (state.getValue(RAISED)) {
            setRaised(level, pos, bird != null && bird.song().isAnswering());
        }
    }

    /** The note of this rod and of its cloud, heard in the whole arena. */
    static void playNote(ServerLevel level, BlockPos pos, int number) {
        level.playSound(null, pos, LongThunderModule.NOTE, SoundSource.RECORDS, 3, PITCHES[number - 1]);
    }
}
