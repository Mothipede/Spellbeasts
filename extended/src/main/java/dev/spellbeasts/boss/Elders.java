package dev.spellbeasts.boss;

import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.power.PlayerPowers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Finds bound Elders. Each has a power of its own, which works while its item is worn or in either hand. */
public final class Elders {
    /** Whether the player wears or holds the Elder that this boss leaves. Works on both sides. */
    public static boolean has(Player player, BossType<?> boss) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            BoundBeast beast = BeastItems.get(player.getItemBySlot(slot), boss.beast().id());
            if (beast != null && beast.elder()) {
                return true;
            }
        }
        return false;
    }

    /** Starts a pause for the power of this Elder. @return false, and nothing changes, while the last one still runs */
    public static boolean tryUse(ServerPlayer player, BossType<?> boss, int pauseTicks) {
        return PlayerPowers.of(player).tryUse(boss.id().toString(), player.level().getGameTime(), pauseTicks);
    }

    /** What the power of its own does, from the text {@code elder.<boss id>}, or null if this isn't an Elder. */
    public static @Nullable Component describe(BoundBeast beast) {
        return !beast.elder() ? null : BossType.all().stream()
                .filter(boss -> boss.beast() != null && boss.beast().id().equals(beast.type())).findFirst()
                .map(boss -> Component.translatable(boss.id().toLanguageKey("elder"))).orElse(null);
    }

    private Elders() {
    }
}
