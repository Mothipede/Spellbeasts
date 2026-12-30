package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Small places to find on the way. Each can be told from afar by its shape, has something to do and to take, and leads on: the
 * hide to a lair, the wagon to a camp, the reading room to a lair in the water.
 */
public final class Places {
    static final StructureType<PlaceStructure> PLACE =
            Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("place"), () -> PlaceStructure.CODEC);
    static final StructurePieceType HIDE = piece("hunters_hide", HidePiece::new);
    static final StructurePieceType WAGON = piece("broken_wagon", WagonPiece::new);
    static final StructurePieceType SUNKEN_ROOM = piece("sunken_reading_room", ReadingRoomPiece::inWater);

    static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/" + path));
    }

    public static void register() {
        PlaceStructure.Kind.add("hunters_hide", HidePiece::new, false);
        PlaceStructure.Kind.add("broken_wagon", WagonPiece::new, false);
        PlaceStructure.Kind.add("sunken_reading_room", ReadingRoomPiece::inWater, true);
    }

    private Places() {
    }
}
