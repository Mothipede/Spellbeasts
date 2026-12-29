package dev.spellbeasts.binder;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/** One of the five keys the Keymaster throws at once. */
public final class KeyShot extends BinderShot {
    public KeyShot(EntityType<? extends KeyShot> type, Level level) {
        super(type, level);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        playSound(BinderSounds.KEY_LANDS, 0.6F, 1.4F);
    }
}
