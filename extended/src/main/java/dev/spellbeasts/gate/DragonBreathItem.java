package dev.spellbeasts.gate;

import net.minecraft.core.Position;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SplashPotionItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A splash potion of Dragon's Breath. It hurts like one of harming, and it opens a {@link Gate} whose keys are set. */
final class DragonBreathItem extends SplashPotionItem {
    DragonBreathItem(Item.Properties properties) {
        super(properties);
    }

    /** What both kinds of bottle do besides what such a potion always does. */
    static void land(AbstractThrownPotion bottle, HitResult hit) {
        if (bottle.level() instanceof ServerLevel level) {
            level.sendParticles(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1), bottle.getX(), bottle.getY() + 0.2, bottle.getZ(), 80, 0.6, 0.2, 0.6, 0.03);
            Gate.breathe(level, hit.getLocation(), bottle.getOwner() instanceof Player player && player.isCreative());
        }
    }

    /** A game that is closed while it flies forgets what it was. Then it only hurts. */
    private static final class Thrown extends ThrownSplashPotion {
        Thrown(Level level, LivingEntity owner, ItemStack stack) {
            super(level, owner, stack);
        }

        Thrown(Level level, Position at, ItemStack stack) {
            super(level, at.x(), at.y(), at.z(), stack);
        }

        @Override
        protected void onHit(HitResult hit) {
            super.onHit(hit);
            land(this, hit);
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId());
    }

    @Override
    protected AbstractThrownPotion createPotion(ServerLevel level, LivingEntity owner, ItemStack stack) {
        return new Thrown(level, owner, stack);
    }

    @Override
    protected AbstractThrownPotion createPotion(Level level, Position at, ItemStack stack) {
        return new Thrown(level, at, stack);
    }
}
