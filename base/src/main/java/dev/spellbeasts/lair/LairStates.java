package dev.spellbeasts.lair;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** What has become of the lairs of one dimension that somebody has been to. Saved with the world. */
final class LairStates extends SavedData {
    private static final Codec<LairStates> CODEC = State.CODEC.listOf().xmap(LairStates::new, states -> List.copyOf(states.states.values()));
    // The game insists on a fixer for old data. Nothing in this one applies to ours.
    private static final SavedDataType<LairStates> TYPE = new SavedDataType<>(Spellbeasts.id("lairs"),
            () -> new LairStates(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<Key, State> states = new HashMap<>();
    /** By the beast that lives there now. */
    private final Map<UUID, State> byBeast = new HashMap<>();

    private LairStates(List<State> saved) {
        for (State state : saved) {
            states.put(state.key, state);
            if (state.beast != null && !state.beaten) {
                byBeast.put(state.beast, state);
            }
        }
    }

    static LairStates of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    boolean isBeaten(BeastGroup group, ChunkPos chunk) {
        State state = states.get(new Key(group, chunk.x(), chunk.z()));
        return state != null && state.beaten;
    }

    @Nullable State get(BeastGroup group, ChunkPos chunk) {
        return states.get(new Key(group, chunk.x(), chunk.z()));
    }

    State getOrCreate(BeastGroup group, ChunkPos chunk) {
        return states.computeIfAbsent(new Key(group, chunk.x(), chunk.z()), State::new);
    }

    @Nullable State homeOf(UUID beast) {
        return byBeast.get(beast);
    }

    /** The land of the lair that this beast lives in, or null if it has none. */
    @Nullable BeastGroup landOf(UUID beast) {
        State home = byBeast.get(beast);
        return home == null ? null : home.key.group;
    }

    /** This beast lives there now. Whichever did before is gone. */
    void moveIn(State state, UUID beast, Identifier kind, boolean rare) {
        if (state.beast != null) {
            byBeast.remove(state.beast);
        }
        state.beast = beast;
        state.kind = kind;
        state.rare = rare;
        byBeast.put(beast, state);
        setDirty();
    }

    void beaten(State state) {
        state.beaten = true;
        state.placed.clear();
        byBeast.remove(state.beast);
        setDirty();
    }

    void placed(State state, BlockPos pos) {
        if (state.placed.add(pos.immutable())) {
            setDirty();
        }
    }

    /** By the chunk where it starts, and the group, because a cave may lie under a desert. */
    private record Key(BeastGroup group, int x, int z) {
        static final Codec<Key> CODEC = RecordCodecBuilder.create(i -> i.group(
                BeastGroup.CODEC.fieldOf("group").forGetter(Key::group),
                Codec.INT.fieldOf("x").forGetter(Key::x),
                Codec.INT.fieldOf("z").forGetter(Key::z)
        ).apply(i, Key::new));
    }

    /** One lair. */
    static final class State {
        private static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Key.CODEC.fieldOf("lair").forGetter(state -> state.key),
                UUIDUtil.CODEC.optionalFieldOf("beast").forGetter(state -> Optional.ofNullable(state.beast)),
                Identifier.CODEC.optionalFieldOf("kind").forGetter(state -> Optional.ofNullable(state.kind)),
                Codec.BOOL.optionalFieldOf("rare", false).forGetter(state -> state.rare),
                Codec.BOOL.optionalFieldOf("beaten", false).forGetter(state -> state.beaten),
                BlockPos.CODEC.listOf().optionalFieldOf("placed", List.of()).forGetter(state -> new ArrayList<>(state.placed))
        ).apply(i, State::new));

        private final Key key;
        private @Nullable UUID beast;
        private @Nullable Identifier kind;
        private boolean rare;
        private boolean beaten;
        /** Until when nothing new moves in, in game time. Not saved. */
        private long restsUntil;
        /** The blocks that players have put here, which they may take away again. */
        private final Set<BlockPos> placed = new HashSet<>();

        private State(Key key) {
            this.key = key;
        }

        private State(Key key, Optional<UUID> beast, Optional<Identifier> kind, boolean rare, boolean beaten, List<BlockPos> placed) {
            this.key = key;
            this.beast = beast.orElse(null);
            this.kind = kind.orElse(null);
            this.rare = rare;
            this.beaten = beaten;
            this.placed.addAll(placed);
        }

        boolean isBeaten() {
            return beaten;
        }

        @Nullable UUID beast() {
            return beast;
        }

        /** What lives there, also when it has to be brought back. Null as long as nobody has been there. */
        @Nullable Identifier kind() {
            return kind;
        }

        void restUntil(long time) {
            restsUntil = time;
        }

        boolean isResting(long now) {
            return now < restsUntil;
        }

        boolean isRare() {
            return rare;
        }

        boolean isPlaced(BlockPos pos) {
            return placed.contains(pos);
        }
    }
}
