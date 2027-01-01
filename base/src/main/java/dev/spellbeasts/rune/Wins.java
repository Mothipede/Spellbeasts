package dev.spellbeasts.rune;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/**
 * The advancements for beating beasts. The game can't tell a rare one or a shared win apart, so the criteria in those files
 * never come true by themselves and are only names, given here: the beast's own, with {@code _rare} behind it where a file
 * asks for both.
 */
final class Wins {
    private static final String ANY = "any";

    static void count(ServerPlayer player, BeastEntity beast) {
        String name = beast.beastType().id().getPath();
        boolean isRare = beast.countsAsRare();
        give(player, "beast", ANY);
        give(player, "all_beasts", isRare ? name + "_rare" : name);
        give(player, "spell_boss", isRare ? name + "_rare" : name);
        if (isRare) {
            give(player, "rare_beast", name);
            give(player, "rare_spell_boss", name);
        }
    }

    /** Does nothing if that one doesn't ask for this beast. */
    private static void give(ServerPlayer player, String advancement, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(Spellbeasts.id(advancement));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    private Wins() {
    }
}
