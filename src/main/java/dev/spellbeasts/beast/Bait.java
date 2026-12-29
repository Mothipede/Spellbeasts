package dev.spellbeasts.beast;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.util.Later;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * The one food each beast can't resist, {@link BeastType#bait}. Thrown on the ground by a player, it calls that beast from
 * the area, or brings one where and when it could appear. So you choose what you hunt, and where you fight it.
 *
 * <p>Only the item itself looks for beasts, once a second. The beasts look for nothing.
 */
final class Bait {
    /** Time to step back. */
    private static final int LIES_FOR = 5 * 20;
    private static final int INTERVAL = 20;
    private static final double RANGE = 64;
    private static final int PAUSE = 5 * 60 * 20;
    /** Game time from which bait may bring a new beast for this player again. */
    private static final AttachmentType<Long> NEXT_LURE = AttachmentRegistry.create(Spellbeasts.id("next_lure"),
            builder -> builder.persistent(Codec.LONG).copyOnDeath());

    static void register() {
        // Also comes when a chunk is loaded, and an unloaded item counts as removed, so nothing runs without need.
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (SpellbeastsConfig.isExtended() && entity instanceof ItemEntity item && BeastTypes.all().stream().anyMatch(type -> likes(type, item))) {
                Later.run(LIES_FOR, () -> call(item));
            }
        });
    }

    private static boolean likes(BeastType<?> type, ItemEntity item) {
        return type.bait() == item.getItem().getItem();
    }

    /** Calls everyone who likes it, again and again until it is gone. */
    private static void call(ItemEntity item) {
        // What drops from a sheep or a potato field is no bait, and neither is anything whose thrower has left. That ends here,
        // or a big farm would keep the server busy.
        if (item.isRemoved() || !(item.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        Later.run(INTERVAL, () -> call(item));
        if (player.level() == item.level() && item.closerThan(player, RANGE)) {
            BeastTypes.all().stream().filter(type -> likes(type, item)).forEach(type -> call(type, item, player));
        }
    }

    private static void call(BeastType<?> type, ItemEntity item, ServerPlayer player) {
        ServerLevel level = player.level();
        List<BeastEntity> near = level.getEntitiesOfClass(BeastEntity.class, item.getBoundingBox().inflate(RANGE),
                beast -> beast.beastType() == type && !beast.isBorrowed() && !beast.isNoAi() && beast.closerThan(item, RANGE)
                        // The owner of a den only comes to what lies near it.
                        && beast.isWithinHome(item.blockPosition()));
        if (near.isEmpty() && level.getGameTime() >= player.getAttachedOrElse(NEXT_LURE, 0L)) {
            BeastEntity beast = Hunts.lure(player, type);
            if (beast != null) {
                player.setAttached(NEXT_LURE, level.getGameTime() + PAUSE);
                near = List.of(beast);
            }
        }
        // All of a pack, or the others would guard the one that eats.
        near.forEach(beast -> beast.smell(item));
    }

    private Bait() {
    }
}
