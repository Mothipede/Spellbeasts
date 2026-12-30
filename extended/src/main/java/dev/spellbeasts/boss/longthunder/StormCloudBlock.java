package dev.spellbeasts.boss.longthunder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The small cloud above a rod, with the same colour and dots. It lights up for its note in the song. */
final class StormCloudBlock extends Block {
    static final BooleanProperty LIT = BooleanProperty.create("lit");
    /** Dark again before the next note, so that two notes never run together. */
    private static final int LIT_FOR = 11;

    StormCloudBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(StormRodBlock.NUMBER, 1).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(StormRodBlock.NUMBER, LIT);
    }

    /** Lights the cloud at this place for one note. */
    static void light(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(LongThunderModule.CLOUD)) {
            level.setBlock(pos, state.setValue(LIT, true), UPDATE_CLIENTS);
            level.scheduleTick(pos, state.getBlock(), LIT_FOR);
            StormRodBlock.playNote(level, pos, state.getValue(StormRodBlock.NUMBER));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 12, 0.9, 0.2, 0.9, 0.05);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, state.setValue(LIT, false), UPDATE_CLIENTS);
    }
}
