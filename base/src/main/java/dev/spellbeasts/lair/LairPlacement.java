package dev.spellbeasts.lair;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/**
 * Spread like the game's own structures, but away from any number of others: the game only knows one. Underground that matters,
 * because a lair in the middle of a stronghold could take the way to the End.
 */
final class LairPlacement extends RandomSpreadStructurePlacement {
    static final MapCodec<RandomSpreadStructurePlacement> CODEC = RecordCodecBuilder.<LairPlacement>mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("spacing").forGetter(LairPlacement::spacing),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("separation").forGetter(LairPlacement::separation),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(LairPlacement::salt),
            Codec.list(ExclusionZone.CODEC).fieldOf("away_from").forGetter(placement -> placement.awayFrom)
    ).apply(instance, LairPlacement::new)).xmap(placement -> placement, placement -> (LairPlacement) placement);

    private final List<ExclusionZone> awayFrom;

    private LairPlacement(int spacing, int separation, int salt, List<ExclusionZone> awayFrom) {
        super(spacing, separation, RandomSpreadType.LINEAR, salt);
        this.awayFrom = awayFrom;
    }

    static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT, Spellbeasts.id("lair"), CODEC);
    }

    @Override
    public boolean applyInteractionsWithOtherStructures(ChunkGeneratorStructureState state, int x, int z) {
        return super.applyInteractionsWithOtherStructures(state, x, z)
                && awayFrom.stream().noneMatch(zone -> state.hasStructureChunkInRange(zone.otherSet(), x, z, zone.chunkCount()));
    }

    @Override
    public MapCodec<RandomSpreadStructurePlacement> codec() {
        return CODEC;
    }
}
