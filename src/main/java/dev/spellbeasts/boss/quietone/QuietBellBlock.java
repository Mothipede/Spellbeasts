package dev.spellbeasts.boss.quietone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A bell in the Quiet One's room. While the moth is awake, it decides what ringing does; otherwise this is an ordinary bell. */
final class QuietBellBlock extends BellBlock {
    /** Whether the moth has wrapped it in silk. */
    static final BooleanProperty SILK = BooleanProperty.create("silk");

    QuietBellBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ATTACHMENT, BellAttachType.CEILING).setValue(SILK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SILK);
    }

    /** Works from every side, also from below. The vanilla bell is choosy, and nobody can aim that well in the dark. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        onHit(level, state, hit, player, false);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        onHit(level, state, hit, projectile.getOwner() instanceof Player player ? player : null, false);
    }

    @Override
    public boolean attemptToRing(@Nullable Entity ringer, Level level, BlockPos pos, @Nullable Direction side) {
        if (!(level instanceof ServerLevel server)) {
            return false;
        }
        for (TheQuietOne moth : server.getEntitiesOfClass(TheQuietOne.class, new AABB(pos).inflate(32), LivingEntity::isAlive)) {
            if (moth.hasBell(pos) && !moth.onRung(server, pos, ringer instanceof ServerPlayer player ? player : null)) {
                return false;
            }
        }
        // It can only swing to a side.
        return super.attemptToRing(ringer, level, pos, side != null && side.getAxis().isVertical() ? null : side);
    }
}
