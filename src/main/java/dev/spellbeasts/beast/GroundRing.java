package dev.spellbeasts.beast;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The shock that a stamp sends along the ground, out to the reach of the attack. Whoever jumps it isn't hurt. */
public final class GroundRing {
    /**
     * It hits this many ticks after it has passed under someone, and only if they didn't leave the ground in all that
     * time. A jump that looked right to the player still counts when it reaches the server late.
     */
    private static final int GRACE = 3;

    private final Fighter owner;
    private final Attack attack;
    /** Ticks between the stamp and the moment this ring sets off. */
    private final int delay;
    /** Everyone who has jumped over it. */
    private final Set<Entity> jumpedOver = new HashSet<>();

    public GroundRing(Fighter owner, Attack attack) {
        this(owner, attack, 0);
    }

    /** One that follows this many ticks after the stamp. The attack has to go on until it is through. */
    public GroundRing(Fighter owner, Attack attack, int delay) {
        this.owner = owner;
        this.attack = attack;
        this.delay = delay;
    }

    /** How far it has run, in blocks from the middle of its owner, this many ticks after it set off. */
    private double radius(int ticks) {
        return attack.reach() * (ticks + 1) / attack.active();
    }

    /** Server: call it in every tick of the attack. */
    public void tick(ServerLevel level, int attackTick) {
        int ticks = attackTick - attack.windUp() - delay;
        if (attackTick == 0) {
            jumpedOver.clear();
        }
        if (ticks < 0 || ticks >= attack.active() + GRACE) {
            return;
        }
        double reached = Math.min(radius(ticks), attack.reach());
        double due = radius(ticks - GRACE);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                owner.getBoundingBox().inflate(attack.reach(), 1, attack.reach()))) {
            double distance = victim.position().subtract(owner.position()).horizontalDistance();
            // A rider stands and jumps on the feet of the horse.
            Entity feet = victim.getRootVehicle();
            // It runs along the ground: it doesn't climb a pillar of two blocks.
            if (distance > reached || Math.abs(feet.getY() - owner.getY()) >= 2) {
                continue;
            }
            // Boats and minecarts can't jump, whatever they say about the ground.
            if (!feet.onGround() && !(feet instanceof VehicleEntity)) {
                jumpedOver.add(victim);
            } else if (distance <= due && !jumpedOver.contains(victim) && owner.hasLineOfSight(victim)) {
                owner.strike(victim, attack);
            }
        }
    }

    /** Client: call it every tick. Done by each client, so it moves smoothly and costs no network traffic. */
    public void show() {
        int ticks = owner.shownAttack() == attack ? owner.attackTicks() - attack.windUp() - delay : -1;
        if (ticks < 0 || ticks >= attack.active()) {
            return;
        }
        double radius = radius(ticks);
        int points = 8 + (int) (radius * 12);
        for (int i = 0; i < points; i++) {
            double angle = (i + owner.getRandom().nextDouble()) * Mth.TWO_PI / points;
            throwUpGround(owner.getX() + Math.cos(angle) * radius, owner.getZ() + Math.sin(angle) * radius);
        }
    }

    private void throwUpGround(double x, double z) {
        for (int down = 1; down >= -2; down--) {
            BlockPos pos = BlockPos.containing(x, owner.getY() + down, z);
            BlockState state = owner.level().getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(owner.level(), pos);
            if (!shape.isEmpty()) {
                // These stay low, so the edge that has to be jumped is easy to see.
                owner.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        x, pos.getY() + shape.max(Direction.Axis.Y) + 0.1, z, 0, 0.2, 0);
                return;
            }
        }
    }
}
