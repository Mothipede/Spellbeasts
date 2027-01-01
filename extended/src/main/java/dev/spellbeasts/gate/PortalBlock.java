package dev.spellbeasts.gate;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.bookwild.BookwildSounds;
import java.util.function.BiConsumer;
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
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A thin sheet over three by three blocks that leads somewhere else. One drops into it from above. In a ring of stone it is a {@link Gate}
 * between the worlds. In the floor of the colosseum it is the way out, see {@link ColosseumWay}.
 */
public final class PortalBlock extends Block implements Portal {
    /** Which ninth it is: 1 to 3 in the north, from west to east, and so on. */
    private static final IntegerProperty PART = IntegerProperty.create("part", 1, 9);
    private static final int MIDDLE = 5;
    /** Whether one can go through. While it fades in, {@link KeystoneBlockEntity} has it drawn instead. */
    static final BooleanProperty IS_OPEN = BooleanProperty.create("open");
    /** Whether it is the way out of the colosseum. The name in saved worlds is from when it still led to the altar. */
    private static final BooleanProperty LEADS_OUT = BooleanProperty.create("leads_to_altar");
    /** As high as the End portal in its frame. */
    private static final VoxelShape SHEET = Block.column(16, 11, 12);
    /** Down to the ground, because small things lie there while the other side isn't ready. */
    private static final VoxelShape TOUCHES = Block.column(16, 0, 12);
    /** How often each rises out of it. A rune lasts more than four times as long as a spark, so about 72% of what one sees at a time is runes. */
    private static final float RUNES = 0.36F, SPARKS = 0.62F;
    private static final DustParticleOptions SPARK = new DustParticleOptions(0xFF5A3C, 0.9F);

    PortalBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, MIDDLE).setValue(LEADS_OUT, false).setValue(IS_OPEN, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, LEADS_OUT, IS_OPEN);
    }

    private static boolean leadsOut(BlockState state) {
        return state.getValue(LEADS_OUT);
    }

    /** Hands out all nine blocks. */
    static void fill(BlockPos middle, boolean leadsOut, boolean isOpen, BiConsumer<BlockPos, BlockState> put) {
        for (int part = 1; part <= 9; part++) {
            BlockState state = GateModule.PORTAL.defaultBlockState().setValue(PART, part).setValue(LEADS_OUT, leadsOut).setValue(IS_OPEN, isOpen);
            put.accept(middle.subtract(toMiddle(state)), state);
        }
    }

    private static BlockPos toMiddle(BlockState state) {
        int part = state.getValue(PART) - 1;
        return new BlockPos(1 - part % 3, 0, 1 - part / 3);
    }

    static BlockPos middle(BlockState state, BlockPos pos) {
        return pos.offset(toMiddle(state));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(IS_OPEN) ? super.getRenderShape(state) : RenderShape.INVISIBLE;
    }

    /** It has faded in. Only {@link Gate#breathe} asks for this, in the middle. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(IS_OPEN)) {
            Gate.open(level, pos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHEET;
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return TOUCHES;
    }

    /** It closes when a stone of the ring beside it goes. For the corners see {@link Gate#register}. */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (leadsOut(state) || direction.getAxis().isVertical()) {
            return state;
        }
        BlockPos fromMiddle = neighbourPos.subtract(middle(state, pos));
        boolean isInside = Math.abs(fromMiddle.getX()) <= 1 && Math.abs(fromMiddle.getZ()) <= 1;
        return (isInside ? neighbour.is(this) : neighbour.is(Gate.ringStone(fromMiddle))) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level world, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (!state.getValue(IS_OPEN)) {
            return;
        }
        if (leadsOut(state)) {
            // Players only. What the boss drops must not fall through.
            if (world instanceof ServerLevel level && entity instanceof ServerPlayer player && player.canUsePortal(false) && ColosseumWay.prepare(level, player)) {
                player.setAsInsidePortal(this, pos);
            }
            return;
        }
        // Beasts and Archivists stay on their side. Everyone else waits in it until the land on the other side is there.
        if (world instanceof ServerLevel level && entity.canUsePortal(false)
            && entity.getSelfAndPassengers().noneMatch(Fighter.class::isInstance) && GateTravel.prepare(level, middle(state, pos), entity)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return null;
        }
        if (leadsOut(state)) {
            return entity instanceof ServerPlayer player ? ColosseumWay.travel(level, player, pos) : null;
        }
        return GateTravel.travel(level, entity, middle(state, pos));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(IS_OPEN) && random.nextFloat() < RUNES) {
            level.addParticle(GateModule.PORTAL_RUNE, pos.getX() + random.nextDouble(), pos.getY() + 0.85, pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
        if (random.nextFloat() < SPARKS) {
            level.addParticle(SPARK, pos.getX() + random.nextDouble(), pos.getY() + 0.8 + random.nextDouble() * 1.5, pos.getZ() + random.nextDouble(), 0, 0.1, 0);
        }
        if (state.getValue(IS_OPEN) && random.nextInt(600) == 0) {
            level.playLocalSound(pos, BookwildSounds.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.25F, 0.8F, false);
        }
    }
}
