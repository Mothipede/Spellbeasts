package dev.spellbeasts.gate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The key that stands in a {@link KeystoneBlock}, if there is one. It never ticks: the client draws the key from the time of the last step. */
public final class KeystoneBlockEntity extends BlockEntity {
    /** How long the key takes to sink in and to turn, in ticks. */
    public static final int SINKS = 5, TURNS = 10;
    /** So that whoever holds the button down doesn't do everything at once. */
    private static final int REST = 8;

    private ItemStack key = ItemStack.EMPTY;
    private boolean isTurning;
    /** When the key was put in or began to turn, in game time. */
    private long since = -REST;

    /** When the sheet of the portal south of it began to fade in, in game time. Only the northern keystone of a portal knows. */
    private long fadesSince = Long.MIN_VALUE;

    KeystoneBlockEntity(BlockPos pos, BlockState state) {
        super(GateModule.KEYSTONE_ENTITY, pos, state);
    }

    public ItemStack key() {
        return key;
    }

    public boolean isTurning() {
        return isTurning;
    }

    /** Ticks since the last step. */
    public float time(float partialTicks) {
        return level == null ? Integer.MAX_VALUE : level.getGameTime() - since + partialTicks;
    }

    void fadeIn() {
        fadesSince = level.getGameTime();
        send();
    }

    /** How much of the portal south of it is there already, 0 to 1. Less than 0 if there is nothing to draw, because the blocks show themselves. */
    public float faded(float partialTicks) {
        if (level == null || fadesSince == Long.MIN_VALUE) {
            return -1;
        }
        float time = level.getGameTime() - fadesSince + partialTicks;
        BlockState portal = level.getBlockState(worldPosition.south(Gate.RING));
        // A little longer than it takes, until the client has built the blocks.
        boolean isDrawn = portal.is(GateModule.PORTAL) && (time < Gate.FADES + 10 || !isOpen());
        return isDrawn ? Math.clamp(time / Gate.FADES, 0, 1) : -1;
    }

    /** Whether the portal south of it shows itself. */
    public boolean isOpen() {
        BlockState portal = level.getBlockState(worldPosition.south(Gate.RING));
        return portal.is(GateModule.PORTAL) && portal.getValue(PortalBlock.IS_OPEN);
    }

    boolean isResting() {
        return !isTurning && time(0) >= REST;
    }

    void put(ItemStack stack) {
        key = stack;
        step(false);
    }

    void turn() {
        step(true);
    }

    void turned() {
        step(false);
    }

    ItemStack take() {
        ItemStack taken = key;
        key = ItemStack.EMPTY;
        step(false);
        return taken;
    }

    private void step(boolean turning) {
        isTurning = turning;
        since = level.getGameTime();
        send();
    }

    private void send() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Whoever mines the lock gets the key back too. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !key.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), key);
            key = ItemStack.EMPTY;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!key.isEmpty()) {
            output.store("Key", ItemStack.CODEC, key);
        }
        output.putBoolean("Turning", isTurning);
        output.putLong("Since", since);
        if (fadesSince != Long.MIN_VALUE) {
            output.putLong("FadesSince", fadesSince);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        key = input.read("Key", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        isTurning = input.getBooleanOr("Turning", false);
        since = input.getLongOr("Since", -REST);
        fadesSince = input.getLongOr("FadesSince", Long.MIN_VALUE);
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
