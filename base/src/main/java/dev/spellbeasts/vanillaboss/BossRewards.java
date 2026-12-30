package dev.spellbeasts.vanillaboss;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.Rewards;
import dev.spellbeasts.rune.RuneItems;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;

/** What players get for a win over the Ender Dragon or the Wither, on top of the normal drops. */
final class BossRewards {
    /** As far as the boss bar of the dragon: everyone on the island. */
    private static final double DRAGON_RANGE = 192;
    private static final double WITHER_RANGE = 64;
    private static final int RUNES = 3;

    /** Whether a player has had the prize for the first win. Each player has a first time, also on a server. */
    private static final AttachmentType<Boolean> BEAT_DRAGON = once("beat_dragon");
    private static final AttachmentType<Boolean> BEAT_WITHER = once("beat_wither");

    /** Loads this class while the game starts, because attachments can't be registered later. */
    static void register() {
    }

    private static AttachmentType<Boolean> once(String name) {
        return AttachmentRegistry.create(Spellbeasts.id(name), builder -> builder.persistent(Codec.BOOL).copyOnDeath());
    }

    /** Two levels for everything with a rune the first time, one level every other time. */
    static void dragon(EnderDragon dragon) {
        for (ServerPlayer player : winners(dragon, DRAGON_RANGE)) {
            if (!raise(player, BEAT_DRAGON, player.hasAttached(BEAT_DRAGON) ? 1 : 2)) {
                player.sendSystemMessage(Component.translatable("spellbeasts.reward.boss_nothing"));
            }
        }
    }

    /** One level for everything with a rune the first time, full runes every other time or if there was nothing to raise. */
    static void wither(WitherBoss wither) {
        for (ServerPlayer player : winners(wither, WITHER_RANGE)) {
            if (player.hasAttached(BEAT_WITHER) || !raise(player, BEAT_WITHER, 1)) {
                player.getInventory().placeItemBackInInventory(new ItemStack(RuneItems.RUNE, RUNES), Prediction.SERVER_ONLY);
            }
        }
    }

    /** The first time only counts once it has done something, so nobody wastes it by coming without a rune. */
    private static boolean raise(ServerPlayer player, AttachmentType<Boolean> beaten, int levels) {
        boolean isRaised = Rewards.raiseAll(player, levels);
        if (isRaised) {
            player.setAttached(beaten, true);
        }
        return isRaised;
    }

    /** Everyone who is there and alive. Who broke the crystals or healed the others has won too. */
    private static List<ServerPlayer> winners(LivingEntity boss, double range) {
        if (!SpellbeastsConfig.get().runes) {
            return List.of();
        }
        return ((ServerLevel) boss.level()).getPlayers(player ->
                player.isAlive() && !player.isSpectator() && player.distanceTo(boss) <= range);
    }

    private BossRewards() {
    }
}
