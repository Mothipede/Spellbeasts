package dev.spellbeasts.lair;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.beast.BeastGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Finds the spot for a lair of one group: {@code worldgen/structure/lair_<group>.json} says in which biomes and in which step,
 * and {@code worldgen/structure_set/lair_<group>.json} how often.
 */
public final class LairStructure extends Structure {
    static final MapCodec<LairStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            BeastGroup.CODEC.fieldOf("group").forGetter(LairStructure::group)
    ).apply(instance, LairStructure::new));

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
        for (LairDesign design : designs) {
            for (int i = 0; i < design.tries(); i++) {
                int reach = design.reach();
                BlockPos column = context.chunkPos().getBlockAt(random.nextInt(16 + 2 * reach) - reach, 0, random.nextInt(16 + 2 * reach) - reach);
                Direction ahead = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                Site site = new Site(context, column, ahead);
                OptionalInt height = design.height(site);
                if (height.isPresent() && site.isHome(0, height.getAsInt(), 0)) {
                    BlockPos door = column.atY(height.getAsInt());
                    return Optional.of(new GenerationStub(door, builder ->
                            design.pieces(door, ahead, site.biome(0, door.getY(), 0)).forEach(builder::addPiece)));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return Lairs.LAIR;
    }
}
