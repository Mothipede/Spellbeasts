package dev.spellbeasts.bookwild;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A plant you'd rather walk around: thorns that catch and scratch you, or a mushroom that is poisonous to touch. Beasts don't mind either. */
public class HarmfulPlantBlock extends PaperPlantBlock {
    private static final int POISON_TICKS = 70;
    private final boolean thorns;

    private HarmfulPlantBlock(boolean thorns, BlockBehaviour.Properties properties) {
        super(properties);
        this.thorns = thorns;
    }

    static HarmfulPlantBlock thorny(BlockBehaviour.Properties properties) {
        return new HarmfulPlantBlock(true, properties);
    }

    static HarmfulPlantBlock poisonous(BlockBehaviour.Properties properties) {
        return new HarmfulPlantBlock(false, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (!(entity instanceof Player)) {
            return;
        }
        if (thorns) {
            entity.makeStuckInBlock(state, new Vec3(0.8, 0.75, 0.8));
            // Like a berry bush, it only scratches those who move.
            if (level instanceof ServerLevel server && entity.getKnownMovement().horizontalDistanceSqr() > 1.0E-5) {
                entity.hurtServer(server, level.damageSources().sweetBerryBush(), 1.0F);
            }
        } else if (entity instanceof ServerPlayer player && !player.hasEffect(MobEffects.POISON)) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
        }
    }
}
