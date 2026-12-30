package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;

/** Ink flows, floats boats and puts out fires like water, but you can't see in it, and it stays in your eyes for a moment. */
public class InkFluid extends WaterFluid {
    /** Long enough that you surface half blind, short enough not to be a nuisance. */
    private static final int BLIND_TICKS = 50;

    public InkFluid(Fluid.Properties properties) {
        super(properties);
    }

    @Override
    public BlockState createLegacyBlock(FluidState state) {
        return BookwildBlocks.INK.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
    }

    /** Still ink is silent and shows nothing: water's bubbles would give away how deep it is. */
    @Override
    public void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
        if (!state.isSource() && !state.isFalling()) {
            super.animateTick(level, pos, state, random);
        }
    }

    @Override
    protected void entityInside(Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects) {
        super.entityInside(level, pos, entity, effects);
        // Only every tenth tick, so the effect isn't sent to the client all the time.
        if (entity instanceof ServerPlayer player && player.tickCount % 10 == 0 && player.isEyeInFluid(BookwildBlocks.INK_TAG)) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, true, false));
        }
    }
}
