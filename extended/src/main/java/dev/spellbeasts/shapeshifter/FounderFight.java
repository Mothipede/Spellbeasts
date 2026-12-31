package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.colosseum.Islands;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * What the colosseum does around the fight of the {@link Founder}: he sits there again whenever somebody comes in who is alone
 * there, the islands are back then, and the way out is shut until he is beaten. So to fight him again, one goes in once more.
 */
final class FounderFight {
    /** Whether somebody has just come in, and he may have to come too. */
    private static boolean isExpected;

    static void register() {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
            if (to.dimension() == ColosseumModule.DIMENSION && to.players().stream().allMatch(other -> other == player)) {
                isExpected = true;
            }
        });
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            BlockPos middle = BlockPos.containing(ColosseumModule.MIDDLE);
            // Not before the middle is there, or a second one would come beside the one that is saved with it.
            if (isExpected && level.dimension() == ColosseumModule.DIMENSION && level.isPositionEntityTicking(middle)
                    && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(middle))) {
                isExpected = false;
                sitDown(level);
            }
        });
    }

    private static void sitDown(ServerLevel level) {
        List<? extends Entity> there = level.getEntities(EntityTypeTest.forClass(Founder.class), Entity::isAlive);
        if (!there.isEmpty()) {
            return;
        }
        Founder founder = ShapeshifterModule.FOUNDER.entity().create(level, EntitySpawnReason.EVENT);
        founder.setBeastLevel(ShapeshifterModule.LEVEL);
        // Looks at the gate.
        founder.snapTo(ColosseumModule.MIDDLE, 0, 0);
        founder.setYBodyRot(0);
        founder.setYHeadRot(0);
        level.addFreshEntity(founder);
        prepare(level);
    }

    /** All islands are whole again. */
    static void prepare(ServerLevel level) {
        if (isColosseum(level)) {
            Islands.restore(level);
        }
    }

    /** @param left the health of the shape that this island belongs to, 1 to 0. At 0 it blows up. */
    static void setIsland(ServerLevel level, Lands lands, float left) {
        if (isColosseum(level)) {
            lands.island().ifPresent(island -> Islands.setHealth(level, island, left));
        }
    }

    /** The way out opens. */
    static void won(ServerLevel level) {
    }

    private static boolean isColosseum(ServerLevel level) {
        return level.dimension() == ColosseumModule.DIMENSION;
    }

    private FounderFight() {
    }
}
