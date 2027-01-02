package dev.spellbeasts.bookwild;

import com.mojang.serialization.MapCodec;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Any tree that the land wants to grow. Right beside the oil nothing lives, so there it is a dead one without leaves. */
public record LivingOrDeadTreeFeature(Holder<Feature> living) implements Feature {
    public static final MapCodec<LivingOrDeadTreeFeature> CODEC = Feature.CODEC.fieldOf("living").xmap(LivingOrDeadTreeFeature::new, LivingOrDeadTreeFeature::living);

    @Override
    public MapCodec<LivingOrDeadTreeFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        return LandmarkFeature.isBeach(level, random, origin) ? LandmarkFeature.deadTree(level, random, origin) : living.value().place(level, generator, random, origin);
    }

    @Override
    public Stream<Holder<Feature>> getSubFeatures() {
        return Stream.concat(Stream.of(living), living.value().getSubFeatures());
    }
}
