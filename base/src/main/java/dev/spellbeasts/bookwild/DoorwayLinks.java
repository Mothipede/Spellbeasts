package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Remembers which page outside belongs to which page in the Bookwild. Saved with the world, shared by all players. */
public class DoorwayLinks extends SavedData {
    private static final Codec<DoorwayLinks> CODEC = Link.CODEC.listOf().xmap(DoorwayLinks::new, saved -> saved.links);
    // Vanilla wants a data fixer type for every file. Command storage is the usual choice for mods, because it is never rewritten.
    private static final SavedDataType<DoorwayLinks> TYPE = new SavedDataType<>(
        Spellbeasts.id("doorways"), () -> new DoorwayLinks(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final List<Link> links;

    private DoorwayLinks(List<Link> links) {
        this.links = new ArrayList<>(links);
    }

    static DoorwayLinks of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    Optional<Link> from(GlobalPos outside) {
        return links.stream().filter(link -> link.outside.equals(outside)).findFirst();
    }

    /** The doorway outside that made this page. Later doorways may lead here too; then this is the oldest. */
    Optional<Link> to(BlockPos wild) {
        return links.stream().filter(link -> link.wild.equals(wild)).findFirst();
    }

    /** The nearest page that already stands within {@code distance} blocks of this place in the Bookwild. */
    Optional<Link> near(BlockPos wild, int distance) {
        return links.stream().filter(link -> link.wild.closerThan(wild, distance)).min(Comparator.comparingDouble(link -> link.wild.distSqr(wild)));
    }

    void add(Link link) {
        links.add(link);
        setDirty();
    }

    /**
     * One doorway outside and the page it leads to. Several doorways can share a page.
     *
     * @param outside the lower half of the page outside the Bookwild
     * @param wild    the lower half of its permanent page inside
     * @param facing  the side of the inner page you come out on
     */
    record Link(GlobalPos outside, BlockPos wild, Direction facing) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("outside").forGetter(Link::outside),
            BlockPos.CODEC.fieldOf("wild").forGetter(Link::wild),
            Direction.CODEC.fieldOf("facing").forGetter(Link::facing)
        ).apply(i, Link::new));
    }
}
