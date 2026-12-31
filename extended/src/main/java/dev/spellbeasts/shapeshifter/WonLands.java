package dev.spellbeasts.shapeshifter;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;

/** The lands whose shapeshifter a player has beaten. The arenas go by it, so that nobody has to search for the last one. */
final class WonLands {
    private static final AttachmentType<List<Lands>> WON = AttachmentRegistry.create(Spellbeasts.id("won_lands"),
            builder -> builder.persistent(Lands.CODEC.listOf()).copyOnDeath());

    /** Loads this class while the game starts, because attachments can't be registered later. */
    static void register() {
    }

    static List<Lands> of(ServerPlayer player) {
        return player.getAttachedOrElse(WON, List.of());
    }

    static void add(ServerPlayer player, Lands lands) {
        if (!of(player).contains(lands)) {
            List<Lands> more = new ArrayList<>(of(player));
            more.add(lands);
            player.setAttached(WON, List.copyOf(more));
        }
    }

    /** One that this player hasn't beaten yet. After all of them any one, for whoever has lost a piece. */
    static Lands nextFor(ServerPlayer player, RandomSource random) {
        List<Lands> left = new ArrayList<>(List.of(Lands.values()));
        left.removeAll(of(player));
        return Util.getRandom(left.isEmpty() ? List.of(Lands.values()) : left, random);
    }

    private WonLands() {
    }
}
