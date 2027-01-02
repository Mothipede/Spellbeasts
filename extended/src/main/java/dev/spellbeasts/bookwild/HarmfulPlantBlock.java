package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.InsideBlockEffectType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A plant you'd rather walk around: thorns that scratch, a mushroom that is poisonous or burns, or a flower that burns or freezes. Beasts don't mind them. */
public class HarmfulPlantBlock extends PaperPlantBlock {
    enum Harm { THORNS, POISON, FIRE, FROST }

    /** What the White Ice Bloom and the Frost Fern grow on besides soil. */
    static final TagKey<Block> FROZEN_GROUND = TagKey.create(Registries.BLOCK, Spellbeasts.id("frozen_ground"));
    private static final int POISON_TICKS = 70;
    /** Fire hurts once a second, so this is two hits. */
    private static final int FIRE_TICKS = 40;
    private final Harm harm;

    HarmfulPlantBlock(Harm harm, BlockBehaviour.Properties properties) {
        super(properties);
        this.harm = harm;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (!(entity instanceof Player player)) {
            return;
        }
        if (harm == Harm.THORNS) {
            player.makeStuckInBlock(state, new Vec3(0.8, 0.75, 0.8));
        }
        if (harm == Harm.FROST) {
            // The same as in powder snow, also that leather keeps it off.
            effects.apply(InsideBlockEffectType.FREEZE);
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        switch (harm) {
            case THORNS -> {
                // Like a berry bush, it only scratches those who move.
                if (player.getKnownMovement().horizontalDistanceSqr() > 1.0E-5) {
                    player.hurtServer(server, level.damageSources().sweetBerryBush(), 1.0F);
                }
            }
            case POISON -> {
                if (!player.hasEffect(MobEffects.POISON)) {
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
                }
            }
            case FIRE -> {
                if (player.getRemainingFireTicks() <= 0) {
                    player.igniteForTicks(FIRE_TICKS);
                }
            }
            case FROST -> { }
        }
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || harm == Harm.FROST && state.is(FROZEN_GROUND);
    }
}
