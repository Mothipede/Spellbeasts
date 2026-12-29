package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.journal.JournalKeeper;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.ModStats;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A chained book in the air. It catches the weak beast it hits, or else drops where it lands. */
public final class ThrownChainedBook extends ThrowableItemProjectile {
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("chained_book"));
    public static final EntityType<ThrownChainedBook> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
            EntityType.Builder.<ThrownChainedBook>of(ThrownChainedBook::new, MobCategory.MISC).noLootTable()
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).build(KEY));

    private ThrownChainedBook(EntityType<ThrownChainedBook> type, Level level) {
        super(type, level);
    }

    public ThrownChainedBook(Level level, LivingEntity thrower, ItemStack book) {
        super(TYPE, thrower, level, book);
    }

    /** Loads this class, which registers the entity. */
    public static void register() {
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CHAINED_BOOK;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer thrower = getOwner() instanceof ServerPlayer player && player.isAlive() ? player : null;
        BeastEntity beast = hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof BeastEntity it ? it : null;
        boolean owed = beast != null && thrower != null && beast.isOwedTo(thrower);
        ItemStack full = beast == null ? null : beast.catchInBook();
        if (full != null) {
            level.playSound(null, blockPosition(), ModSounds.BEAST_BIND, SoundSource.PLAYERS, 1, 1);
            level.sendParticles(ParticleTypes.ENCHANT, beast.getX(), beast.getY(0.5), beast.getZ(), 40, 0.5, 0.5, 0.5, 1);
        } else if (beast != null && thrower != null) {
            // An Elder, a packmate or a helper can't be caught at all, so nobody should go on hitting it for that.
            thrower.sendOverlayMessage(Component.translatable(
                    beast.isWeak() ? "spellbeasts.chained_book.no_hold" : "spellbeasts.chained_book.too_strong"));
        }
        if (full != null && thrower != null) {
            JournalKeeper.taken(thrower, beast, full, owed);
            thrower.awardStat(ModStats.BEASTS_CAUGHT);
            // Straight to the thrower, so that a caught beast can't fall into lava.
            thrower.getInventory().placeItemBackInInventory(full, Prediction.SERVER_ONLY);
        } else {
            spawnAtLocation(level, full != null ? full : getItem());
        }
        discard();
    }
}
