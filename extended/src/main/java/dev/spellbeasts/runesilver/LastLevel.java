package dev.spellbeasts.runesilver;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.rune.Rewards;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * What the first win over the boss of the bosses gives: every enchantment on gear with a rune rises, and from then on this player's
 * gear can go one level further, runesilver to two past the normal maximum and everything else to one. That boss isn't built yet: his death has to call
 * {@link #give}.
 */
public final class LastLevel {
    private static final AttachmentType<Boolean> HAS = AttachmentRegistry.create(Spellbeasts.id("last_level"),
            builder -> builder.persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
    /** One more than any beast or other boss gives. */
    private static final int LEVELS = 3;

    /** Loads this class while the game starts, because attachments can't be registered later. */
    static void register() {
    }

    /** Used on both sides. A client only knows it of its own player. */
    public static boolean has(Player player) {
        return player.hasAttached(HAS);
    }

    /** @return false if this player already has it. Then nothing happens. */
    public static boolean give(ServerPlayer player) {
        if (has(player)) {
            return false;
        }
        player.setAttached(HAS, true);
        player.sendSystemMessage(Component.translatable("spellbeasts.reward.last_level").withStyle(ChatFormatting.GOLD));
        Rewards.raiseAll(player, LEVELS);
        return true;
    }

    public static void take(ServerPlayer player) {
        player.removeAttached(HAS);
    }

    private LastLevel() {
    }
}
