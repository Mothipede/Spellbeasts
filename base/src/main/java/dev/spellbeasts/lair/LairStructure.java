package dev.spellbeasts.lair;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Finds the spot for a lair of one group: {@code worldgen/structure/lair_<group>.json} says in which biomes and in which step,
 * and {@code worldgen/structure_set/lair_<group>.json} how often.
 */
public final class LairStructure extends Structure {
    static final MapCodec<LairStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            BeastGroup.CODEC.fieldOf("group").forGetter(LairStructure::group)
    ).apply(instance, LairStructure::new));

    /** The groups whose lairs can meet something that stands on the ground or in the sea. */
    private static final List<BeastGroup> ON_THE_SURFACE = Arrays.stream(BeastGroup.values())
            .filter(group -> group != BeastGroup.CAVES && group != BeastGroup.DEEP_CAVES && group != BeastGroup.NETHER).toList();
    /** Chunks. A piece is up to 100 blocks long and begins in the chunk of its lair. */
    private static final int FAR = 9;

    private final BeastGroup group;

    private LairStructure(StructureSettings settings, BeastGroup group) {
        super(settings);
        this.group = group;
    }

    public BeastGroup group() {
        return group;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        RandomSource random = context.random();
        List<LairDesign> designs = new ArrayList<>(Lairs.designs(group));
        Util.shuffle(designs, random);
        designs.sort(Comparator.comparing(design -> !design.isPickedFirst()));
        for (LairDesign design : designs) {
            for (int i = 0; i < design.tries(); i++) {
                int reach = design.reach();
                BlockPos column = context.chunkPos().getBlockAt(random.nextInt(16 + 2 * reach) - reach, 0, random.nextInt(16 + 2 * reach) - reach);
                Site site = new Site(context, column, Direction.Plane.HORIZONTAL.getRandomDirection(random));
                if (!site.mayBeHome()) {
                    continue;
                }
                // A cave is hard to find, so there the gate may be on any side of it.
                for (int turn = ON_THE_SURFACE.contains(group) ? 3 : 0; turn < 4; turn++) {
                    OptionalInt height = design.height(site);
                    if (height.isPresent() && site.isHome(0, height.getAsInt(), 0)) {
                        BlockPos door = column.atY(height.getAsInt());
                        Direction ahead = site.ahead();
                        Holder<Biome> biome = site.biome(0, door.getY(), 0);
                        return Optional.of(new GenerationStub(door, builder -> design.pieces(door, ahead, biome).forEach(builder::addPiece)));
                    }
                    site = site.turned();
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Whether a lair will be built here, for others that look for a spot. The game can only keep two kinds of structures apart by
     * where they might be, and lairs might be nearly everywhere. This finds out where they really are, the same way the game does.
     */
    public static boolean isAnyAt(GenerationContext context, BoundingBox box) {
        for (BeastGroup group : ON_THE_SURFACE) {
            var id = ResourceKey.create(Registries.STRUCTURE_SET, Spellbeasts.id("lair_" + group.getSerializedName()));
            StructureSet set = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getOrThrow(id).value();
            RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
            LairStructure lair = (LairStructure) set.structures().getFirst().structure().value();
            if (lair.biomes().stream().noneMatch(context.biomeSource().possibleBiomes()::contains)) {
                // Another dimension.
                continue;
            }
            int step = spread.spacing();
            int lastX = Math.floorDiv(context.chunkPos().x() + FAR, step);
            int lastZ = Math.floorDiv(context.chunkPos().z() + FAR, step);
            for (int x = Math.floorDiv(context.chunkPos().x() - FAR, step); x <= lastX; x++) {
                for (int z = Math.floorDiv(context.chunkPos().z() - FAR, step); z <= lastZ; z++) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(context.seed(), x * step, z * step);
                    if (chunk.getChessboardDistance(context.chunkPos()) <= FAR && lair.isAt(context, chunk, box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isAt(GenerationContext context, ChunkPos chunk, BoundingBox box) {
        GenerationContext own = new GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(), context.climateSampler(),
                context.randomState(), context.structureTemplateManager(), context.seed(), chunk, context.heightAccessor(), biomes()::contains);
        return findValidGenerationPoint(own).stream().flatMap(stub -> stub.getPiecesBuilder().build().pieces().stream())
                .anyMatch(piece -> piece.getBoundingBox().intersects(box));
    }

    @Override
    public StructureType<?> type() {
        return Lairs.LAIR;
    }
}
