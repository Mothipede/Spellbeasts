package dev.spellbeasts.bookwild;

import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/** Dry pods full of seeds. Whoever walks through them rattles so loudly that the beasts around come. Nobody hears who sneaks. */
public class RattlePodBlock extends PaperPlantBlock {
    public static final BooleanProperty SHAKING = BooleanProperty.create("shaking");

    /** Blocks from which beasts hear it. */
    private static final int HEARD = 32;
    private static final int SHAKES_FOR = 30;

    public RattlePodBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SHAKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAKING);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (state.getValue(SHAKING) || !(level instanceof ServerLevel server) || !(entity instanceof Player player) || player.isSteppingCarefully()
            || player.getKnownMovement().horizontalDistanceSqr() < 1.0E-5) {
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(SHAKING, true));
        level.scheduleTick(pos, this, SHAKES_FOR);
        level.playSound(null, pos, BookwildSounds.PODS_RATTLE, SoundSource.BLOCKS, 2, 1);
        for (BeastEntity beast : server.getEntitiesOfClass(BeastEntity.class, new AABB(pos).inflate(HEARD))) {
            // A boss waits in its arena.
            if (beast.getTarget() == null && !beast.beastType().isBoss() && beast.canAttack(player)) {
                beast.setTarget(player);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlockAndUpdate(pos, state.setValue(SHAKING, false));
    }
}
