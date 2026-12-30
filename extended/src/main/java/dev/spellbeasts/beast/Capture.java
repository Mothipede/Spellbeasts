package dev.spellbeasts.beast;

import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.journal.JournalKeeper;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Weapon;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.util.ModSounds;
import dev.spellbeasts.util.ModStats;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Decides what becomes of a beast that dies: a hot item takes it, a cold kill leaves essence. */
public final class Capture {
    /** Particles in the ribbon. */
    private static final int RIBBON = 60;

    /** @return whether a player killed it, so that its fate is settled */
    static boolean onDeath(ServerLevel level, BeastEntity beast, DamageSource source) {
        Weapon weapon = lastWeapon(level, beast, source);
        ServerPlayer killer = weapon != null ? weapon.player() : source.getEntity() instanceof ServerPlayer player ? player : null;
        if (beast.holdsPower()) {
            boolean taken = weapon != null && bind(level, beast, weapon);
            boolean passedOn = beast.onPowerLeaves(level, taken);
            ExtendedBeast extra = ExtendedBeast.of(beast);
            if (!passedOn && !extra.isBorrowed() && !extra.isOwed() && beast.winner() instanceof ServerPlayer winner) {
                // As in the base mod. One that came out of somebody's item was won before.
                Rewards.beaten(winner, beast);
            }
            // One that burns or falls to death after a player's blow is their kill too, unless it goes back to its owner.
            Player credited = killer != null || extra.isOwed() ? killer : beast.getLastHurtByPlayer();
            if (credited instanceof ServerPlayer player && !taken && !passedOn) {
                dropEssence(level, beast);
                // One that is hit with a hot weapon and then falls to its death wasn't lost for want of heat.
                JournalKeeper.lost(player, beast, weapon == null ? HotHits.recent(beast) == null : hotHolder(level, weapon) == null);
            }
        }
        return killer != null;
    }

    /** The weapon that this death goes back to, or null if no player used one. */
    public static @Nullable Weapon lastWeapon(ServerLevel level, Fighter victim, DamageSource source) {
        Weapon weapon = Weapon.of(source);
        // Fire and some powers kill a while after the blow, when the player may hold something else, even something hot.
        boolean late = source.is(DamageTypeTags.IS_FIRE) || source.is(PowerDamage.BEAST_POWER);
        Weapon hot = late ? HotHits.recent(victim) : null;
        return hot != null && (weapon == null || hotHolder(level, hot) != null) ? hot : weapon;
    }

    /**
     * Puts the power of someone who dies into the weapon that did it, if that is hot and has room, and tells the player.
     *
     * @return whether it is in the item now
     */
    public static boolean bind(ServerLevel level, Fighter victim, Weapon weapon) {
        ItemStack holder = hotHolder(level, weapon);
        BoundBeast bound = powerOf(victim);
        if (holder == null || bound == null) {
            return false;
        }
        ServerPlayer player = weapon.player();
        BeastItems.BindResult result = BeastItems.bind(holder, bound);
        if (!result.bound()) {
            explainRefusal(player, holder, result);
            return false;
        }
        BoundBeast now = BeastItems.get(holder, bound.type());
        player.sendOverlayMessage(Component.translatable(
                result == BeastItems.BindResult.MERGED ? "spellbeasts.bind.merged" : "spellbeasts.bind.done",
                now.displayName(), holder.getHoverName()));
        player.awardStat(ModStats.BEASTS_CAUGHT);
        level.playSound(null, victim.blockPosition(), ModSounds.BEAST_BIND, SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1), player.getZ(), 40, 0.5, 0.5, 0.5, 1);
        drawIn(level, victim, bound, player);
        // An Elder has a page of its own, and its power doesn't count as one more kind of beast.
        if (victim instanceof BeastEntity beast) {
            JournalKeeper.taken(player, beast, holder, ExtendedBeast.of(beast).isOwedTo(player));
        }
        return true;
    }

    /** What a hot weapon takes from it, or null if there is nothing to take. */
    private static @Nullable BoundBeast powerOf(Fighter victim) {
        return victim instanceof HoldsPower holder ? holder.powerToTake()
                : victim instanceof BeastEntity beast && beast.holdsPower() ? ExtendedBeast.of(beast).asBound() : null;
    }

    /** A ribbon in the power's colour runs from its old owner into the player's hand. */
    private static void drawIn(ServerLevel level, Fighter victim, BoundBeast bound, ServerPlayer player) {
        BeastType<?> type = bound.resolve();
        if (type == null) {
            return;
        }
        Vec3 hand = player.position().add(0, player.getBbHeight() * 0.6, 0)
                .add(Vec3.directionFromRotation(0, player.getYRot() + 40).scale(0.6));
        for (int i = 0; i < RIBBON; i++) {
            // The later ones take longer, so that they follow each other.
            level.sendParticles(new TrailParticleOption(hand, ARGB.opaque(type.color()), 10 + i / 2),
                    victim.getX(), victim.getY(0.5), victim.getZ(), 1, 0.25, 0.25, 0.25, 0);
        }
    }

    /** Tells the player at a hit, while there is still time to use another item, that this one won't take its power. */
    static void warn(Fighter victim, Weapon weapon) {
        BoundBeast bound = powerOf(victim);
        ItemStack holder = bound == null ? null : hotHolder(weapon.player().level(), weapon);
        if (holder != null) {
            // Tried on a copy, so that nothing changes yet.
            BeastItems.BindResult result = BeastItems.bind(holder.copy(), bound);
            if (!result.bound()) {
                explainRefusal(weapon.player(), holder, result);
            }
        }
    }

    private static void explainRefusal(ServerPlayer player, ItemStack holder, BeastItems.BindResult result) {
        String reason = result == BeastItems.BindResult.FULL ? "spellbeasts.bind.full" : "spellbeasts.bind.weaker";
        player.sendOverlayMessage(Component.translatable(reason, holder.getHoverName()));
    }

    /** The item that takes the beast, or null if the kill was cold. */
    private static @Nullable ItemStack hotHolder(ServerLevel level, Weapon weapon) {
        ServerPlayer player = weapon.player();
        if (weapon.projectile() == null && weapon.stack().isEmpty()) {
            // Bare hands: the player has to be on fire, and the chestplate takes it.
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            return player.isOnFire() && chest.is(ItemTags.CHEST_ARMOR) && BeastItems.canHold(chest) ? chest : null;
        }
        ItemStack original = BeastItems.original(weapon);
        return original != null && BeastItems.isHot(original, level) ? original : null;
    }

    private static void dropEssence(ServerLevel level, BeastEntity beast) {
        if (level.getGameRules().get(GameRules.MOB_DROPS)) {
            int count = 1 + level.getRandom().nextInt(3) + beast.beastLevel();
            beast.spawnAtLocation(level, Essence.of(beast.beastType(), count));
        }
    }

    private Capture() {
    }
}
