package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The big places of the Bookwild: ruins of the Archivists with a dungeon below, and the open arenas and altars of the people before them. */
public final class WildSites {
    static final StructureType<WildSiteStructure> SITE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("wild_site"),
            () -> WildSiteStructure.CODEC);
    static final StructurePieceType CHAPEL = piece("wild_ruin", ChapelRuin::new);
    static final StructurePieceType OBSERVATORY = piece("wild_observatory", ObservatoryRuin::new);
    static final StructurePieceType KEEP = piece("wild_keep", KeepRuin::new);
    static final StructurePieceType HAMLET = piece("wild_hamlet", HamletRuin::new);
    static final StructurePieceType ARENA = piece("wild_arena", WildArenaPiece::new);
    static final StructurePieceType CAVE_ARENA = piece("cave_arena", CaveArenaPiece::new);
    static final StructurePieceType ALTAR = piece("altar", AltarPiece::new);

    private static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    /** The ground right in front of the way into this ruin or arena, or up to this altar. */
    public static BlockPos entrance(StructureStart start) {
        if (start.getPieces().getFirst() instanceof AltarPiece altar) {
            return altar.front();
        }
        if (start.getPieces().getFirst() instanceof CaveArenaPiece arena) {
            return arena.front();
        }
        SitePiece site = (SitePiece) start.getPieces().getFirst();
        return site.world((site instanceof ArchivistRuin ? ArchivistRuin.SIZE : WildArenaPiece.SIZE) / 2, 0, 0);
    }

    /** Does nothing itself: calling it loads this class, and that registers the fields above. */
    public static void register() {
    }

    private WildSites() {
    }
}
