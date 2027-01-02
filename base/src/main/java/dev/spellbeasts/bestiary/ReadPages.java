package dev.spellbeasts.bestiary;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * What a player has already looked at in their {@link Bestiary}: pages, by {@link #page}, and finds. So the ink writes itself only once,
 * and a bookmark knows whether there is news. The book on the client tells the server, which keeps it with the player.
 */
public record ReadPages(Set<String> read) implements CustomPacketPayload {
    private static final int LONGEST = 128;
    /** More than the book could ever have. It keeps a broken client from filling the save. */
    private static final int MOST = 1000;
    private static final ReadPages NONE = new ReadPages(Set.of());
    private static final Codec<ReadPages> CODEC = Codec.STRING.listOf().xmap(list -> new ReadPages(Set.copyOf(list)), one -> List.copyOf(new TreeSet<>(one.read)));
    private static final StreamCodec<ByteBuf, ReadPages> STREAM_CODEC = ByteBufCodecs.stringUtf8(LONGEST).apply(ByteBufCodecs.list(MOST))
            .map(list -> new ReadPages(Set.copyOf(list)), one -> List.copyOf(one.read));
    private static final AttachmentType<ReadPages> ATTACHMENT = AttachmentRegistry.create(Spellbeasts.id("bestiary_read"), builder -> builder
            .persistent(CODEC).copyOnDeath()
            .syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    public static final Type<ReadPages> TYPE = new Type<>(Spellbeasts.id("bestiary_read"));

    static void register() {
        PayloadTypeRegistry.serverboundPlay().register(TYPE, STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (news, context) -> note(context.player(), news.read));
    }

    /** @param name a page as it is now. One that is written anew, because its beast has been met, needs another name */
    public static String page(String name) {
        return "page/" + name;
    }

    public static Set<String> of(Player player) {
        return player.getAttachedOrElse(ATTACHMENT, NONE).read;
    }

    static void note(ServerPlayer player, Set<String> news) {
        Set<String> all = new HashSet<>(of(player));
        Bestiary known = Bestiary.of(player);
        news.stream().filter(one -> one.startsWith("page/") || known.knows(one)).limit(Math.max(0, MOST - all.size())).forEach(all::add);
        player.setAttached(ATTACHMENT, new ReadPages(Set.copyOf(all)));
    }

    @Override
    public Type<ReadPages> type() {
        return TYPE;
    }
}
