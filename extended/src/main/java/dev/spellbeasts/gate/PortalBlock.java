package dev.spellbeasts.gate;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.BookwildSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The open middle of a {@link Gate}. One drops into it from above. */
public final class PortalBlock extends Block implements Portal {
    /** Down to the ground, because small things lie there while the other side isn't ready. */
    private static final VoxelShape SHAPE = Block.column(16, 0, 12);

    PortalBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return SHAPE;
    }

    /** It closes when one of its key blocks goes. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction.getAxis().isHorizontal() && !neighbour.is(GateModule.KEY_BLOCK) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        // Beasts and Archivists stay on their side. Everyone else waits in it until the land on the other side is there.
        if (world instanceof ServerLevel level && entity.canUsePortal(false)
            && entity.getSelfAndPassengers().noneMatch(Fighter.class::isInstance) && GateTravel.prepare(level, pos, entity)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        return GateTravel.travel(level, entity, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(BookwildModule.PAGE_SCRAP, pos.getX() + random.nextDouble(), pos.getY() + 1 + random.nextDouble(),
            pos.getZ() + random.nextDouble(), 0, 0.05, 0);
        if (random.nextInt(120) == 0) {
            level.playLocalSound(pos, BookwildSounds.DOORWAY_TRAVEL, SoundSource.BLOCKS, 0.25F, 0.8F, false);
        }
    }
}
