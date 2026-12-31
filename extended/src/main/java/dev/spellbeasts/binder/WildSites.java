package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The big places of the Bookwild: ruins of the Archivists with a dungeon below, and the open arenas of the people before them. */
public final class WildSites {
    static final StructureType<WildSiteStructure> SITE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("wild_site"),
            () -> WildSiteStructure.CODEC);
    static final StructurePieceType CHAPEL = piece("wild_ruin", ChapelRuin::new);
    static final StructurePieceType OBSERVATORY = piece("wild_observatory", ObservatoryRuin::new);
    static final StructurePieceType KEEP = piece("wild_keep", KeepRuin::new);
    static final StructurePieceType ARENA = piece("wild_arena", WildArenaPiece::new);

    private static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    public static void register() {
    }

    private WildSites() {
    }
}
