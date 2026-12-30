package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The chains Catchers have put on a player. They fall off together, some time after the last one. Never saved.
 *
 * @param until the game time at which they fall off
 */
public record Chains(int count, long until) {
    /** With this many a Catcher takes a beast. */
    public static final int FULL = 3;
    private static final int LAST = 200;

    private static final StreamCodec<ByteBuf, Chains> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Chains::count, ByteBufCodecs.VAR_LONG, Chains::until, Chains::new);
    /** The player's own client shows them, so it is told. */
    private static final AttachmentType<Chains> TYPE = AttachmentRegistry.create(Spellbeasts.id("chains"),
            builder -> builder.syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** Loads this class, which registers the attachment. */
    static void register() {
    }

    /** How many the player wears right now. Works on both sides. */
    public static int on(Player player) {
        Chains chains = player.getAttached(TYPE);
        return chains == null || chains.until <= player.level().getGameTime() ? 0 : chains.count;
    }

    /** Sets the number, and starts the time again. */
    public static void set(ServerPlayer player, int count) {
        player.setAttached(TYPE, count <= 0 ? null : new Chains(count, player.level().getGameTime() + LAST));
    }
}
