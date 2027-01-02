package dev.spellbeasts.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.lair.Lairs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * The lair that a map leads to.
 *
 * @param chunk where the game keeps the lair's structure start
 * @param at    where the trail ends
 */
record LairTarget(ResourceKey<Level> dimension, ResourceKey<Structure> structure, ChunkPos chunk, BlockPos at) {
    static final Codec<LairTarget> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(LairTarget::dimension),
            ResourceKey.codec(Registries.STRUCTURE).fieldOf("structure").forGetter(LairTarget::structure),
            ChunkPos.CODEC.fieldOf("chunk").forGetter(LairTarget::chunk),
            BlockPos.CODEC.fieldOf("at").forGetter(LairTarget::at)
    ).apply(instance, LairTarget::new));

    static LairTarget of(ServerLevel level, StructureStart lair) {
        return new LairTarget(level.dimension(), level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getResourceKey(lair.getStructure()).orElseThrow(),
                lair.getChunkPos(), Lairs.entrance(lair));
    }
}
