package dev.spellbeasts.lair;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * The lairs of the beasts, one kind of structure for each {@link BeastGroup}. A new one is a {@link LairDesign} with its pieces,
 * its line in {@link #register}, and the files {@code lair_<group>.json} in {@code worldgen/structure} and
 * {@code worldgen/structure_set}. The beast comes by itself, see {@link LairKeeper}.
 */
public final class Lairs {
    /** So close to the ground in front of the way in one has got there, in blocks. */
    private static final int AT_THE_ENTRANCE = 8;
    /** So far above or below the beast's place one is still in its room, and not on the land over it. */
    private static final int IN_THE_ROOM = 7;

    static final StructureType<LairStructure> LAIR =
            Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("lair"), () -> LairStructure.CODEC);
    /** What lies in the chest at the end, if a lair has nothing of its own. */
    public static final ResourceKey<LootTable> LOOT = loot("lair");

    private static final Map<BeastGroup, List<LairDesign>> DESIGNS = new EnumMap<>(BeastGroup.class);
    /** Those that are no longer built, but still stand in older worlds. */
    private static final List<LairDesign> RETIRED = new ArrayList<>();

    /** One line for each lair. Git keeps both sides when two branches add one. */
    public static void register() {
        LairPlacement.register();
        LairKeeper.register();
        LairLoot.register();
        add(new DesertLair());
        add(new PlainsLair());
        add(new ForestLair());
        add(new MountainLair());
        add(new JungleLair());
        add(new DeepCavesLair());
        add(new NetherLair());
        add(new WaterLair());
        add(new SwampLair());
        add(new SnowLair());
        add(new BurrowLair());
        add(new LibraryLair());
        add(new SunkenLair());
        // The quarry. To bring it back, add it like the others.
        RETIRED.add(new CavesLair());
    }

    private static void add(LairDesign design) {
        DESIGNS.computeIfAbsent(design.group(), group -> new ArrayList<>()).add(design);
    }

    /** All kinds of lairs of this group. */
    static List<LairDesign> designs(BeastGroup group) {
        return DESIGNS.getOrDefault(group, List.of());
    }

    /** The kind of lair that this piece belongs to. Pieces are classes inside of their design. */
    static LairDesign designOf(BeastGroup group, LairPiece piece) {
        return Stream.concat(designs(group).stream(), RETIRED.stream()).filter(design -> design.getClass() == piece.getClass().getEnclosingClass()).findFirst().orElseThrow();
    }

    /** All kinds of lairs there are. */
    static List<LairDesign> all() {
        return DESIGNS.values().stream().flatMap(List::stream).toList();
    }

    /** For the pieces of a lair. The id is saved in worlds. Call it from a constant of the {@link LairDesign}, not of the piece: it has to run while the game starts. */
    static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    /** {@code data/spellbeasts/loot_table/chests/<path>.json} */
    static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/" + path));
    }

    // For the rest of the mod

    /** Whether its beast has been beaten, so that it stays empty for ever. */
    public static boolean isBeaten(ServerLevel level, StructureStart start) {
        return start.getStructure() instanceof LairStructure lair && LairStates.of(level).isBeaten(lair.group(), start.getChunkPos());
    }

    /** The ground in front of the way in, where a map should lead. */
    public static BlockPos entrance(StructureStart start) {
        StructurePiece first = start.getPieces().getFirst();
        return first instanceof LairPiece piece ? piece.inWorld(piece.entrance()) : first.getBoundingBox().getCenter();
    }

    /** Where somebody waits who doesn't dare to go in: at the {@link #entrance}, or on the water above it. */
    static BlockPos waitingPlace(StructureStart start) {
        return start.getPieces().getFirst() instanceof LairPiece piece ? piece.waitingPlace() : entrance(start);
    }

    /** The way one walks in. */
    static Direction ahead(StructureStart start) {
        return start.getPieces().getFirst() instanceof LairPiece piece ? piece.ahead() : Direction.NORTH;
    }

    /** Whether this is in, on or under the lair, and not in front of its way in. */
    static boolean isInside(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece.getBoundingBox().isInside(pos) && (!(piece instanceof LairPiece part) || piece != start.getPieces().getFirst() || part.isPastTheWayIn(pos))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a map that leads there has done its work: at the way in, or in the beast's room for those who get in otherwise.
     * Anywhere in the lair isn't enough, because one can stand on top of it and still be 80 blocks away from the way in.
     */
    public static boolean hasReached(StructureStart start, BlockPos pos) {
        if (!(start.getPieces().getFirst() instanceof LairPiece)) {
            return start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().inflatedBy(3).isInside(pos));
        }
        BlockPos entrance = entrance(start);
        if (isNear(pos, entrance, AT_THE_ENTRANCE, AT_THE_ENTRANCE)) {
            return true;
        }
        return start.getPieces().stream().anyMatch(piece -> piece instanceof LairPiece room && room.home() != null
                && isNear(pos, room.inWorld(room.home()), room.homeRadius() + 2, IN_THE_ROOM));
    }

    private static boolean isNear(BlockPos pos, BlockPos place, int around, int height) {
        return Math.abs(pos.getY() - place.getY()) <= height && Math.hypot(pos.getX() - place.getX(), pos.getZ() - place.getZ()) <= around;
    }

    /** The lair that has a part at this place, beaten or not, or null. Never loads a chunk. */
    public static @Nullable StructureStart at(Level level, BlockPos pos) {
        return level instanceof ServerLevel server ? LairKeeper.near(server, pos, 0).stream()
                .filter(start -> start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(pos))).findFirst().orElse(null) : null;
    }

    private Lairs() {
    }
}
