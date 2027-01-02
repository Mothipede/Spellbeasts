package dev.spellbeasts.rune;

import dev.spellbeasts.util.ModSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where runes are made. Four fragments go into its hollows, one by one. With the last its carvings light up, the fragments shake
 * and fly together, and a rune lies on it. Other mods can have more things made on it, see {@link #addRecipe}.
 *
 * <p>It never ticks: the end is a scheduled tick, and the client draws what happens until then from the time it began.
 */
public final class RuneStoneBlock extends Block implements EntityBlock {
    public static final int FRAGMENTS = 4;
    /** From the last fragment to the finished thing, in ticks. Short, because one makes a lot of them. */
    public static final int TAKES = 18;
    /** While something is being made. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final double TOP = 14 / 16.0;

    /** The red of all old runes. */
    private static final int GLOW = 0xE8382A;

    /** What four of a piece become. */
    private static final Map<Item, Item> RECIPES = new HashMap<>();

    static final SoundEvent PLACE = ModSounds.register("rune_stone.place");
    static final SoundEvent TAKE = ModSounds.register("rune_stone.take");
    static final SoundEvent COMBINE = ModSounds.register("rune_stone.combine");
    static final SoundEvent DONE = ModSounds.register("rune_stone.done");
    private static final VoxelShape SHAPE = Shapes.or(Block.column(14, 0, 3), Block.column(10, 3, 9), Block.column(16, 9, 14));

    /** From now on four of this piece become this thing. Call it while the game starts. */
    public static void addRecipe(Item piece, Item whole) {
        RECIPES.put(piece, whole);
    }

    RuneStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RuneStoneBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!RECIPES.containsKey(stack.getItem())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (state.getValue(LIT) || !(level.getBlockEntity(pos) instanceof RuneStoneBlockEntity stone) || stone.fragments() > 0 && !stack.is(stone.piece())) {
            // The next ones have to wait, and pieces of something else don't fit. But that is no reason to do something else with them.
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            stone.setPieces(stack.getItem(), stone.fragments() + 1);
            stack.consume(1, player);
            // Each a little higher than the one before.
            level.playSound(null, pos, PLACE, SoundSource.BLOCKS, 1, 0.8F + stone.fragments() * 0.15F);
            if (stone.fragments() >= FRAGMENTS) {
                stone.begin();
                level.setBlockAndUpdate(pos, state.setValue(LIT, true));
                level.playSound(null, pos, COMBINE, SoundSource.BLOCKS, 1, 1);
                server.scheduleTick(pos, this, TAKES);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** With an empty hand one takes a fragment back. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(LIT) || !(level.getBlockEntity(pos) instanceof RuneStoneBlockEntity stone) || stone.fragments() == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            stone.setFragments(stone.fragments() - 1);
            player.getInventory().placeItemBackInInventory(new ItemStack(stone.piece()), Prediction.SERVER_ONLY);
            level.playSound(null, pos, TAKE, SoundSource.BLOCKS, 1, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || !(level.getBlockEntity(pos) instanceof RuneStoneBlockEntity stone)) {
            return;
        }
        Item whole = RECIPES.getOrDefault(stone.piece(), RuneItems.RUNE);
        stone.setFragments(0);
        level.setBlockAndUpdate(pos, state.setValue(LIT, false));
        ItemEntity made = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + TOP + 0.1, pos.getZ() + 0.5, new ItemStack(whole), 0, 0.08, 0);
        made.setDefaultPickUpDelay();
        level.addFreshEntity(made);
        level.sendParticles(new DustParticleOptions(GLOW, 0.8F), pos.getX() + 0.5, pos.getY() + TOP + 0.3, pos.getZ() + 0.5, 12, 0.15, 0.1, 0.15, 0.1);
        level.playSound(null, pos, DONE, SoundSource.BLOCKS, 1, 1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
