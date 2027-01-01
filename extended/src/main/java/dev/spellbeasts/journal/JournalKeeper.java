package dev.spellbeasts.journal;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Tracks;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.item.Heating;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.power.Weapon;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Watches the players and writes their journals. The only place that decides what a player has learned, and that shows hints.
 */
public final class JournalKeeper {
    /** Who fights this long without seeing the trick gets a hint. A pause of more than {@link #BREAK} doesn't count. */
    private static final int HINT_AFTER = 60 * 20;
    private static final int BREAK = 20 * 20;
    /** After this long without a blow it is a new fight, and old wounds don't spoil a clean win. */
    private static final int FIGHT_OVER = 5 * 60 * 20;
    private static final int CLEAN_FROM_LEVEL = 3;
    private static final double SEES_TRICK_WITHIN = 24;
    /** So long after a blow or a hint the next hint may come, or it would wipe out a line the player is still reading. */
    private static final int QUIET = 4 * 20;

    /** The fights a player is in, by creature. Not saved: leaving the game ends them. */
    private static final AttachmentType<Map<Identifier, Fight>> FIGHTS = AttachmentRegistry.create(Spellbeasts.id("fights"),
            builder -> builder.initializer(HashMap::new).copyOnDeath());
    /** Whether the player was looking at a fire a second ago, so that one look counts as one. */
    private static final AttachmentType<Boolean> AT_FIRE = AttachmentRegistry.create(Spellbeasts.id("at_fire"));

    /** The game time from which a hint may come that isn't about a blow. Gone after a death, because a new life begins quietly. */
    private static final AttachmentType<Long> QUIET_FROM = AttachmentRegistry.create(Spellbeasts.id("quiet_from"));

    /** A player against one kind of creature, however many of them. */
    private static final class Fight {
        private long lastBlow;
        private long length;
        /** Whether the player has been hurt. */
        private boolean hurt;

        private Fight(long now) {
            lastBlow = now;
        }
    }

    public static void register() {
        Journal.register();
        Hint.register();
        Deed.register();
        JournalItem.register();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> afterBlow(victim, source, taken > 0));
        ServerLivingEntityEvents.AFTER_DEATH.register(JournalKeeper::afterDeath);
        Fighter.TRICK_WORKED.register(JournalKeeper::trickWorked);
        Tracks.PRINT_FOUND.register(JournalKeeper::printFound);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                server.getPlayerList().getPlayers().forEach(JournalKeeper::hintInQuiet);
            }
        });
    }

    // Fights

    /** The creature if it has a page, or null. Beasts that serve somebody, or that are only on loan, have none. */
    private static @Nullable Fighter foe(@Nullable Entity entity) {
        return entity instanceof Fighter fighter && !(fighter instanceof BeastEntity beast && beast.isBorrowed()) ? fighter : null;
    }

    private static Identifier idOf(Fighter foe) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType());
    }

    private static void afterBlow(LivingEntity victim, DamageSource source, boolean hurt) {
        if (victim instanceof ServerPlayer player) {
            Fighter foe = foe(source.getEntity());
            if (foe != null) {
                meet(player, foe).hurt |= hurt;
            }
        } else if (source.getEntity() instanceof ServerPlayer player && foe(victim) instanceof Fighter foe) {
            meet(player, foe);
            if (foe instanceof BeastEntity beast && beast.holdsPower()) {
                afterHit(player, beast, Weapon.of(source));
            }
        }
    }

    private static void afterHit(ServerPlayer player, BeastEntity beast, @Nullable Weapon weapon) {
        if (weapon != null && BeastItems.canHold(weapon.stack()) && !BeastItems.isHot(weapon.stack(), player.level())) {
            Hint.COLD.show(player);
        }
        if (beast.isWeak() && Journal.write(player, idOf(beast), page -> page.with(Page.Note.LIMPED))) {
            Deed.WEAKENED.done(player);
        }
    }

    private static void afterDeath(LivingEntity victim, DamageSource source) {
        if (victim instanceof ServerPlayer player) {
            // Fire, a fall and the like name nobody, but the game remembers who began it.
            Fighter killer = foe(source.getEntity() != null ? source.getEntity() : player.getKillCredit());
            if (killer != null) {
                meet(player, killer).hurt = true;
                Journal.write(player, idOf(killer), page -> withHint(page, killer));
            }
        } else if (source.getEntity() instanceof ServerPlayer player && foe(victim) instanceof Fighter foe) {
            meet(player, foe);
        }
    }

    /** Called for each blow between the two, whoever struck it. */
    private static Fight meet(ServerPlayer player, Fighter foe) {
        Identifier id = idOf(foe);
        Map<Identifier, Fight> fights = player.getAttachedOrCreate(FIGHTS);
        long now = player.level().getGameTime();
        Fight fight = fights.get(id);
        if (fight == null || now - fight.lastBlow > FIGHT_OVER) {
            fight = new Fight(now);
            fights.put(id, fight);
        }
        if (now - fight.lastBlow <= BREAK) {
            fight.length += now - fight.lastBlow;
        }
        fight.lastBlow = now;
        hush(player);
        boolean stuck = fight.length >= HINT_AFTER;
        Journal.write(player, id, page -> stuck ? withHint(page.with(Page.Note.MET), foe) : page.with(Page.Note.MET));
        return fight;
    }

    /** Who knows the trick needs no hint, and must not hear the quill for nothing. Bosses have no trick. */
    private static Page withHint(Page page, Fighter foe) {
        return page.has(Page.Note.TRICK) || foe.isBoss() ? page : page.with(Page.Note.HINT);
    }

    private static void printFound(ServerPlayer hunter, BeastEntity beast) {
        Journal.write(hunter, idOf(beast), page -> page.with(Page.Note.TRACKED));
        Deed.TRACKED.done(hunter);
    }

    /** Called when a creature's trick has worked. Everyone who sees it learns it, whoever did it. */
    public static void trickWorked(Fighter fighter) {
        Fighter foe = foe(fighter);
        if (foe == null) {
            return;
        }
        for (Entity entity : foe.level().players()) {
            if (entity instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                    && player.closerThan(foe, SEES_TRICK_WITHIN) && player.hasLineOfSight(foe)) {
                Journal.write(player, idOf(foe), page -> page.with(Page.Note.MET).with(Page.Note.TRICK));
                Deed.TRICK_SOLVED.done(player, Journal.of(player).count(Page.Note.TRICK));
            }
        }
    }

    // What becomes of a beast's power

    /**
     * Called when a player has a beast's power now.
     *
     * @param holder  the item or book it is in
     * @param wonBack whether it had broken out of this player's gear
     */
    public static void taken(ServerPlayer player, BeastEntity beast, ItemStack holder, boolean wonBack) {
        Identifier id = idOf(beast);
        won(player, beast);
        BoundBeast now = BeastItems.get(holder, id);
        Journal.write(player, id, page -> page.with(Page.Note.TAKEN).withLevel(now.level()));
        if (wonBack) {
            Deed.WON_BACK.done(player);
        }
        if (Journal.of(player).count(Page.Note.TAKEN) == Journal.counted().size()) {
            Deed.ALL_TAKEN.done(player);
        }
        if (!BeastItems.canHold(holder)) {
            Deed.CHAINED.done(player);
            return;
        }
        Deed.BOUND.done(player);
        Set<Family> families = Family.of(holder);
        if (families.contains(Family.TOOLS) || families.contains(Family.GUARD) || families.contains(Family.ARMOUR)) {
            Deed.BOUND_IN_GEAR.done(player);
        }
        notePairs(player, holder, families);
    }

    /** Writes down the pairs in the item. A new one is named in the chat, because a pair isn't something one would look for. */
    private static void notePairs(ServerPlayer player, ItemStack holder, Set<Family> families) {
        for (BoundBeast beast : BeastItems.beasts(holder)) {
            for (Family family : families) {
                Component line = beast.resolve() == null ? null : BeastTraits.of(beast.resolve()).power().describePair(holder, family, beast.level());
                if (line != null) {
                    notePair(player, line);
                    // A beast with two partners in the item puts both pairs in one line.
                    line.getSiblings().forEach(pair -> notePair(player, pair));
                    Deed.PAIRED.done(player);
                }
            }
        }
    }

    private static void notePair(ServerPlayer player, Component pair) {
        if (pair.getContents() instanceof TranslatableContents text
                && Journal.writePair(player, text.getKey(), MutableComponent.create(text))) {
            player.sendSystemMessage(pair.copy().withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * Called when a player has killed a beast and got only essence.
     *
     * @param cold false if a hot item was there but had no place for it
     */
    public static void lost(ServerPlayer player, BeastEntity beast, boolean cold) {
        won(player, beast);
        if (cold) {
            Journal.write(player, idOf(beast), page -> page.with(Page.Note.LOST));
            Hint.LOST.show(player);
            Deed.POWER_LOST.done(player);
        }
    }

    /** Ends the fight. */
    private static void won(ServerPlayer player, BeastEntity beast) {
        boolean clean = !meet(player, beast).hurt && beast.beastLevel() >= CLEAN_FROM_LEVEL;
        player.getAttachedOrCreate(FIGHTS).remove(idOf(beast));
        if (clean) {
            Journal.write(player, idOf(beast), page -> page.with(Page.Note.CLEAN));
        }
    }

    // Items

    /** Called whenever it is the turn of a power in a player's gear, just before. What it does then may still be nothing. */
    public static void used(PowerUse use) {
        Journal.write(use.player(), use.beast().id(), page -> page.withFamily(use.family()).withLevel(use.level()));
    }

    /** Called when a player has raised the beast in this item with essence. */
    public static void fed(ServerPlayer player, ItemStack holder, BoundBeast now) {
        Journal.write(player, now.type(), page -> page.withLevel(now.level()));
        Deed.FED.done(player);
        notePairs(player, holder, Family.of(holder));
    }

    /** Called when a player has heated an item: nobody has to tell them how any more. */
    public static void heated(ServerPlayer player) {
        Hint.HEAT.drop(player);
        Deed.HEATED.done(player);
    }

    // Hints between the fights

    private static void hush(ServerPlayer player) {
        player.setAttached(QUIET_FROM, player.level().getGameTime() + QUIET);
    }

    /** Once a second. Only for players who have a journal, because without a beast there is no reason to heat anything. */
    private static void hintInQuiet(ServerPlayer player) {
        if (!player.isAlive() || Journal.of(player).pages().isEmpty()
                || player.level().getGameTime() < player.getAttachedOrElse(QUIET_FROM, 0L)) {
            return;
        }
        if (Hint.JOURNAL.isDue(player)) {
            Hint.JOURNAL.show(player);
            hush(player);
        } else if (Hint.HEAT.isDue(player)) {
            lookForFire(player);
        }
    }

    private static void lookForFire(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        boolean atFire = BeastItems.canHold(held) && !BeastItems.isHot(held, player.level()) && Heating.fireAhead(player) != null;
        if (atFire && !player.getAttachedOrElse(AT_FIRE, false)) {
            Hint.HEAT.show(player);
        }
        player.setAttached(AT_FIRE, atFire);
    }

    private JournalKeeper() {
    }
}
