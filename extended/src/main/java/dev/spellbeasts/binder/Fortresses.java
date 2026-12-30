package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.boss.BossType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jspecify.annotations.Nullable;

/**
 * The fortresses as part of the world. Where they stand and how often is data: {@code worldgen/structure/<elder>_fortress.json},
 * and in {@code worldgen/structure_set} the file {@code fortresses.json} for those of the Bookwild and
 * {@code overworld_fortresses.json} for those in the normal world. A fortress is only built once its boss is registered under the
 * same id, so a new boss needs nothing here.
 */
public final class Fortresses {
    static final StructureType<FortressStructure> FORTRESS =
            Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("fortress"), () -> FortressStructure.CODEC);
    static final StructurePieceType GATE = piece("fortress_gate", GatePiece::new);
    static final StructurePieceType ROOM = piece("fortress_room", RoomPiece::new);
    static final StructurePieceType KEY_HALL = piece("key_hall", KeyHallPiece::new);
    static final StructurePieceType ARENA = piece("fortress_arena", ArenaPiece::new);

    private static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    /** The boss that lives there, or null as long as it doesn't exist. */
    static @Nullable BossType<?> boss(Fortress fortress) {
        return BossType.all().stream().filter(boss -> boss.id().equals(Spellbeasts.id(fortress.id()))).findFirst().orElse(null);
    }

    public static void register() {
        FortressCommands.register();
    }

    private Fortresses() {
    }
}
