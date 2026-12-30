package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.boss.fatherfathom.FatherFathomModule;
import dev.spellbeasts.boss.grandmothershell.GrandmotherShellModule;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import dev.spellbeasts.boss.nineswords.NineSwordsModule;
import dev.spellbeasts.boss.oldcinder.OldCinderModule;
import dev.spellbeasts.boss.quietone.TheQuietOneModule;
import dev.spellbeasts.boss.slowwinter.SlowWinterModule;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One of the four stands round Hundredhide's lectern. Each takes the glowing key of an Elder, whichever comes, but no two of the
 * same one. Once all four are filled, the beast wakes, and again whenever one of the stands is touched. The keys stay until it falls.
 */
final class KeyStandBlock extends Block {
    /** In the order of the {@link #KEY} numbers, which are saved with the world: a new Elder goes to the end. */
    private static final List<BossType<?>> ELDERS = List.of(OldCinderModule.TYPE, GrandmotherShellModule.TYPE, TheQuietOneModule.TYPE,
            LongThunderModule.TYPE, FatherFathomModule.TYPE, SlowWinterModule.TYPE, NineSwordsModule.TYPE);

    /** Whose key is in it, from 1. An empty stand has 0. */
    static final IntegerProperty KEY = IntegerProperty.create("key", 0, 7);

    private static final VoxelShape SHAPE = Block.column(12, 0, 14);

    KeyStandBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(KEY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KEY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The Elder whose key this is, or null if it is something else. */
    private static @Nullable BossType<?> elderOf(ItemStack stack) {
        return ELDERS.stream().filter(elder -> stack.is(elder.key())).findFirst().orElse(null);
    }

    /** Also called with an empty hand. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player user,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(world instanceof ServerLevel level) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(KEY) == 0) {
            BossType<?> elder = elderOf(stack);
            if (elder == null) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.needs"));
                return InteractionResult.SUCCESS;
            }
            if (!ArenaLecternBlockEntity.isGlowing(stack)) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.dull", stack.getHoverName(), elder.entity().getDescription()));
                return InteractionResult.SUCCESS;
            }
            int number = ELDERS.indexOf(elder) + 1;
            if (isBesideTheSame(level, pos, number)) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.twice"));
                return InteractionResult.SUCCESS;
            }
            stack.consume(1, player);
            level.setBlock(pos, state.setValue(KEY, number), UPDATE_CLIENTS);
            level.playSound(null, pos, HundredhideModule.KEY_IN, SoundSource.BLOCKS, 1, 1);
        }
        wakeIfFull(level, pos, player);
        return InteractionResult.SUCCESS;
    }

    /** Whether another stand of the same lectern has the key of this Elder already. */
    private static boolean isBesideTheSame(ServerLevel level, BlockPos stand, int number) {
        return Direction.Plane.HORIZONTAL.stream().map(stand::relative).anyMatch(lectern -> isLectern(level, lectern) && keys(level, lectern).contains(number));
    }

    private static boolean isLectern(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ArenaLecternBlockEntity arena && arena.arena().boss() == HundredhideModule.TYPE;
    }

    private static void wakeIfFull(ServerLevel level, BlockPos stand, ServerPlayer player) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos lectern = stand.relative(side);
            // Outside of an arena, a stand is only a stand.
            if (!isLectern(level, lectern) || !(level.getBlockEntity(lectern) instanceof ArenaLecternBlockEntity arena)) {
                continue;
            }
            List<Integer> keys = keys(level, lectern);
            if (keys.contains(0)) {
                player.sendOverlayMessage(Component.translatable("spellbeasts.key_stand.more"));
                return;
            }
            arena.wakeBy(player);
            // Waking puts the arena in order, and an arena in order has empty stands.
            setKeys(level, lectern, keys);
        }
    }

    /** What is in the four stands round this lectern. A stand that is missing counts as empty. */
    private static List<Integer> keys(ServerLevel level, BlockPos lectern) {
        return Direction.Plane.HORIZONTAL.stream().map(side -> level.getBlockState(lectern.relative(side)))
                .map(state -> state.is(HundredhideModule.KEY_STAND) ? state.getValue(KEY) : 0).toList();
    }

    private static void setKeys(ServerLevel level, BlockPos lectern, List<Integer> keys) {
        int next = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos pos = lectern.relative(side);
            BlockState state = level.getBlockState(pos);
            int key = keys.get(next++);
            if (state.is(HundredhideModule.KEY_STAND)) {
                level.setBlock(pos, state.setValue(KEY, key), UPDATE_CLIENTS);
            }
        }
    }

    /** Empties the stands round this lectern. */
    static void useUpKeys(ServerLevel level, BlockPos lectern) {
        setKeys(level, lectern, List.of(0, 0, 0, 0));
    }
}
