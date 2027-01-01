package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.BookwildSounds;
import dev.spellbeasts.config.ExtendedConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where a {@link Gate} leads. It works like a portal to the Nether, but one block in the Bookwild counts for more at home:
 * {@link ExtendedConfig#bookwildRatio}. The other end appears by itself unless there is a portal near enough already.
 */
public final class GateTravel {
    /** Portals nearer to each other than this share the one on the other side. In blocks of the Bookwild, so at home it is much more. */
    private static final int SHARE_WITHIN = 8;
    /** Between two portals that appear by themselves, so that none is built into another. */
    private static final int APART = 8;
    /** How far inside the world border one comes out. */
    private static final int FROM_BORDER = 24;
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
    public static BlockPos scaled(ServerLevel from, ServerLevel to, BlockPos pos) {
        double ratio = ExtendedConfig.get().bookwildRatio;
        double factor = to.dimension() == BookwildModule.DIMENSION ? 1 / ratio : ratio;
        WorldBorder border = to.getWorldBorder();
        return BlockPos.containing(inside(pos.getX() * factor, border.getMinX(), border.getMaxX()), 64, inside(pos.getZ() * factor, border.getMinZ(), border.getMaxZ()));
    }

    /** Somebody may have made a border smaller. What would come out behind it comes out at its edge. */
    private static double inside(double wanted, double min, double max) {
        double edge = Math.min(FROM_BORDER, (max - min) / 2);
        return Math.clamp(wanted, min + edge, max - edge);
    }

    /** The portal that this one leads to if it still stands, as far as anyone knows. */
    private static @Nullable BlockPos knownExit(ServerLevel from, ServerLevel to, BlockPos portal) {
        GateLinks links = GateLinks.of(from.getServer());
        BlockPos other = links.other(GlobalPos.of(from.dimension(), portal));
        if (other != null) {
            return other;
        }
        double within = SHARE_WITHIN * ExtendedConfig.get().bookwildRatio;
        if (to.dimension() != BookwildModule.DIMENSION) {
            return links.nearest(to.dimension(), scaled(from, to, portal), within);
        }
        // Not simply the nearest exit there: it may stand beside its exact place, and then belong to a portal far away from this one.
        BlockPos shared = links.exitOfNeighbour(from.dimension(), portal, within);
        return shared != null ? shared : links.nearestUnused(to.dimension(), scaled(from, to, portal), SHARE_WITHIN);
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
        return prepare(from, to, portal);
    }

    /** The same for somebody who stands in it, and may have a way back of their own. */
    static boolean prepare(ServerLevel from, BlockPos portal, Entity entity) {
        ServerLevel to = otherSide(from);
        if (to == null) {
            return false;
        }
        BlockPos entry = linkedEntry(from, to, entity, portal);
        if (entry == null) {
            return prepare(from, to, portal);
        }
        return Arrivals.isReady(to, entry) && (isUsable(to, entry) || prepare(from, to, portal));
    }

    private static boolean prepare(ServerLevel from, ServerLevel to, BlockPos portal) {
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
            WayHome.remember(entity, here);
        }
        return new TeleportTransition(to, spotBeside(to, entity, exit), Vec3.ZERO, entity.getYRot(), entity.getXRot(),
            TeleportTransition.PLACE_PORTAL_TICKET.then(GateTravel::playSound));
    }

    /** Several portals at home can share one in the Bookwild. Then everybody comes out of the one they went in by. */
    private static @Nullable BlockPos ownWayBack(ServerLevel from, ServerLevel to, Entity entity, BlockPos portal) {
        BlockPos entry = linkedEntry(from, to, entity, portal);
        return entry != null && isUsable(to, entry) ? entry : null;
    }

    /** Where they last went in, if that leads to this portal. It may be gone. */
    private static @Nullable BlockPos linkedEntry(ServerLevel from, ServerLevel to, Entity entity, BlockPos portal) {
        GlobalPos entry = WayHome.of(entity);
        return entry != null && entry.dimension() == to.dimension() && portal.equals(GateLinks.of(from.getServer()).other(entry)) ? entry.pos() : null;
    }

    private static BlockPos findOrBuildExit(ServerLevel from, ServerLevel to, GlobalPos here) {
        GateLinks links = GateLinks.of(from.getServer());
        BlockPos exit = knownExit(from, to, here.pos());
        while (exit != null && !isUsable(to, exit)) {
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

    /** Whether it still stands, and inside the world border. */
    private static boolean isUsable(ServerLevel level, BlockPos pos) {
        return level.getWorldBorder().getDistanceToBorder(pos.getX() + 0.5, pos.getZ() + 0.5) > 2 && level.getBlockState(pos).is(GateModule.PORTAL);
    }

    /** Level, dry ground for the other end. If there is none it stands on whatever is highest, on a floor of its own. */
    private static BlockPos chooseSite(ServerLevel level, BlockPos wanted) {
        GateLinks links = GateLinks.of(level.getServer());
        BlockPos free = null;
        for (BlockPos column : BlockPos.spiralAround(wanted, SEARCH, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(column) || links.nearest(level.dimension(), column, APART) != null) {
                continue;
            }
            if (free == null) {
                free = column.immutable();
            }
            BlockPos ground = surface(level, column);
            boolean isLevel = BlockPos.betweenClosedStream(ground.offset(-2, 0, -2), ground.offset(2, 0, 2)).allMatch(pos -> {
                BlockPos top = surface(level, pos);
                return Math.abs(top.getY() - ground.getY()) <= 1 && level.getBlockState(top.below()).getFluidState().isEmpty()
                    && level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP);
            });
            if (isLevel) {
                return ground;
            }
        }
        BlockPos column = free == null ? wanted : free;
        int highest = BlockPos.betweenClosedStream(column.offset(-2, 0, -2), column.offset(2, 0, 2)).mapToInt(pos -> surface(level, pos).getY()).max().orElseThrow();
        return column.atY(highest + 1);
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        // Asks the chunk, because the level answers with the bottom of the world while no player is near.
        return column.atY(level.getChunk(column).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) + 1);
    }

    private static void playSound(Entity entity) {
        entity.level().playSound(null, entity.blockPosition(), BookwildSounds.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.8F, 1);
    }

    // For the command

    /**
     * Takes a player to the Rune Wilds as if there were a portal where they stand, so there is one for the way home on the other
     * side. They wait here until the land there is made.
     */
    public static void visit(ServerPlayer player, Runnable then) {
        ServerLevel level = player.level();
        // No portal stands in the Nether or the End, so from there it is the same place in the Overworld.
        ServerLevel from = canStandIn(level) ? level : level.getServer().overworld();
        ServerLevel wild = otherSide(from);
        if (wild == null) {
            return;
        }
        BlockPos here = player.blockPosition();
        BlockPos exit = knownExit(from, wild, here);
        Arrivals.make(wild, exit != null ? exit : scaled(from, wild, here)).thenRunAsync(() -> {
            TeleportTransition trip = player.level() == level && !player.hasDisconnected() ? travel(from, player, here) : null;
            if (trip != null) {
                player.teleport(trip);
                then.run();
            }
        }, level.getServer());
    }

    /** Takes a player home to where they came in, or to their spawn point if there is no room. */
    public static void goHome(ServerPlayer player) {
        GlobalPos entry = WayHome.of(player);
        ServerLevel level = entry == null ? null : player.level().getServer().getLevel(entry.dimension());
        // Not into the portal itself, or it takes them straight back.
        Vec3 spot = level == null ? null : freeSpotBeside(level, player, entry.pos());
        player.teleport(spot == null ? player.findRespawnPositionAndUseSpawnBlock(false, GateTravel::playSound)
            : new TeleportTransition(level, spot, Vec3.ZERO, player.getYRot(), 0, TeleportTransition.PLACE_PORTAL_TICKET.then(GateTravel::playSound)));
    }

    /** Beside the key blocks, or on top of one if there is no room. */
    private static Vec3 spotBeside(ServerLevel level, Entity entity, BlockPos portal) {
        Vec3 spot = freeSpotBeside(level, entity, portal);
        return spot != null ? spot : Vec3.atBottomCenterOf(portal.south().above());
    }

    private static @Nullable Vec3 freeSpotBeside(ServerLevel level, Entity entity, BlockPos portal) {
        for (BlockPos pos : BlockPos.withinManhattan(portal, 4)) {
            boolean isInside = Math.abs(pos.getX() - portal.getX()) <= 1 && Math.abs(pos.getZ() - portal.getZ()) <= 1;
            Vec3 spot = isInside ? null : DismountHelper.findSafeDismountLocation(entity.getType(), level, pos, true);
            if (spot != null && level.getWorldBorder().isWithinBounds(spot)) {
                return spot;
            }
        }
        return null;
    }

    private GateTravel() {
    }
}
