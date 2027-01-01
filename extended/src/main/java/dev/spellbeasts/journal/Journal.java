package dev.spellbeasts.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * What a player has done with the creatures of this mod, which the advancements and the hints ask for. Nobody sees it: what there is
 * to read is in the {@link dev.spellbeasts.bestiary.Bestiary}. {@link JournalKeeper} decides what is written.
 *
 * @param pages  by the id of the creature. One that isn't installed any more keeps its page
 * @param pairs  the tooltip lines of the pairs the player has had in an item, by their text key
 */
public record Journal(Map<Identifier, Page> pages, Map<String, Component> pairs) {
    public static final Journal EMPTY = new Journal(Map.of(), Map.of());

    private static final Codec<Journal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, Page.CODEC).optionalFieldOf("pages", Map.of()).forGetter(Journal::pages),
            Codec.unboundedMap(Codec.STRING, ComponentSerialization.CODEC).optionalFieldOf("pairs", Map.of())
                    .forGetter(Journal::pairs)
    ).apply(instance, Journal::new));

    private static final AttachmentType<Journal> TYPE = AttachmentRegistry.create(Spellbeasts.id("journal"), builder -> builder
            .persistent(CODEC).copyOnDeath());

    /** Loads this class, which registers the attachment. */
    static void register() {
    }

    public static Journal of(Player player) {
        return player.getAttachedOrElse(TYPE, EMPTY);
    }

    public Page page(Identifier creature) {
        return pages.getOrDefault(creature, Page.EMPTY);
    }

    /** The beasts a full journal needs. Without the curses, because nobody should have to carry one. */
    public static List<BeastType<?>> counted() {
        return BeastTypes.all().stream().filter(type -> !BeastTraits.of(type).curse()).toList();
    }

    /** How many beasts have this note. Curses and Binders don't count, and neither do beasts that aren't installed. */
    public int count(Page.Note note) {
        return (int) counted().stream().filter(type -> page(type.id()).has(note)).count();
    }

    /**
     * Changes one page.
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
        player.setAttached(TYPE, new Journal(pages, old.pairs));
        if (old.pages.isEmpty()) {
            Deed.JOURNAL_BEGUN.done(player);
        }
        return true;
    }

    /**
     * Notes a pair that this player has in an item now. One that is there already only gets its new numbers.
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
        player.setAttached(TYPE, new Journal(old.pages, pairs));
        return before == null;
    }
}
