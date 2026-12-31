package dev.spellbeasts.runesilver;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.rune.Rewards;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The second level past the maximum, which only the first win over the boss of the bosses gives. That boss isn't built yet: his death has to call {@link #give}. */
public final class LastLevel {
    private static final AttachmentType<Boolean> HAS = AttachmentRegistry.create(Spellbeasts.id("last_level"),
            builder -> builder.persistent(Codec.BOOL).copyOnDeath());

    /** Loads this class while the game starts, because attachments can't be registered later. */
    static void register() {
    }

    static boolean has(ServerPlayer player) {
        return player.hasAttached(HAS);
    }

    /**
     * Every enchantment on the runesilver with a rune that the player carries goes up a level at once, and from now on beasts can raise
     * all their runesilver to the last level.
     *
     * @return false if this player already has it. Then nothing happens.
     */
    public static boolean give(ServerPlayer player) {
        if (has(player)) {
            return false;
        }
        player.setAttached(HAS, true);
        player.sendSystemMessage(Component.translatable("spellbeasts.reward.last_level"));
        Rewards.raiseAll(player, 1, Runesilver::isGear);
        return true;
    }

    public static void take(ServerPlayer player) {
        player.removeAttached(HAS);
    }

    private LastLevel() {
    }
}
