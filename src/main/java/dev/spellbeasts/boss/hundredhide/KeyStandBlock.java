package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One of the four stands round Hundredhide's lectern. Each takes the glowing key of one Elder. Once all four are there, the
 * beast wakes, and again whenever one of the stands is touched. The keys stay until it falls.
 */
final class KeyStandBlock extends Block {
    /** In the order of the {@link #ELDER} numbers. */
    private static final List<BossType<?>> ELDERS =
            List.of(OldCinderModule.TYPE, GrandmotherShellModule.TYPE, TheQuietOneModule.TYPE, LongThunderModule.TYPE);

    /** Whose key belongs here, from 1. */
    static final IntegerProperty ELDER = IntegerProperty.create("elder", 1, 4);
    static final BooleanProperty KEY = BooleanProperty.create("key");

    private static final VoxelShape SHAPE = Block.column(12, 0, 14);

    KeyStandBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ELDER, 1).setValue(KEY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ELDER, KEY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The Elder whose key belongs onto this stand. */
    static BossType<?> elder(BlockState stand) {
        return ELDERS.get(stand.getValue(ELDER) - 1);
    }

    /** Also called with an empty hand. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (!state.getValue(KEY)) {
            BossType<?> elder = elder(state);
            Component key = new ItemStack(elder.key()).getHoverName();
            if (!stack.is(elder.key())) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.needs", key));
                return InteractionResult.SUCCESS;
            }
            if (!ArenaLecternBlockEntity.isGlowing(stack)) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.dull", key, elder.entity().getDescription()));
                return InteractionResult.SUCCESS;
            }
            stack.consume(1, player);
            level.setBlock(pos, state.setValue(KEY, true), UPDATE_CLIENTS);
            level.playSound(null, pos, HundredhideModule.KEY_IN, SoundSource.BLOCKS, 1, 1);
        }
        wakeIfFull(level, pos, player);
        return InteractionResult.SUCCESS;
    }

    private static void wakeIfFull(ServerLevel level, BlockPos stand, ServerPlayer player) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos lectern = stand.relative(side);
            // Outside of an arena, a stand is only a stand.
            if (!(level.getBlockEntity(lectern) instanceof ArenaLecternBlockEntity arena) || arena.arena().boss() != HundredhideModule.TYPE) {
                continue;
            }
            if (!isFull(level, lectern)) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.more"));
                return;
            }
            arena.wakeBy(player);
            // Waking puts the arena in order, and an arena in order has empty stands.
            setKeys(level, lectern, true);
        }
    }

    private static boolean isFull(ServerLevel level, BlockPos lectern) {
        return Direction.Plane.HORIZONTAL.stream().map(side -> level.getBlockState(lectern.relative(side)))
                .allMatch(state -> state.is(HundredhideModule.KEY_STAND) && state.getValue(KEY));
    }

    /** Fills or empties all four stands round this lectern. */
    static void setKeys(ServerLevel level, BlockPos lectern, boolean there) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = lectern.relative(side);
            BlockState state = level.getBlockState(pos);
            if (state.is(HundredhideModule.KEY_STAND)) {
                level.setBlock(pos, state.setValue(KEY, there), UPDATE_CLIENTS);
            }
        }
    }
}
