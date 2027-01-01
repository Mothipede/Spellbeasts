package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.journal.Deed;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Remembers the portal by which a player, a pet or a thing last went into the Rune Wilds, so that it comes out there again. */
final class WayHome {
    private static final AttachmentType<GlobalPos> LAST_ENTRY = AttachmentRegistry.createPersistent(Spellbeasts.id("bookwild_entry"), GlobalPos.CODEC);

    /** Also for everyone who rides on it. */
    static void remember(Entity entity, GlobalPos portal) {
        entity.getSelfAndPassengers().forEach(traveller -> {
            traveller.setAttached(LAST_ENTRY, portal);
            if (traveller instanceof ServerPlayer player) {
                Deed.BOOKWILD_ENTERED.done(player);
            }
        });
    }

    /** Null if it never came in by one. */
    static @Nullable GlobalPos of(Entity entity) {
        return entity.getAttached(LAST_ENTRY);
    }

    private WayHome() {
    }
}
