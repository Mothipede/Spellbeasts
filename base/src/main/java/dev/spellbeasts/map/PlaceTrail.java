package dev.spellbeasts.map;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The trail to a building of the Archivists, in {@link TrailRunes}. A map with the component {@link MapsModule#LEADS_TO_PLACE} shows
 * it for as long as it is held, to the red cross on it. Anything else can show it for a while with {@link #show}.
 */
public final class PlaceTrail {
    /** So close to it one has arrived, and the trail ends. */
    private static final double ARRIVED = 16;
    private static final AttachmentType<PlaceTrail> TRAIL = AttachmentRegistry.create(Spellbeasts.id("place_trail"));

    private final Level level;
    /** The height doesn't count, because buildings stand on the surface. */
    private final BlockPos place;
    /** Until this game time. */
    private long until;
    /** Where the straight line to the place begins. */
    private @Nullable Vec3 from;

    private PlaceTrail(Level level, BlockPos place) {
        this.level = level;
        this.place = place;
    }

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.getGameTime() % 20 == 0) {
                level.players().forEach(player -> tick(level, player));
            }
        });
    }

    /** Shows this player the way to a place in the same dimension for so many seconds. */
    public static void show(ServerPlayer player, BlockPos place, int seconds) {
        PlaceTrail trail = player.getAttached(TRAIL);
        if (trail == null || trail.level != player.level() || trail.place.getX() != place.getX() || trail.place.getZ() != place.getZ()) {
            trail = new PlaceTrail(player.level(), place);
            player.setAttached(TRAIL, trail);
        }
        trail.until = Math.max(trail.until, player.level().getGameTime() + seconds * 20L);
    }

    private static void tick(ServerLevel level, ServerPlayer player) {
        for (ItemStack held : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            BlockPos cross = held.has(MapsModule.LEADS_TO_PLACE) ? crossOn(level, held) : null;
            if (cross != null) {
                show(player, cross, 1);
            }
        }
        PlaceTrail trail = player.getAttached(TRAIL);
        if (trail == null) {
            return;
        }
        if (trail.level != level || trail.until <= level.getGameTime() || !player.isAlive() || player.isSpectator()) {
            player.removeAttached(TRAIL);
            return;
        }
        trail.lead(level, player);
    }

    /** Where the red cross on this map is, or null if the map is of another dimension. */
    private static @Nullable BlockPos crossOn(ServerLevel level, ItemStack map) {
        MapId id = map.get(DataComponents.MAP_ID);
        MapItemSavedData land = id == null ? null : level.getMapData(id);
        if (land == null || land.dimension != level.dimension() || !map.has(DataComponents.MAP_DECORATIONS)) {
            return null;
        }
        return map.get(DataComponents.MAP_DECORATIONS).decorations().values().stream().filter(mark -> mark.type().is(MapDecorationTypes.RED_X))
                .map(mark -> BlockPos.containing(mark.x(), level.getSeaLevel(), mark.z())).findFirst().orElse(null);
    }

    private void lead(ServerLevel level, ServerPlayer player) {
        boolean isLoaded = level.getChunkSource().getChunkNow(place.getX() >> 4, place.getZ() >> 4) != null;
        BlockPos end = isLoaded ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place) : place;
        Vec3 way = Vec3.atBottomCenterOf(end);
        if (way.subtract(player.position()).horizontalDistance() < ARRIVED) {
            return;
        }
        from = TrailCourse.beginning(from, way, player.position());
        for (TrailCourse.Place mark : TrailCourse.of(level, player, end, from)) {
            TrailRunes.show(level, mark, level.getGameTime() / 20);
        }
    }
}
