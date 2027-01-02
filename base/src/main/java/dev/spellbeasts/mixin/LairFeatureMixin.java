package dev.spellbeasts.mixin;

import dev.spellbeasts.lair.LairKeeper;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.DeltaFeature;
import net.minecraft.world.level.levelgen.feature.FossilFeature;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.feature.HugeFungusFeature;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.LargeSpeleothemFeature;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.levelgen.feature.SpeleothemClusterFeature;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
import net.minecraft.world.level.levelgen.feature.SteppedColumnClusterFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps lava lakes, monster rooms and the like out of lairs. A lair comes later than these in its own chunk, but the chunk next
 * to it may be made after it, and what is placed there reaches over the border.
 */
@Mixin({LakeFeature.class, MonsterRoomFeature.class, GeodeFeature.class, FossilFeature.class, SpringFeature.class, DeltaFeature.class,
        SteppedColumnClusterFeature.class, HugeFungusFeature.class, LargeSpeleothemFeature.class, SpeleothemClusterFeature.class})
abstract class LairFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void spellbeasts$notInLairs(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> placed) {
        if (LairKeeper.isLairNear(level, origin)) {
            placed.setReturnValue(false);
        }
    }
}
