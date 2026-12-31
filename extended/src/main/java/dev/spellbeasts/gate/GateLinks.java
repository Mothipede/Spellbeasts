package dev.spellbeasts.gate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Every portal to or from the Bookwild and where it leads. Saved with the world. A portal that was broken stays in here until
 * somebody would come out of it.
 */
final class GateLinks extends SavedData {
    private static final Codec<GateLinks> CODEC = Link.CODEC.listOf().xmap(GateLinks::new, saved -> saved.links);
    // The same choice as in DoorwayLinks.
    private static final SavedDataType<GateLinks> TYPE = new SavedDataType<>(
        Spellbeasts.id("portals"), () -> new GateLinks(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** @param other the portal in the other dimension that this one leads to, once somebody has gone through */
    private record Link(GlobalPos portal, Optional<BlockPos> other) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.fieldOf("portal").forGetter(Link::portal),
            BlockPos.CODEC.optionalFieldOf("other").forGetter(Link::other)
        ).apply(i, Link::new));
    }

    private final List<Link> links;

    private GateLinks(List<Link> links) {
        this.links = new ArrayList<>(links);
    }

    static GateLinks of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    void add(ResourceKey<Level> dimension, BlockPos portal) {
        put(new Link(GlobalPos.of(dimension, portal.immutable()), Optional.empty()));
    }

    void connect(GlobalPos portal, BlockPos other) {
        put(new Link(portal, Optional.of(other.immutable())));
    }

    private void put(Link link) {
        links.removeIf(old -> old.portal.equals(link.portal));
        links.add(link);
        setDirty();
    }

    /** Also cuts what leads to it. */
    void remove(ResourceKey<Level> dimension, BlockPos portal) {
        links.removeIf(link -> link.portal.equals(GlobalPos.of(dimension, portal)));
        links.replaceAll(link -> link.portal.dimension() != dimension && link.other.filter(portal::equals).isPresent()
            ? new Link(link.portal, Optional.empty()) : link);
        setDirty();
    }

    @Nullable BlockPos other(GlobalPos portal) {
        return links.stream().filter(link -> link.portal.equals(portal)).findFirst().flatMap(Link::other).orElse(null);
    }

    /** The portal of this dimension that is nearest to this column, no matter how high it is. */
    @Nullable BlockPos nearest(ResourceKey<Level> dimension, BlockPos column, double within) {
        Link found = nearest(dimension, column, within, link -> true);
        return found == null ? null : found.portal.pos();
    }

    /** The same, but only one that nobody comes out of yet. */
    @Nullable BlockPos nearestUnused(ResourceKey<Level> dimension, BlockPos column, double within) {
        Link found = nearest(dimension, column, within, link -> links.stream()
            .noneMatch(from -> from.portal.dimension() != dimension && from.other.filter(link.portal.pos()::equals).isPresent()));
        return found == null ? null : found.portal.pos();
    }

    /** Where the nearest portal of this dimension leads that leads anywhere. */
    @Nullable BlockPos exitOfNeighbour(ResourceKey<Level> dimension, BlockPos column, double within) {
        Link found = nearest(dimension, column, within, link -> link.other.isPresent());
        return found == null ? null : found.other.orElseThrow();
    }

    private @Nullable Link nearest(ResourceKey<Level> dimension, BlockPos column, double within, Predicate<Link> counts) {
        Link best = null;
        double closest = within * within;
        for (Link link : links) {
            BlockPos pos = link.portal.pos();
            double away = pos.distSqr(column.atY(pos.getY()));
            if (link.portal.dimension() == dimension && away <= closest && counts.test(link)) {
                best = link;
                closest = away;
            }
        }
        return best;
    }
}
