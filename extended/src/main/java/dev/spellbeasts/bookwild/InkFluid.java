package dev.spellbeasts.bookwild;

import dev.spellbeasts.beast.lureangler.LureAnglerModule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;
import net.minecraft.world.phys.Vec3;

/**
 * The black lakes. It counts as water, but it's as thick as oil: you hardly move, it drags you down, your air runs out
 * fast and you see hardly three blocks far, like in black powder snow. The fog is in {@code OilFogMixin}. You can get out if
 * you turn back soon. A boat still floats on it.
 */
public class InkFluid extends WaterFluid {
    /** It stays on your legs for a moment after you get out. */
    private static final int SLOW_TICKS = 80;
    /** What is left of your movement each tick, on top of what water takes. */
    private static final double SIDEWAYS = 0.65, UPWARDS = 0.9, PULL_DOWN = 0.008;
    /** Air lost each tick on top of the one that water takes, so a breath lasts seven and a half seconds. */
    private static final int EXTRA_AIR = 1;
    /** Ticks for each block it spreads. Water takes 5, and lava 30. */
    private static final int SPREAD_TICKS = 22;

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
    public int getTickDelay(LevelReader level) {
        return SPREAD_TICKS;
    }

    @Override
    protected void entityInside(Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects) {
        super.entityInside(level, pos, entity, effects);
        if (!(entity instanceof LivingEntity swimmer) || swimmer.canBreatheUnderwater()
            || swimmer instanceof Player player && player.getAbilities().invulnerable) {
            return;
        }
        // Called once for every block of it that someone touches, but it should hold them only once.
        if (pos.equals(entity.blockPosition())) {
            Vec3 motion = entity.getDeltaMovement();
            entity.setDeltaMovement(motion.x * SIDEWAYS, (motion.y > 0 ? motion.y * UPWARDS : motion.y) - PULL_DOWN, motion.z * SIDEWAYS);
            entity.setSprinting(false);
            // Only every tenth tick, so the effect isn't sent to the client all the time.
            if (entity instanceof ServerPlayer player && player.tickCount % 10 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1, true, false));
            }
        }
        if (level.isClientSide() || !pos.equals(BlockPos.containing(entity.getEyePosition())) || !entity.isEyeInFluid(BookwildBlocks.INK_TAG)) {
            return;
        }
        // Respiration helps here as much as it does in water.
        if (!MobEffectUtil.hasWaterBreathing(swimmer) && swimmer.getAirSupply() > 0
            && level.getRandom().nextDouble() * (swimmer.getAttributeValue(Attributes.OXYGEN_BONUS) + 1) < 1) {
            swimmer.setAirSupply(Math.max(0, swimmer.getAirSupply() - LureAnglerModule.airLost(swimmer, EXTRA_AIR)));
        }
    }
}
