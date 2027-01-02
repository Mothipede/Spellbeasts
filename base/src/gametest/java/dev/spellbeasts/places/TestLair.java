package dev.spellbeasts.places;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Stands in for a lair in the tests of the maps. No world makes one by itself, and nothing is built. */
public final class TestLair extends Structure {
    private static final MapCodec<TestLair> CODEC = simpleCodec(TestLair::new);
    private static final Identifier ID = Identifier.fromNamespaceAndPath("spellbeasts_test", "lair");
    private static final StructureType<TestLair> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
    private static final StructurePieceType.ContextlessType LOAD = Piece::new;
    private static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, LOAD);

    private TestLair(StructureSettings settings) {
        super(settings);
    }

    /** Has to be called before a world starts. */
    public static void register() {
    }

    /** Only written down, not built. */
    public static StructureStart start(Structure structure, ChunkPos chunk, BlockPos corner) {
        return new StructureStart(structure, chunk, 0, new PiecesContainer(List.of(new Piece(corner))));
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }

    private static final class Piece extends StructurePiece {
        private Piece(BlockPos corner) {
            super(PIECE, 0, new BoundingBox(corner).encapsulate(corner.offset(12, 15, 12)));
        }

        private Piece(CompoundTag tag) {
            super(PIECE, tag);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox chunk, ChunkPos chunkPos, BlockPos reference) {
        }
    }
}
