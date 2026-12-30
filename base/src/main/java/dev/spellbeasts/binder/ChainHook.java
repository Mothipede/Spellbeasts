package dev.spellbeasts.binder;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The hook on the Catcher's chain. It always comes back to his hand. */
public final class ChainHook extends BinderShot {
    /** Blocks a tick on the way back. From its full length that takes 11 ticks, and then the chain is in his hand again. */
    private static final double REEL_SPEED = 1.5;

    private boolean isComingBack;

    public ChainHook(EntityType<? extends ChainHook> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            // The server sends every move. A client that guessed along would stop it at the wall it is pulled back through.
            baseTick();
        } else if (isComingBack) {
            baseTick();
            comeBack();
        } else {
            super.tick();
        }
    }

    private void comeBack() {
        Entity thrower = getOwner();
        Vec3 way = thrower == null || !thrower.isAlive() ? Vec3.ZERO : handOf(thrower, 1).subtract(position());
        if (way.length() < REEL_SPEED) {
            discard();
        } else {
            setPos(position().add(way.normalize().scale(REEL_SPEED)));
        }
    }

    @Override
    protected void endFlight() {
        isComingBack = true;
    }

    /** Where the end of the chain is held: in front of his left shoulder. */
    public static Vec3 handOf(Entity thrower, float partialTicks) {
        Vec3 ahead = Vec3.directionFromRotation(0, thrower.getVisualRotationYInDegrees());
        Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
        return thrower.getPosition(partialTicks).add(0, thrower.getBbHeight() * 0.7, 0)
                .add(ahead.scale(0.75)).add(left.scale(0.35));
    }
}
