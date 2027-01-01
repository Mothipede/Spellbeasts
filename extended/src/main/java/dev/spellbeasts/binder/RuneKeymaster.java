package dev.spellbeasts.binder;

import dev.spellbeasts.gate.GateModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** The Keymaster as Extended has him: in his hold he also leaves a piece of the key to the Bookwild. */
public final class RuneKeymaster extends Keymaster {
    public RuneKeymaster(EntityType<? extends Keymaster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void dropKey(ServerLevel level, int shares) {
        super.dropKey(level, shares);
        // Four of them make the key to the Bookwild.
        dropForGood(level, GateModule.KEY_FRAGMENT, 1);
    }
}
