package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.colosseum.Islands;
import dev.spellbeasts.gate.ColosseumWay;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * What the colosseum does around the fight of the {@link Founder}: it sits there again whenever somebody comes in who is alone
 * there, the islands are back then, and the way out is shut until it is beaten. So to fight it again, one goes in once more.
 */
final class FounderFight {
    /** Whether somebody has just come in, and it may have to come too. */
    private static boolean isExpected;

    static void register() {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
            if (to.dimension() == ColosseumModule.DIMENSION && to.players().stream().allMatch(other -> other == player)) {
                isExpected = true;
            }
        });
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            BlockPos middle = BlockPos.containing(ColosseumModule.MIDDLE);
            if (isExpected && level.dimension() == ColosseumModule.DIMENSION && level.isPositionEntityTicking(middle) && isArenaThere(level, middle)) {
                isExpected = false;
                sitDown(level);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> isExpected = false);
    }

    /**
     * Whether everything that is saved in the arena has been loaded, wherever in it the fight broke off. Or a second one would
     * come beside the one that is there.
     */
    private static boolean isArenaThere(ServerLevel level, BlockPos middle) {
        return ChunkPos.rangeClosed(ChunkPos.containing(middle), Math.ceilDiv(Founder.STAYS_WITHIN, 16))
                .allMatch(chunk -> level.areEntitiesLoaded(chunk.pack()));
    }

    private static void sitDown(ServerLevel level) {
        // One that is still fading away would open the way back in the middle of the new fight.
        level.getEntities(EntityTypeTest.forClass(Founder.class), Founder::isDeadOrDying).forEach(Founder::discard);
        List<? extends Founder> there = level.getEntities(EntityTypeTest.forClass(Founder.class), Founder::isAlive);
        if (!there.isEmpty()) {
            // The last fight may have ended without it, for example with the server.
            if (there.stream().allMatch(Founder::isWaiting)) {
                prepare(level);
            }
            return;
        }
        Founder founder = ShapeshifterModule.FOUNDER.entity().create(level, EntitySpawnReason.EVENT);
        founder.setBeastLevel(Fighter.WILD_LEVEL);
        // Looks at the gate.
        founder.snapTo(ColosseumModule.MIDDLE, 0, 0);
        founder.setYBodyRot(0);
        founder.setYHeadRot(0);
        // The way back is in the middle too, so it has to be shut before it sits there.
        prepare(level);
        level.addFreshEntity(founder);
    }

    /** All islands are whole again, and the way back is shut. */
    static void prepare(ServerLevel level) {
        if (isColosseum(level)) {
            Islands.restore(level);
            ColosseumWay.closeWayBack(level);
        }
    }

    /** @param left the health of the shape that this island belongs to, 1 to 0. At 0 it blows up. */
    static void setIsland(ServerLevel level, Lands lands, float left) {
        if (isColosseum(level)) {
            Islands.setHealth(level, lands.island(), left);
        }
    }

    /** The altar is empty again. */
    static void won(ServerLevel level) {
        if (isColosseum(level)) {
            ColosseumWay.useUpTablets(level);
        }
    }

    /** In the middle of the arena. */
    static void openWayBack(ServerLevel level) {
        if (isColosseum(level)) {
            ColosseumWay.openWayBack(level);
        }
    }

    private static boolean isColosseum(ServerLevel level) {
        return level.dimension() == ColosseumModule.DIMENSION;
    }

    private FounderFight() {
    }
}
