package dev.spellbeasts.beast;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/** Steers a flier through the air at an even speed, with soft turns. */
public class WingControl<T extends Mob> extends MoveControl<T> {
    private final double speed;
    private final float turn;

    /**
     * @param speed in blocks a tick, before the speed modifier of whoever sends it somewhere
     * @param turn  how far it may turn in a tick, in degrees
     */
    public WingControl(T mob, double speed, float turn) {
        super(mob);
        this.speed = speed;
        this.turn = turn;
    }

    @Override
    public void tick() {
        if (operation != Operation.MOVE_TO) {
            return;
        }
        operation = Operation.WAIT;
        Vec3 way = new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
        // Keeps four fifths of the old speed. The game has already slowed that by air resistance, 0.91.
        mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8 / 0.91)
                .add(way.normalize().scale(Math.min(speed * speedModifier, way.length()) * 0.2)));
        if (way.horizontalDistanceSqr() > 0.01) {
            mob.setYRot(rotlerp(mob.getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), turn));
        }
    }
}
