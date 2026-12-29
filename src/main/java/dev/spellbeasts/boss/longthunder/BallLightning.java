package dev.spellbeasts.boss.longthunder;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** A slow ball that follows someone. {@link LongThunder} moves it. */
public final class BallLightning extends StormThing {
    /** Whom it follows. Server only. */
    @Nullable LivingEntity prey;

    public BallLightning(EntityType<? extends BallLightning> type, Level level) {
        super(type, level);
    }
}