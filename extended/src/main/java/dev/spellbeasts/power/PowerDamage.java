package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Damage done by a power itself. It never sets off another power, and knocks nobody back. */
public final class PowerDamage {
    public static final ResourceKey<DamageType> BEAST_POWER = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("beast_power"));

    /** @param direct what touches the victim: the player, or a beast that helps the player */
    public static DamageSource source(ServerPlayer player, Entity direct) {
        return new DamageSource(player.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BEAST_POWER), direct, player);
    }

    /** Hurts the target in the player's name, if {@link PowerTargets#mayHarm} allows it. Players take half. */
    public static boolean hurt(ServerPlayer player, LivingEntity target, float amount) {
        return hurt(player, player, target, target, amount);
    }

    /**
     * The same with something that flies, so that shields and creatures safe from arrows stop it.
     *
     * @param direct what touches the victim
     * @param hit    the target itself, or the part of the Ender Dragon that was hit
     */
    public static boolean hurt(ServerPlayer player, Entity direct, LivingEntity target, Entity hit, float amount) {
        return target.level() instanceof ServerLevel level && PowerTargets.mayHarm(player, target)
                && hit.hurtServer(level, source(player, direct), target instanceof Player ? amount / 2 : amount);
    }

    private PowerDamage() {
    }
}
