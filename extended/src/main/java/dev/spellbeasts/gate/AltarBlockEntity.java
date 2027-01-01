package dev.spellbeasts.gate;

import dev.spellbeasts.shapeshifter.Lands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Which tablets lie on an {@link AltarBlock}, and what happens once all do: they shake, come together, rise, turn from red to
 * gold, and send a beam of light into the sky. Then everyone beside them is in the colosseum.
 *
 * <p>It never ticks: the steps are scheduled ticks, and the client draws everything from the time it began.
 */
public final class AltarBlockEntity extends BlockEntity {
    // When each step begins, in ticks.
    public static final int JOIN = 50;
    public static final int RISE = 66;
    public static final int SHINE = 100;
    public static final int END = 160;
    /** How long the light waits for the colosseum before it goes out, if that is still being made. */
    private static final int PATIENCE = 30 * 20;
    private static final int ASK_AGAIN = 5;
    private static final long NEVER = Long.MIN_VALUE;

    /** One bit for each of the {@link Lands}, in their order. */
    private int tablets;
    /** The game time, or {@link #NEVER} if nothing is happening. */
    private long begun = NEVER;

    AltarBlockEntity(BlockPos pos, BlockState state) {
        super(GateModule.ALTAR_ENTITY, pos, state);
    }

    public boolean has(Lands lands) {
        return (tablets & 1 << lands.ordinal()) != 0;
    }

    boolean isWhole() {
        return missing() == 0;
    }

    int missing() {
        return Lands.values().length - Integer.bitCount(tablets);
    }

    /** Whether the tablets have come together. From then on they are one, and gold. */
    public boolean isJoined() {
        return getBlockState().getValue(AltarBlock.LIT);
    }

    /** How many ticks ago the ending began, or -1 if nothing is happening. It stops at {@link #END}. Works on both sides. */
    public float time(float partialTicks) {
        return level == null || begun == NEVER ? -1 : Math.clamp(level.getGameTime() - begun + partialTicks, 0, END);
    }

    void lay(Lands lands) {
        tablets |= 1 << lands.ordinal();
        changed();
    }

    /** Starts the ending. Tablets that are one already only rise and shine. */
    void begin(ServerLevel level) {
        if (begun != NEVER) {
            return;
        }
        begun = level.getGameTime() - (isJoined() ? RISE : 0);
        changed();
        next(level);
    }

    /** The step whose time has come. */
    void next(ServerLevel level) {
        if (begun == NEVER) {
            return;
        }
        long time = level.getGameTime() - begun;
        if (time < JOIN) {
            play(level, GateModule.TABLETS_SHAKE);
            wait(level, JOIN - time);
        } else if (time < RISE) {
            play(level, GateModule.TABLETS_JOIN);
            wait(level, RISE - time);
        } else if (time < SHINE) {
            wait(level, SHINE - time);
        } else if (time < END) {
            turnGold(level);
            play(level, GateModule.ALTAR_SHINES);
            wait(level, END - time);
        } else if (ColosseumWay.enter(level, worldPosition) || time > END + PATIENCE) {
            // Shining is skipped if nobody was near in those moments.
            turnGold(level);
            begun = NEVER;
            changed();
        } else {
            wait(level, ASK_AGAIN);
        }
    }

    /** Empty again: whoever wants another try at the boss of the bosses has to win six new tablets. */
    void useUp(ServerLevel level) {
        tablets = 0;
        begun = NEVER;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(AltarBlock.LIT, false));
        changed();
    }

    private void turnGold(ServerLevel level) {
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(AltarBlock.LIT, true));
    }

    private void wait(ServerLevel level, long ticks) {
        level.scheduleTick(worldPosition, getBlockState().getBlock(), (int) ticks);
    }

    private void play(ServerLevel level, SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 2, 1);
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Tablets", tablets);
        output.putLong("Begun", begun);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tablets = input.getIntOr("Tablets", 0);
        begun = input.getLongOr("Begun", NEVER);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
}
