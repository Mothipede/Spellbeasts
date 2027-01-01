package dev.spellbeasts.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Which fragments lie on a {@link RuneStoneBlock} and how many, and since when they are flying together. */
public final class RuneStoneBlockEntity extends BlockEntity {
    private Item piece = RuneItems.FRAGMENT;
    private int fragments;
    private long begun;

    RuneStoneBlockEntity(BlockPos pos, BlockState state) {
        super(RuneItems.STONE_ENTITY, pos, state);
    }

    /** What all of its fragments are. */
    public Item piece() {
        return piece;
    }

    public int fragments() {
        return fragments;
    }

    /** How far they have come, from 0 to 1. Always 0 if there is none. Works on both sides. */
    public float progress(float partialTicks) {
        if (level == null || !getBlockState().getValue(RuneStoneBlock.LIT)) {
            return 0;
        }
        return Math.clamp((level.getGameTime() - begun + partialTicks) / RuneStoneBlock.TAKES, 0, 1);
    }

    void setFragments(int count) {
        fragments = count;
        changed();
    }

    void setPieces(Item piece, int count) {
        this.piece = piece;
        setFragments(count);
    }

    void begin() {
        begun = level.getGameTime();
        changed();
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && fragments > 0) {
            Block.popResource(level, pos, new ItemStack(piece, fragments));
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Piece", BuiltInRegistries.ITEM.byNameCodec(), piece);
        output.putInt("Fragments", fragments);
        output.putLong("Begun", begun);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        fragments = Math.clamp(input.getIntOr("Fragments", 0), 0, RuneStoneBlock.FRAGMENTS);
        // Saved before there was more than one kind, or the mod it is from is gone.
        piece = input.read("Piece", BuiltInRegistries.ITEM.byNameCodec()).orElse(RuneItems.FRAGMENT);
        begun = input.getLongOr("Begun", 0);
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
