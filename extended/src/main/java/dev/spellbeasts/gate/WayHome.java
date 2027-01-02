package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.journal.Deed;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Remembers the portal by which a player, a pet or a thing last went into the Rune Wilds, so that it comes out there again, and
 * where a player arrived the very first time.
 */
final class WayHome {
    private static final AttachmentType<GlobalPos> LAST_ENTRY = AttachmentRegistry.create(Spellbeasts.id("bookwild_entry"),
        builder -> builder.persistent(GlobalPos.CODEC).copyOnDeath());
    private static final AttachmentType<BlockPos> FIRST_ARRIVAL = AttachmentRegistry.create(Spellbeasts.id("bookwild_first_arrival"),
        builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());

    /**
     * Also for everyone who rides on it.
     *
     * @param exit the portal in the Rune Wilds by which they come out
     */
    static void remember(Entity entity, GlobalPos portal, BlockPos exit) {
        entity.getSelfAndPassengers().forEach(traveller -> {
            traveller.setAttached(LAST_ENTRY, portal);
            if (traveller instanceof ServerPlayer player) {
                if (!player.hasAttached(FIRST_ARRIVAL)) {
                    player.setAttached(FIRST_ARRIVAL, exit.immutable());
                }
                Deed.BOOKWILD_ENTERED.done(player);
            }
        });
    }

    /** Null if it never came in by one. */
    static @Nullable GlobalPos of(Entity entity) {
        return entity.getAttached(LAST_ENTRY);
    }

    /** The portal in the Rune Wilds by which this player came out the first time. Null if they never did. */
    static @Nullable BlockPos firstArrival(ServerPlayer player) {
        return player.getAttached(FIRST_ARRIVAL);
    }

    private WayHome() {
    }
}
