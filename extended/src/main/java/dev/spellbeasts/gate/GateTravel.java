package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.BookwildSounds;
import dev.spellbeasts.bookwild.Doorways;
import dev.spellbeasts.config.ExtendedConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where a {@link Gate} leads. It works like a portal to the Nether, but one block in the Bookwild counts for more at home:
 * {@link ExtendedConfig#bookwildScale}. The other end appears by itself unless there is a portal near enough already.
 */
final class GateTravel {
    /** In the Bookwild a portal this near is used instead of a new one. More than {@link #SEARCH}, or neighbours could miss each other's. */
    private static final int SHARE_THERE = 32;
    /** The same at home, in blocks of the Bookwild. */
    private static final int SHARE_HERE = 16;
    /** How far from the exact place to look for level ground. */
    private static final int SEARCH = 16;

    /** Portals only work between the Overworld and the Bookwild. */
    static boolean canStandIn(Level level) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == BookwildModule.DIMENSION;
    }

    private static @Nullable ServerLevel otherSide(ServerLevel level) {
        return canStandIn(level) ? level.getServer().getLevel(level.dimension() == Level.OVERWORLD ? BookwildModule.DIMENSION : Level.OVERWORLD) : null;
    }

    /** The place on the other side that belongs to this one, height aside. */
    static BlockPos scaled(ServerLevel from, ServerLevel to, BlockPos pos) {
        double scale = ExtendedConfig.get().bookwildScale;
        double factor = to.dimension() == BookwildModule.DIMENSION ? 1 / scale : scale;
        return to.getWorldBorder().clampToBounds(pos.getX() * factor, 64, pos.getZ() * factor);
    }

    private static double shareWithin(ServerLevel level) {
        return level.dimension() == BookwildModule.DIMENSION ? SHARE_THERE : SHARE_HERE * ExtendedConfig.get().bookwildScale;
    }

    /** The portal that this one leads to if it still stands, as far as anyone knows. */
    private static @Nullable BlockPos knownExit(ServerLevel from, ServerLevel to, BlockPos portal) {
        GateLinks links = GateLinks.of(from.getServer());
        BlockPos other = links.other(GlobalPos.of(from.dimension(), portal));
        return other != null ? other : links.nearest(to.dimension(), scaled(from, to, portal), shareWithin(to));
    }

    /**
     * Has the land behind this portal made, or whoever goes first would stop the server until it is.
     *
     * @return whether it is there
     */
    static boolean prepare(ServerLevel from, BlockPos portal) {
        ServerLevel to = otherSide(from);
        if (to == null) {
            return false;
        }
        BlockPos exit = knownExit(from, to, portal);
        return Arrivals.isReady(to, exit != null ? exit : scaled(from, to, portal));
    }

    static @Nullable TeleportTransition travel(ServerLevel from, Entity entity, BlockPos portal) {
        ServerLevel to = otherSide(from);
        if (to == null) {
            return null;
        }
        GlobalPos here = GlobalPos.of(from.dimension(), portal.immutable());
        BlockPos exit = ownWayBack(from, to, entity, portal);
        if (exit == null) {
            exit = findOrBuildExit(from, to, here);
        }
        if (to.dimension() == BookwildModule.DIMENSION) {
            Doorways.rememberEntry(entity, here);
        }
        return new TeleportTransition(to, spotBeside(to, entity, exit), Vec3.ZERO, entity.getYRot(), entity.getXRot(),
            TeleportTransition.PLACE_PORTAL_TICKET.then(GateTravel::playSound));
    }

    /** Several portals at home can share one in the Bookwild. Then everybody comes out of the one they went in by. */
    private static @Nullable BlockPos ownWayBack(ServerLevel from, ServerLevel to, Entity entity, BlockPos portal) {
        GlobalPos entry = Doorways.lastEntry(entity);
        return entry != null && entry.dimension() == to.dimension() && portal.equals(GateLinks.of(from.getServer()).other(entry))
            && isPortal(to, entry.pos()) ? entry.pos() : null;
    }

    private static BlockPos findOrBuildExit(ServerLevel from, ServerLevel to, GlobalPos here) {
        GateLinks links = GateLinks.of(from.getServer());
        BlockPos exit = knownExit(from, to, here.pos());
        while (exit != null && !isPortal(to, exit)) {
            links.remove(to.dimension(), exit);
            exit = knownExit(from, to, here.pos());
        }
        if (exit == null) {
            exit = chooseSite(to, scaled(from, to, here.pos()));
            Gate.build(to, exit);
            links.connect(GlobalPos.of(to.dimension(), exit), here.pos());
        }
        links.connect(here, exit);
        return exit;
    }

    private static boolean isPortal(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(GateModule.PORTAL);
    }

    /** Level, dry ground for the other end. If there is none it stands on whatever is highest, on a floor of its own. */
    private static BlockPos chooseSite(ServerLevel level, BlockPos wanted) {
        for (BlockPos column : BlockPos.spiralAround(wanted, SEARCH, Direction.EAST, Direction.SOUTH)) {
            BlockPos ground = surface(level, column);
            boolean isLevel = BlockPos.betweenClosedStream(ground.offset(-2, 0, -2), ground.offset(2, 0, 2)).allMatch(pos -> {
                BlockPos top = surface(level, pos);
                return Math.abs(top.getY() - ground.getY()) <= 1 && level.getBlockState(top.below()).getFluidState().isEmpty()
                    && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP);
            });
            if (isLevel && level.getWorldBorder().isWithinBounds(ground)) {
                return ground;
            }
        }
        int highest = BlockPos.betweenClosedStream(wanted.offset(-2, 0, -2), wanted.offset(2, 0, 2)).mapToInt(pos -> surface(level, pos).getY()).max().orElseThrow();
        return wanted.atY(highest + 1);
    }

    /** The block above the ground. Asks the chunk, because the level answers with the bottom of the world while nobody is near. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        return column.atY(level.getChunk(column).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) + 1);
    }

    /** Beside the key blocks, or on top of one if there is no room. */
    private static Vec3 spotBeside(ServerLevel level, Entity entity, BlockPos portal) {
        for (BlockPos pos : BlockPos.withinManhattan(portal, 4)) {
            boolean isInside = Math.abs(pos.getX() - portal.getX()) <= 1 && Math.abs(pos.getZ() - portal.getZ()) <= 1;
            Vec3 spot = isInside ? null : DismountHelper.findSafeDismountLocation(entity.getType(), level, pos, true);
            if (spot != null) {
                return spot;
            }
        }
        return Vec3.atBottomCenterOf(portal.south().above());
    }

    private static void playSound(Entity entity) {
        entity.level().playSound(null, entity.blockPosition(), BookwildSounds.DOORWAY_TRAVEL, SoundSource.PLAYERS, 0.8F, 1);
    }

    private GateTravel() {
    }
}
