package dev.spellbeasts.gate;

import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** The same as {@link DragonBreathItem}, but it leaves a cloud. */
final class LingeringDragonBreathItem extends LingeringPotionItem {
    LingeringDragonBreathItem(Item.Properties properties) {
        super(properties);
    }

    private static final class Thrown extends ThrownLingeringPotion {
        Thrown(Level level, LivingEntity owner, ItemStack stack) {
            super(level, owner, stack);
        }

        Thrown(Level level, Position at, ItemStack stack) {
            super(level, at.x(), at.y(), at.z(), stack);
        }

        @Override
        protected void onHit(HitResult hit) {
            super.onHit(hit);
            DragonBreathItem.land(this, hit);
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
