package dev.spellbeasts.journal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.item.Family;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.util.StringRepresentable;

/**
 * What one player knows about one beast, Binder or Elder. Never changes; writing makes a new page.
 *
 * @param level    the best level the player has had of it, or 0
 * @param families the kinds of items in which the player has used its power
 */
public record Page(Set<Note> notes, int level, Set<Family> families) {
    static final Page EMPTY = new Page(Set.of(), 0, Set.of());

    private static final Codec<Family> FAMILY_CODEC = Codec.stringResolver(Family::key,
            key -> Arrays.stream(Family.values()).filter(family -> family.key().equals(key)).findFirst().orElse(null));

    static final Codec<Page> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            setOf(Note.CODEC, Note.class).optionalFieldOf("notes", Set.of()).forGetter(Page::notes),
            Codec.INT.optionalFieldOf("level", 0).forGetter(Page::level),
            setOf(FAMILY_CODEC, Family.class).optionalFieldOf("families", Set.of()).forGetter(Page::families)
    ).apply(instance, Page::new));

    /** The things that can be written on a page. The names are saved with the player. */
    public enum Note implements StringRepresentable {
        /** The player has stepped on its print. */
        TRACKED("tracked"),
        /** One of them has hit the other. */
        MET("met"),
        /** It has killed the player, or fought them for a while: they get a hint about its trick. */
        HINT("hint"),
        /** Its trick has worked before the player's eyes. */
        TRICK("trick"),
        /** The player has hit it while it limped, so that a chained book would have caught it. */
        LIMPED("limped"),
        /** The player has killed it cold and lost its power. */
        LOST("lost"),
        /** An item or a book of the player has taken it. */
        TAKEN("taken"),
        /** The player has beaten one of level III or higher without being hurt by it. */
        CLEAN("clean");

        private static final Codec<Note> CODEC = StringRepresentable.fromEnum(Note::values);
        private final String name;

        Note(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private static <E extends Enum<E>> Codec<Set<E>> setOf(Codec<E> codec, Class<E> type) {
        return codec.listOf().xmap(list -> copy(list, type), set -> set.stream().toList());
    }

    private static <E extends Enum<E>> Set<E> copy(Collection<E> from, Class<E> type) {
        EnumSet<E> set = EnumSet.noneOf(type);
        set.addAll(from);
        return set;
    }

    public boolean has(Note note) {
        return notes.contains(note);
    }

    /** This page with one more note. The same object if it is there already. */
    Page with(Note note) {
        if (has(note)) {
            return this;
        }
        Set<Note> more = copy(notes, Note.class);
        more.add(note);
        return new Page(more, level, families);
    }

    Page withFamily(Family family) {
        if (families.contains(family)) {
            return this;
        }
        Set<Family> more = copy(families, Family.class);
        more.add(family);
        return new Page(notes, level, more);
    }

    Page withLevel(int level) {
        return level <= this.level ? this : new Page(notes, level, families);
    }
}
