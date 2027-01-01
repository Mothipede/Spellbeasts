package dev.spellbeasts.gate;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A hole with red light in it that leads somewhere else. One drops into it from above. Alone, it is the middle of a {@link Gate}
 * between the worlds. Nine of them side by side are the way out of the colosseum, see {@link ColosseumWay}.
 */
public final class PortalBlock extends Block implements Portal {
    /** 0 alone, or which ninth of a large one: 1 to 3 in the north, from west to east, and so on. */
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 9);
    /** Down to the ground, because small things lie there while the other side isn't ready. */
    private static final VoxelShape SHAPE = Block.column(16, 0, 15);
    private static final DustParticleOptions SPARK = new DustParticleOptions(0xFF5A3C, 0.9F);

    PortalBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    private static boolean leadsToAltar(BlockState state) {
        return state.getValue(PART) > 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return SHAPE;
    }

    /** Between key blocks it closes when one of them goes. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return !leadsToAltar(state) && direction.getAxis().isHorizontal() && !neighbour.is(GateModule.KEY_BLOCK) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (leadsToAltar(state)) {
            // Players only. What the boss drops must not fall through.
            if (world instanceof ServerLevel level && entity instanceof ServerPlayer player && player.canUsePortal(false) && ColosseumWay.prepare(level, player)) {
                player.setAsInsidePortal(this, pos);
            }
            return;
        }
        // Beasts and Archivists stay on their side. Everyone else waits in it until the land on the other side is there.
        if (world instanceof ServerLevel level && entity.canUsePortal(false)
            && entity.getSelfAndPassengers().noneMatch(Fighter.class::isInstance) && GateTravel.prepare(level, pos, entity)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        if (leadsToAltar(level.getBlockState(pos))) {
            return entity instanceof ServerPlayer player ? ColosseumWay.travel(level, player, pos) : null;
        }
        return GateTravel.travel(level, entity, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(SPARK, pos.getX() + random.nextDouble(), pos.getY() + 1 + random.nextDouble() * 1.5, pos.getZ() + random.nextDouble(), 0, 0.1, 0);
        }
        if (random.nextInt(120) == 0) {
            level.playLocalSound(pos, BookwildSounds.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.25F, 0.8F, false);
        }
    }
}
