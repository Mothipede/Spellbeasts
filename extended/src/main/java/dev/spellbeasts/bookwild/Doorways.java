package dev.spellbeasts.bookwild;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.gate.GateTravel;
import dev.spellbeasts.item.ExtendedItems;
import dev.spellbeasts.journal.Deed;
import dev.spellbeasts.places.BuiltPiece;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The pages that lead home from the Bookwild, and the old way in, which {@link ExtendedConfig#bookshelfDoorways} turns back on. By
 * default one comes in by a portal: see {@link dev.spellbeasts.gate.Gate}.
 *
 * <p>The old way: a beast book used on one of two chiseled bookshelves, one block apart, opens a page between them for
 * half a minute. The first trip builds a permanent page on the other side, so there is always a way home.
 */
public final class Doorways {
    /** Books that open a page. The beast book is in it. */
    public static final TagKey<Item> OPENS = TagKey.create(Registries.ITEM, Spellbeasts.id("opens_bookwild"));

    /** The page outside that a player, a pet or a thing last went in by. Every page in the Bookwild leads it back there. */
    private static final AttachmentType<GlobalPos> LAST_ENTRY = AttachmentRegistry.createPersistent(Spellbeasts.id("bookwild_entry"), GlobalPos.CODEC);
    /** On players whose last death was in the Bookwild. Their only beast book may lie there, so an empty chained book opens one page. */
    private static final AttachmentType<Boolean> DIED_THERE = AttachmentRegistry.create(Spellbeasts.id("died_in_bookwild"),
        builder -> builder.persistent(Codec.BOOL).copyOnDeath());

    private static final int OPEN_TICKS = 30 * 20;
    /** Keeps the arrival loaded as long as a page is open, and a little longer. The game's own portal ticket is only half as long. */
    private static final TicketType ARRIVAL = new TicketType(OPEN_TICKS + 5 * 20, TicketType.FLAG_LOADING);
    /** How far to look for black spires, so that the first thing you see is worth it. */
    private static final int SPIRE_SEARCH = 640;
    /** A view this long is as good as any. */
    private static final int VIEW = 24;
    /** The page on the other side stands this far from the edge of the spires. */
    private static final int NEAREST = 12, FARTHEST = 28;
    /** A doorway whose page would stand this close to another one uses that one. */
    private static final int SHARE_WITHIN = 64;
    /** Covers every place where the page may stand and what you can see from there. */
    private static final int ARRIVAL_CHUNKS = 3;
    /** Pages that have just opened and whose land in the Bookwild is still being made. The game may finish it on another thread. */
    private static final Map<GlobalPos, CompletableFuture<?>> NOT_READY = new ConcurrentHashMap<>();

    private Doorways() {
    }

    static void register() {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Spellbeasts.id("bookwild_arrival"), ARRIVAL);
        // The next world opened in the same game must not wait for this one's land.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> NOT_READY.clear());
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!opens(player, player.getItemInHand(hand)) || !level.getBlockState(hit.getBlockPos()).is(Blocks.CHISELED_BOOKSHELF)
                || player.isSpectator() || !player.mayBuild()) {
                return InteractionResult.PASS;
            }
            // Success on both sides also keeps the book from calling its beast, or from being thrown.
            if (level instanceof ServerLevel server) {
                if (!open(server, hit.getBlockPos())) {
                    player.sendOverlayMessage(Component.translatable("message.spellbeasts.doorway.no_frame"));
                } else if (!player.getItemInHand(hand).is(OPENS)) {
                    player.removeAttached(DIED_THERE);
                }
            }
            return InteractionResult.SUCCESS;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof ServerPlayer player) {
                boolean there = player.level().dimension() == BookwildModule.DIMENSION;
                player.setAttached(DIED_THERE, there ? true : null);
                if (there && ExtendedConfig.get().bookshelfDoorways) {
                    player.sendSystemMessage(Component.translatable("message.spellbeasts.doorway.died_there"));
                }
            }
        });
    }

    /** Whether this player can open a page with this. Clients aren't told whether the page after a death is used up, so they only guess. */
    private static boolean opens(Player player, ItemStack book) {
        return ExtendedConfig.get().bookshelfDoorways && (book.is(OPENS) || book.is(ExtendedItems.CHAINED_BOOK) && (player.level().isClientSide()
            ? player.getLastDeathLocation().filter(place -> place.dimension() == BookwildModule.DIMENSION).isPresent()
            : player.hasAttached(DIED_THERE)));
    }

    /**
     * Opens a page beside this bookshelf.
     *
     * @return false if no second bookshelf stands one block away with two blocks of air between them
     */
    public static boolean open(ServerLevel level, BlockPos shelf) {
        // With stacked shelves, a click on the upper one still opens the page at the bottom.
        return level.getBlockState(shelf.below()).is(Blocks.CHISELED_BOOKSHELF) && openAt(level, shelf.below()) || openAt(level, shelf);
    }

    private static boolean openAt(ServerLevel level, BlockPos shelf) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos gap = shelf.relative(direction);
            if (!level.getBlockState(gap.relative(direction)).is(Blocks.CHISELED_BOOKSHELF)) {
                continue;
            }
            if (level.getBlockState(gap).is(BookwildBlocks.DOORWAY)) {
                return true; // already open
            }
            if (level.isEmptyBlock(gap) && level.isEmptyBlock(gap.above())) {
                placePage(level, gap, direction.getAxis(), false);
                level.scheduleTick(gap, BookwildBlocks.DOORWAY, OPEN_TICKS);
                GlobalPos outside = GlobalPos.of(level.dimension(), gap);
                CompletableFuture<?> land = prepareArrival(level, gap);
                NOT_READY.put(outside, land);
                // Only this one: the page may have closed and opened again meanwhile.
                land.whenComplete((done, failed) -> NOT_READY.remove(outside, land));
                level.playSound(null, gap, BookwildSounds.DOORWAY_OPEN, SoundSource.BLOCKS, 1.0F, 1.0F);
                return true;
            }
        }
        return false;
    }

    /** Whether the land behind the page at {@code foot} is there. Going through any earlier would stop the server until it is made. */
    public static boolean isReady(Level level, BlockPos foot) {
        return !NOT_READY.containsKey(GlobalPos.of(level.dimension(), foot));
    }

    /**
     * Starts loading the land where a trip from {@code foot} arrives. Done as soon as a page opens, or the first one through would
     * stop the server while the land is made.
     *
     * @return done when the land is there
     */
    static CompletableFuture<?> prepareArrival(ServerLevel level, BlockPos foot) {
        ServerLevel wild = level.getServer().getLevel(BookwildModule.DIMENSION);
        if (wild == null || wild == level) {
            return CompletableFuture.completedFuture(null);
        }
        BlockPos arrival = DoorwayLinks.of(level.getServer()).from(GlobalPos.of(level.dimension(), foot)).map(DoorwayLinks.Link::wild)
            .orElseGet(() -> {
                Spires spires = nearestSpires(wild, foot);
                return spires.edge().relative(spires.facing(), -(NEAREST + FARTHEST) / 2);
            });
        return wild.getChunkSource().addTicketAndLoadWithRadius(ARRIVAL, ChunkPos.containing(arrival), ARRIVAL_CHUNKS);
    }

    private static void placePage(WorldGenLevel level, BlockPos foot, Direction.Axis axis, boolean permanent) {
        BlockState page = BookwildBlocks.DOORWAY.defaultBlockState().setValue(DoorwayBlock.AXIS, axis).setValue(DoorwayBlock.PERMANENT, permanent);
        // Without shape updates, or the first half would fall shut before the second one stands.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(foot, page, flags);
        level.setBlock(foot.above(), page.setValue(DoorwayBlock.HALF, DoubleBlockHalf.UPPER), flags);
    }

    /**
     * The trip into the Bookwild from a page at {@code foot}. Makes the page on the other side if this is the first trip.
     * Also the entry for the test command, which may pass any position.
     */
    public static @Nullable TeleportTransition enter(ServerLevel from, Entity entity, BlockPos foot) {
        ServerLevel wild = from.getServer().getLevel(BookwildModule.DIMENSION);
        if (wild == null) {
            return null;
        }
        GlobalPos outside = GlobalPos.of(from.dimension(), foot);
        DoorwayLinks links = DoorwayLinks.of(from.getServer());
        DoorwayLinks.Link link = links.from(outside).orElse(null);
        if (link == null || !wild.getWorldBorder().isWithinBounds(link.wild())) {
            link = chooseArrival(wild, outside, links);
            links.add(link);
        }
        if (!wild.getBlockState(link.wild()).is(BookwildBlocks.DOORWAY)) {
            // The first trip, or someone removed the page with commands.
            buildPermanentPage(wild, link.wild(), link.facing());
        }
        Stream<Entity> travellers = entity.getSelfAndPassengers();
        if (entity instanceof ThrownEnderpearl) {
            // It brings its owner along.
            travellers = Stream.concat(travellers, ownerOf(entity));
        }
        travellers.forEach(traveller -> remember(traveller, outside));
        Vec3 spot = safeSpot(wild, entity, link.wild(), link.facing());
        return arriveAt(wild, spot != null ? spot : Vec3.atBottomCenterOf(link.wild()), link.facing().toYRot());
    }

    private static void remember(Entity traveller, GlobalPos outside) {
        traveller.setAttached(LAST_ENTRY, outside);
        if (traveller instanceof ServerPlayer player) {
            Deed.BOOKWILD_ENTERED.done(player);
        }
    }

    /** For those who come by a portal: every page in the Bookwild then leads them back to it. */
    public static void rememberEntry(Entity entity, GlobalPos portal) {
        entity.getSelfAndPassengers().forEach(traveller -> remember(traveller, portal));
    }

    /** The page or portal outside that this came in by, or null. */
    public static @Nullable GlobalPos lastEntry(Entity entity) {
        return entity.getAttached(LAST_ENTRY);
    }

    /** Whoever tamed or threw this, wherever they are now. */
    private static Stream<Entity> ownerOf(Entity entity) {
        return Stream.ofNullable(entity instanceof OwnableEntity pet ? pet.getOwner()
            : entity instanceof TraceableEntity thrown ? thrown.getOwner() : null);
    }

    /**
     * Where this goes home to: with the players on it, else to its owner's shelves, else where it came in itself, such as an
     * empty boat. Null if none of them ever came in by a page.
     */
    private static @Nullable GlobalPos homeOf(Entity entity) {
        return Stream.of(entity.getSelfAndPassengers().filter(ServerPlayer.class::isInstance), ownerOf(entity), entity.getSelfAndPassengers())
            .flatMap(Function.identity()).map(traveller -> traveller.getAttached(LAST_ENTRY)).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /**
     * The trip home from any page in the Bookwild. Players go to the bookshelves they came in by, or to their spawn point if
     * there is no safe place left there. Anything else follows the page's own link.
     */
    static @Nullable TeleportTransition leave(ServerLevel wild, Entity entity, BlockPos foot) {
        GlobalPos home = homeOf(entity);
        if (home == null) {
            home = DoorwayLinks.of(wild.getServer()).to(foot).map(DoorwayLinks.Link::outside).orElse(null);
        }
        ServerLevel level = home == null ? null : wild.getServer().getLevel(home.dimension());
        Vec3 spot = level == null ? null : safeSpot(level, entity, home.pos(), entity.getDirection());
        if (spot != null) {
            return arriveAt(level, spot, entity.getYRot());
        }
        return entity instanceof ServerPlayer player ? player.findRespawnPositionAndUseSpawnBlock(false, Doorways::playTravelSound) : null;
    }

    private static TeleportTransition arriveAt(ServerLevel level, Vec3 spot, float yaw) {
        return new TeleportTransition(level, spot, Vec3.ZERO, yaw, 0.0F, TeleportTransition.PLACE_PORTAL_TICKET.then(Doorways::playTravelSound));
    }

    private static void playTravelSound(Entity entity) {
        entity.level().playSound(null, entity.blockPosition(), BookwildSounds.DOORWAY_TRAVEL, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    /** The nearest place to stand in front of a page or close around it, or null if it's all blocked or dangerous. */
    private static @Nullable Vec3 safeSpot(ServerLevel level, Entity entity, BlockPos foot, Direction front) {
        for (BlockPos pos : BlockPos.withinManhattan(foot.relative(front), 2)) {
            // Never in the page itself, or you'd stand in the way of the next one through.
            BlockState there = level.getBlockState(pos);
            Vec3 spot = there.is(BookwildBlocks.DOORWAY) || there.is(GateModule.PORTAL) ? null
                : DismountHelper.findSafeDismountLocation(entity.getType(), level, pos, true);
            if (spot != null && level.getWorldBorder().isWithinBounds(spot)) {
                return spot;
            }
        }
        return null;
    }

    /** A place just outside the black spires, and the direction in which they lie. */
    private record Spires(BlockPos edge, Direction facing) {
    }

    /** The spires nearest to the same place outside. If there are none, any place will do. Needs no chunks. */
    private static Spires nearestSpires(ServerLevel wild, BlockPos outside) {
        // As a portal at this place would lead.
        BlockPos start = GateTravel.scaled(wild.getServer().overworld(), wild, outside).atY(48);
        Pair<BlockPos, Holder<Biome>> found = wild.findClosestBiome3d(biome -> biome.is(BookwildModule.BLACK_SPIRES), start, SPIRE_SEARCH, 32, 64);
        if (found == null || !wild.getWorldBorder().isWithinBounds(found.getFirst())) {
            return new Spires(start, Direction.NORTH);
        }
        BlockPos edge = found.getFirst();
        Direction facing = wayOutOf(wild, edge).getOpposite();
        while (isSpires(wild, edge)) {
            edge = edge.relative(facing, -4);
        }
        return new Spires(edge, facing);
    }

    /** Picks open ground just outside the nearest black spires, with the page facing them and as little as possible in the way of the view. */
    private static DoorwayLinks.Link chooseArrival(ServerLevel wild, GlobalPos outside, DoorwayLinks links) {
        Spires spires = nearestSpires(wild, outside.pos());
        Direction facing = spires.facing();
        BlockPos best = null;
        int bestView = -1;
        for (int back = NEAREST; back <= FARTHEST; back += 4) {
            for (int side = -16; side <= 16; side += 4) {
                BlockPos ground = surface(wild, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spires.edge().relative(facing, -back).relative(facing.getClockWise(), side));
                if (isOpenGround(wild, ground) && isOpenGround(wild, ground.relative(facing, 2)) && isFree(wild, ground, facing) && wild.getWorldBorder().isWithinBounds(ground)) {
                    int clear = clearView(wild, ground, facing);
                    if (clear > bestView) {
                        best = ground;
                        bestView = clear;
                    }
                }
            }
        }
        if (best == null) {
            // Nothing but ink around here: buildPermanentPage lays a floor on it.
            // On top of the highest thing there, so that nothing is lost.
            BlockPos foot = wild.getWorldBorder().clampToBounds(spires.edge().relative(facing, -NEAREST));
            best = foot.atY(floorOf(foot, facing).mapToInt(column -> surface(wild, Heightmap.Types.MOTION_BLOCKING, column).getY()).max().orElseThrow());
        }
        DoorwayLinks.Link arrival = new DoorwayLinks.Link(outside, best, facing);
        return links.near(best, SHARE_WITHIN).map(other -> new DoorwayLinks.Link(outside, other.wild(), other.facing())).orElse(arrival);
    }

    /** How many blocks you can see ahead from here before the first thing in the way, looking straight on and a little to both sides. */
    private static int clearView(ServerLevel wild, BlockPos ground, Direction facing) {
        Vec3 eye = Vec3.atBottomCenterOf(ground).add(0, 1.6, 0);
        for (int distance = 1; distance <= VIEW; distance++) {
            for (int turn = -30; turn <= 30; turn += 15) {
                if (!wild.isEmptyBlock(BlockPos.containing(eye.add(Vec3.directionFromRotation(0, facing.toYRot() + turn).scale(distance))))) {
                    return distance;
                }
            }
        }
        return VIEW + 1;
    }

    /** The block above the ground here. Asks the chunk, because the level answers with the bottom of the world while no player is near. */
    private static BlockPos surface(ServerLevel wild, Heightmap.Types type, BlockPos column) {
        return column.atY(wild.getChunk(column).getHeight(type, column.getX(), column.getZ()) + 1);
    }

    /** The compass direction in which the spires around {@code pos} end soonest. */
    private static Direction wayOutOf(ServerLevel wild, BlockPos pos) {
        for (int distance = 4; distance <= SPIRE_SEARCH; distance += 4) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (!isSpires(wild, pos.relative(direction, distance))) {
                    return direction;
                }
            }
        }
        return Direction.SOUTH;
    }

    /** Asks the biome source, so no chunks have to be made just to look. */
    private static boolean isSpires(ServerLevel wild, BlockPos pos) {
        return wild.getUncachedBiome(pos.getX(), pos.getY(), pos.getZ()).is(BookwildModule.BLACK_SPIRES);
    }

    /** Whether this is just above the natural ground, and not in a tree, on a rock or over ink. */
    private static boolean isOpenGround(ServerLevel wild, BlockPos pos) {
        BlockState ground = wild.getBlockState(pos.below());
        return ground.is(BookwildBlocks.PAPER_TURF) || ground.is(BookwildBlocks.CRIMSON_MOSS);
    }

    /** The twelve columns that a permanent page takes: the page between its shelves, one step behind it and two in front. */
    private static Stream<BlockPos> floorOf(BlockPos foot, Direction facing) {
        Direction side = facing.getClockWise();
        return BlockPos.betweenClosedStream(foot.relative(facing, -1).relative(side, -1), foot.relative(facing, 2).relative(side, 1));
    }

    /** Whether nothing but air and grass would give way to a page here. */
    private static boolean isFree(ServerLevel wild, BlockPos foot, Direction facing) {
        return floorOf(foot, facing).allMatch(column -> wild.getBlockState(column).canBeReplaced()
            && wild.getBlockState(column.above()).canBeReplaced() && wild.getBlockState(column.above(2)).canBeReplaced());
    }

    /**
     * A page that never closes, in the same frame players build: two chiseled bookshelves, here with candles, on a small
     * floor with room to step out. Also used when the terrain is made, for the pages scattered through the Bookwild.
     */
    static void buildPermanentPage(WorldGenLevel level, BlockPos foot, Direction facing) {
        floorOf(foot, facing).forEach(column -> {
            for (int up = 0; up < 3; up++) {
                level.setBlock(column.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            if (!level.getBlockState(column.below()).isFaceSturdy(level, column.below(), Direction.UP)) {
                level.setBlock(column.below(), BookwildBlocks.SHELF_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            }
        });
        Direction side = facing.getClockWise();
        for (int across = -1; across <= 1; across += 2) {
            BlockPos shelf = foot.relative(side, across);
            level.setBlock(shelf, Finds.shelf(facing), Block.UPDATE_ALL);
            level.setBlock(shelf.above(), BuiltPiece.candles(2), Block.UPDATE_ALL);
        }
        placePage(level, foot, side.getAxis(), true);
    }
}
