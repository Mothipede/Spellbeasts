package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

/**
 * One kind of lair: where it fits and which pieces it is made of. Register it with {@link Lairs#add}. A group may have
 * several; then each lair in the world tries them in a random order. {@link DesertLair} is the example to follow.
 */
public abstract class LairDesign {
    private final String id;
    private final BeastGroup group;

    /** @param id used in tests, pictures and nowhere in saved worlds */
    protected LairDesign(String id, BeastGroup group) {
        this.id = id;
        this.group = group;
    }

    public final String id() {
        return id;
    }

    public final BeastGroup group() {
        return group;
    }

    /**
     * The height of the door if the lair can stand here, or empty. The door is the block in the middle of the way in that one
     * steps on first, or whatever else {@link #pieces} starts from. Asked for a few places in the chunk, so look at few
     * columns: each costs time while land is made.
     */
    protected abstract OptionalInt height(Site site);

    /**
     * All pieces. The whole must stay within 100 blocks of the door. Exactly one piece has a {@link LairPiece#home}. No chance
     * in here: the same door always has to give the same lair.
     *
     * @param ahead the way one walks in
     * @param biome the one at the door. Ask for it here and save what follows from it, because a piece can't ask the world
     *              for a biome in another chunk
     */
    public abstract List<LairPiece> pieces(BlockPos door, Direction ahead, Holder<Biome> biome);

    /** The beasts that can live in it. Leave out those that couldn't fight here. */
    protected List<BeastType<?>> beasts() {
        return group.beasts();
    }

    /** Whether a spell boss may move in. Not where only one kind of beast can fight. */
    protected boolean hasRoomForABoss() {
        return true;
    }

    /** Whether it is built wherever it fits, before the others of its group: for one that needs a special spot, or it would be too rare. */
    protected boolean isPickedFirst() {
        return false;
    }

    /** How many places in a chunk are looked at. More for land that is rarely level. */
    protected int tries() {
        return 4;
    }

    /**
     * How many blocks beyond its chunk the door may be, for lairs that need something rare. Together with the length of the lair
     * at most 120, and the {@code separation} of its structure set has to leave room for it.
     */
    protected int reach() {
        return 0;
    }
}
