package dev.spellbeasts.trophy;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A plinth with a small beast on it, which shows one of its attacks when it is touched. */
public class TrophyBlock extends BaseEntityBlock {
    static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
    /** The plinth of a rare one is gilded. */
    static final BooleanProperty RARE = BooleanProperty.create("rare");
    private static final VoxelShape SHAPE = Block.column(12, 0, 14);

    public TrophyBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ROTATION, 0).setValue(RARE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION, RARE);
    }

    /** It looks at whoever puts it down. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Trophy trophy = context.getItemInHand().get(Trophies.COMPONENT);
        return defaultBlockState().setValue(ROTATION, Mth.floor((context.getRotation() + 180) * 16 / 360 + 0.5) & 15)
                .setValue(RARE, trophy != null && trophy.isRare());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrophyBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, Trophies.BLOCK_ENTITY, (world, pos, now, trophy) -> trophy.clientTick()) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TrophyBlockEntity here && here.trophy() != null) {
            level.blockEvent(pos, this, TrophyBlockEntity.ACT, level.getRandom().nextInt(256));
            here.trophy().voice().ifPresent(sound -> level.playSound(null, pos, sound, SoundSource.BLOCKS, loud(), pitch()));
        }
        return InteractionResult.SUCCESS;
    }

    /** Its own voice, but that of something the size of a hand. */
    protected float pitch() {
        return 1.6F;
    }

    protected float loud() {
        return 0.5F;
    }

    /** The great one of a super rare spell boss: a whole block, and the beast on it as large as a dog, with most of its voice. */
    static final class Great extends TrophyBlock {
        private static final VoxelShape WHOLE = Block.column(16, 0, 15);

        Great(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(RARE, true));
        }

        @Override
        protected float pitch() {
            return 1.15F;
        }

        @Override
        protected float loud() {
            return 0.8F;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return WHOLE;
        }
    }

    /** The loot table gives an empty one, or nothing after an explosion. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Trophy trophy = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof TrophyBlockEntity here ? here.trophy() : null;
        List<ItemStack> drops = super.getDrops(state, params);
        return trophy == null ? drops : drops.stream().map(stack -> stack.is(asItem()) ? Trophies.of(trophy) : stack).toList();
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean withData) {
        return level.getBlockEntity(pos) instanceof TrophyBlockEntity here && here.trophy() != null ? Trophies.of(here.trophy())
                : super.getCloneItemStack(level, pos, state, withData);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
