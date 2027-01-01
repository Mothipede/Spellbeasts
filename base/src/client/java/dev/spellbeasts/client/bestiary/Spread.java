package dev.spellbeasts.client.bestiary;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Two open pages.
 *
 * @param chapter the bookmark that it belongs to, counted from 0
 * @param name    what it is called in {@link dev.spellbeasts.bestiary.ReadPages}. It changes when the page is written anew
 * @param tells   everything one could find out that stands here
 * @param content writes it
 */
record Spread(int chapter, Supplier<String> name, Set<String> tells, Consumer<Pen> content) {
}
