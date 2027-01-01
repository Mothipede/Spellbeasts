package dev.spellbeasts.bookwild;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

/** Long thorns out of every cut end of a tree's wood that nothing covers. */
public class ThornyEndsDecorator extends TreeDecorator {
    public static final MapCodec<ThornyEndsDecorator> CODEC = MapCodec.unit(ThornyEndsDecorator::new);
    static final TreeDecoratorType<ThornyEndsDecorator> TYPE = new TreeDecoratorType<>(CODEC);

    @Override
    protected TreeDecoratorType<?> type() {
        return TYPE;
    }

    @Override
    public void place(Context context) {
        grow(context.level(), context.logs(), context::setBlock);
    }

    static void grow(LevelReader level, List<BlockPos> logs, BiConsumer<BlockPos, BlockState> set) {
        for (BlockPos log : logs) {
            BlockState wood = level.getBlockState(log);
            if (!wood.hasProperty(RotatedPillarBlock.AXIS)) {
                continue;
            }
            for (Direction out : Direction.values()) {
                if (out.getAxis() == wood.getValue(RotatedPillarBlock.AXIS) && level.isEmptyBlock(log.relative(out))) {
                    set.accept(log.relative(out), BrambleBlock.outOfWood(out));
                }
            }
        }
    }
}
