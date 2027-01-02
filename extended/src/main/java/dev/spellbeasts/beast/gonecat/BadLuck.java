package dev.spellbeasts.beast.gonecat;

import dev.spellbeasts.beast.Fighter;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The curse of the Omen Cat: some of what a player mines or kills leaves nothing but a puff of smoke. What somebody owned is never
 * lost: neither the contents of a block, nor what a mob wore, nor what another player carried.
 */
public final class BadLuck {
    private static final float CHANCE = 0.25F;

    /** Whether nothing drops from the block that this one has just mined. Rolls anew each time. */
    public static boolean spoilsBlock(ServerLevel level, @Nullable Entity miner, Vec3 middle, boolean holdsThings) {
        return !holdsThings && strikes(level, miner, middle);
    }

    /** Whether this creature leaves nothing. Beasts, Binders and bosses always leave what they have. */
    public static boolean spoilsKill(ServerLevel level, LivingEntity dead, @Nullable Entity killer) {
        return !(dead instanceof Player) && !(dead instanceof Fighter) && strikes(level, killer, dead.getBoundingBox().getCenter());
    }

    private static boolean strikes(ServerLevel level, @Nullable Entity who, Vec3 place) {
        boolean strikes = who instanceof Player player && player.hasEffect(GoneCatModule.CURSE.effect()) && level.getRandom().nextFloat() < CHANCE;
        if (strikes) {
            level.sendParticles(ParticleTypes.SMOKE, place.x, place.y, place.z, 14, 0.25, 0.25, 0.25, 0.01);
        }
        return strikes;
    }

    private BadLuck() {
    }
}
