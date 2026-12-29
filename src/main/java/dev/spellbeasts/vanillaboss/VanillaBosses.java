package dev.spellbeasts.vanillaboss;

import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.Abyss;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What the Ender Dragon and the Wither have in common. */
public final class VanillaBosses {
    /** Everything they do hurts this much more, their vanilla attacks as well as the new ones. */
    private static final float DAMAGE = 1.25F;

    /** Whether this is one of the two, and the settings want it stronger. */
    static boolean isStronger(Entity entity) {
        return entity instanceof EnderDragon && SpellbeastsConfig.get().strongerDragon
                || entity instanceof WitherBoss && SpellbeastsConfig.get().strongerWither;
    }

    /** The damage of a hit, more if one of them is behind it. */
    public static float strengthen(DamageSource source, float damage) {
        return source.getEntity() != null && isStronger(source.getEntity()) ? damage * DAMAGE : damage;
    }

    /** Whether this creature stands in a circle on the ground, or jumps less than its own height over it. */
    static boolean isInside(LivingEntity entity, Vec3 middle, double radius) {
        Vec3 to = entity.position().subtract(middle);
        return to.horizontalDistance() < radius && to.y > -1 && to.y < 2;
    }

    /** Throws a creature, but never a player into lava or the void. */
    static void toss(LivingEntity victim, Vec3 direction, double speed) {
        if (!(victim instanceof Player && Abyss.isOnTheWay(victim.level(), victim.position(), direction, speed * Targets.THROW_LENGTH))) {
            Targets.toss(victim, direction, speed);
        }
    }

    private VanillaBosses() {
    }
}
