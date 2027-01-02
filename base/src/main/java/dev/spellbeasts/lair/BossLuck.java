package dev.spellbeasts.lair;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * How near the next spell boss is. Each beaten lair makes one a little likelier in all lairs that nobody has been to, until it is
 * sure to come. One count for the whole world, so that everyone finds one in the end, whatever kind of land they hunt in.
 */
final class BossLuck extends SavedData {
    /** With the 40 of the config this makes 27 lairs from one boss to the next on average. */
    private static final int SLOWNESS = 15;

    private static final Codec<BossLuck> CODEC = Codec.INT.fieldOf("beaten").codec().xmap(BossLuck::new, luck -> luck.beaten);
    // The game insists on a fixer for old data. Nothing in this one applies to ours.
    private static final SavedDataType<BossLuck> TYPE = new SavedDataType<>(Spellbeasts.id("boss_luck"),
            () -> new BossLuck(0), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    /** Lairs since the last spell boss. */
    private int beaten;

    BossLuck(int beaten) {
        this.beaten = beaten;
    }

    static BossLuck of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether a spell boss moves into the lair that somebody has just found. */
    boolean isNow(RandomSource random) {
        int atMost = SpellbeastsConfig.get().spellBossAfterAtMost;
        if (atMost == 0 || beaten + 1 < atMost && random.nextInt(SLOWNESS * atMost) > beaten) {
            return false;
        }
        // Whoever flees from it must not meet one in every other lair from now on.
        set(beaten / 2);
        return true;
    }

    void beaten(boolean wasBoss) {
        set(wasBoss ? 0 : beaten + 1);
    }

    private void set(int lairs) {
        beaten = lairs;
        setDirty();
    }
}
