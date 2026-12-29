package dev.spellbeasts.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.util.ModSounds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What a player knows about the creatures of this mod. It belongs to the player and not to the item, so losing the book
 * costs nothing. The server writes it, and only the player's own client gets a copy. {@link JournalKeeper} decides what is
 * written.
 *
 * @param pages  by the id of the creature. One that isn't installed any more keeps its page
 * @param pairs  the tooltip lines of the pairs the player has had in an item, by their text key
 * @param latest the page written last, where the book opens
 */
public record Journal(Map<Identifier, Page> pages, Map<String, Component> pairs, Optional<Identifier> latest) {
    public static final Journal EMPTY = new Journal(Map.of(), Map.of(), Optional.empty());

    private static final Codec<Journal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, Page.CODEC).optionalFieldOf("pages", Map.of()).forGetter(Journal::pages),
            Codec.unboundedMap(Codec.STRING, ComponentSerialization.CODEC).optionalFieldOf("pairs", Map.of())
                    .forGetter(Journal::pairs),
            Identifier.CODEC.optionalFieldOf("latest").forGetter(Journal::latest)
    ).apply(instance, Journal::new));

    private static final AttachmentType<Journal> TYPE = AttachmentRegistry.create(Spellbeasts.id("journal"), builder -> builder
            .persistent(CODEC).copyOnDeath()
            .syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.targetOnly()));

    /** Something new is in the journal. Only the player hears it. */
    private static final SoundEvent WRITE_SOUND = ModSounds.register("journal.write");

    /** Loads this class, which registers the attachment and the sound. */
    static void register() {
    }

    /** On the client, only the journal of the player who sits there is known. */
    public static Journal of(Player player) {
        return player.getAttachedOrElse(TYPE, EMPTY);
    }

    public Page page(Identifier creature) {
        return pages.getOrDefault(creature, Page.EMPTY);
    }

    /** The beasts a full journal needs. Without the curses, because nobody should have to carry one. */
    public static List<BeastType<?>> counted() {
        return BeastTypes.all().stream().filter(type -> !type.curse()).toList();
    }

    /** How many beasts have this note. Curses, Binders and Elders don't count, and neither do beasts that aren't installed. */
    public int count(Page.Note note) {
        return (int) counted().stream().filter(type -> page(type.id()).has(note)).count();
    }

    /** Whether every beast there is has been taken, and beaten without a scratch. */
    public boolean isComplete() {
        int beasts = counted().size();
        return count(Page.Note.TAKEN) == beasts && count(Page.Note.CLEAN) == beasts;
    }

    /**
     * Changes one page. The first thing ever written brings the book itself.
     *
     * @return whether that was news
     */
    static boolean write(ServerPlayer player, Identifier creature, UnaryOperator<Page> change) {
        Journal old = of(player);
        Page page = change.apply(old.page(creature));
        if (page.equals(old.page(creature))) {
            return false;
        }
        Map<Identifier, Page> pages = new LinkedHashMap<>(old.pages);
        pages.put(creature, page);
        save(player, new Journal(pages, old.pairs, Optional.of(creature)));
        if (old.pages.isEmpty()) {
            give(player);
        }
        return true;
    }

    /**
     * Notes a pair that this player has in an item now. One that is there already only gets its new numbers, without a sound.
     *
     * @return whether the player has it for the first time
     */
    static boolean writePair(ServerPlayer player, String key, Component line) {
        Journal old = of(player);
        Component before = old.pairs.get(key);
        if (line.equals(before)) {
            return false;
        }
        Map<String, Component> pairs = new LinkedHashMap<>(old.pairs);
        pairs.put(key, line);
        Journal now = new Journal(old.pages, pairs, old.latest);
        if (before == null) {
            save(player, now);
        } else {
            player.setAttached(TYPE, now);
        }
        return before == null;
    }

    private static void save(ServerPlayer player, Journal journal) {
        player.setAttached(TYPE, journal);
        player.connection.send(new ClientboundSoundEntityPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(WRITE_SOUND),
                SoundSource.PLAYERS, player, 1, 1, player.getRandom().nextLong()));
    }

    /**
     * Never the slot in use, because this happens in the middle of a fight. -1 if there is none, also for a dead player: the
     * first thing in the journal may be what killed them, and then it lies with the rest of what they carried.
     */
    private static int freeSlot(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; player.isAlive() && slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != inventory.getSelectedSlot() && inventory.getItem(slot).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    private static void give(ServerPlayer player) {
        if (!SpellbeastsConfig.isExtended()) {
            return;
        }
        ItemStack book = new ItemStack(JournalItem.JOURNAL);
        int slot = freeSlot(player);
        if (slot >= 0) {
            player.getInventory().setItem(slot, book);
        } else {
            player.spawnAtLocation(player.level(), book);
        }
        Deed.JOURNAL_BEGUN.done(player);
    }
}
