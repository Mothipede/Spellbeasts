package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.item.Family;
import dev.spellbeasts.power.AirMoves;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.power.ExtraBlocks;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.PowerUse;
import dev.spellbeasts.util.ByLevel;
import dev.spellbeasts.util.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Does everything once more: a weapon that hits from afar, extra shots, extra blocks, a blow given back, a second jump. */
public final class MockmonkeyPower extends BeastPower {
    /** The power at work: a thrown weapon, ghost shots, a second jump, a blow given back. */
    static final SoundEvent POWER = ModSounds.register("power.mockmonkey");
    /** How many ghost shots. */
    private static final ByLevel GHOSTS = new ByLevel(1, 1, 2, 2, 2, 3, 4);
    /** How many more blocks. */
    private static final ByLevel ROW = new ByLevel(1, 2, 3, 4, 5, 6, 7);
    // In percent of the real shot, of the creature's own strength, and of an ordinary jump.
    private static final ByLevel GHOST = new ByLevel(40, 50, 50, 60, 70, 80, 90);
    private static final ByLevel GUARD = new ByLevel(40, 50, 60, 75, 90, 110, 140);
    private static final ByLevel JUMP = new ByLevel(80, 90, 100, 110, 120, 135, 160);

    /** Between two shots of the fan, in degrees. */
    private static final float FAN = 8;
    /** As much as beasts may add to one hit, for each ghost and each block. */
    static final float MOST_DAMAGE = 20;
    private static final int GUARD_PAUSE = 3 * 20;
    /** The strength of a creature that has none of its own because it never fights with its body. */
    private static final double WEAKEST = 2;

    // Melee is ThrownWeapon: the client has to say when the player swings at nothing, and that is no hook.

    @Override
    public void onShot(PowerUse use, AbstractArrow shot) {
        // Once for each shot, however many arrows Multishot makes of it. The first of them flies straight.
        if (!use.tryUse(1)) {
            return;
        }
        // Another side each time, or a single ghost would always fly to the same one.
        int side = use.count(2) == 1 ? 1 : -1;
        Set<LivingEntity> struck = new HashSet<>();
        for (int i = 0; i < (int) use.at(GHOSTS); i++) {
            GhostShot.beside(use.player(), shot, side * (i / 2 + 1) * FAN, use.at(GHOST) / 100, struck);
            side = -side;
        }
        show(use, shot.position());
    }

    @Override
    public void onBlockMined(PowerUse use, BlockPos pos, BlockState state) {
        List<BlockPos> row = row(use, pos, state, use.player().getNearestViewDirection());
        if (row.isEmpty()) {
            // A field is mined looking down, but its row goes on ahead.
            row = row(use, pos, state, use.player().getDirection());
        }
        ExtraBlocks.mine(use, row);
    }

    /** The next blocks of the same kind behind this one, as many as this level mines, up to the first that is different. */
    private static List<BlockPos> row(PowerUse use, BlockPos pos, BlockState state, Direction direction) {
        List<BlockPos> row = new ArrayList<>();
        for (int i = 1; i <= (int) use.at(ROW); i++) {
            BlockPos next = pos.relative(direction, i);
            // Not a crop that isn't as ripe.
            if (!use.world().isLoaded(next) || (state.getBlock() instanceof CropBlock ? use.world().getBlockState(next) != state
                    : !use.world().getBlockState(next).is(state.getBlock()))) {
                break;
            }
            row.add(next);
        }
        return row;
    }

    @Override
    public void onGuard(PowerUse use, LivingEntity creature) {
        // A rod can reel the same creature in again and again.
        if (use.tryUse(GUARD_PAUSE)) {
            PowerDamage.hurt(use.player(), creature, Math.min(MOST_DAMAGE, (float) strength(creature) * use.at(GUARD) / 100));
            show(use, creature.getBoundingBox().getCenter());
        }
    }

    /** Whom something that flies has hit: the Ender Dragon consists of parts that are no creatures. Null for a boat or painting. */
    static @Nullable LivingEntity creature(Entity hit) {
        return hit instanceof EnderDragonPart part ? part.parentMob : hit instanceof LivingEntity creature ? creature : null;
    }

    private static double strength(LivingEntity creature) {
        if (creature instanceof Fighter fighter) {
            // Beasts and Binders don't hit with the attribute. The first attack on their list is the usual one.
            return fighter.attacks().isEmpty() ? WEAKEST : fighter.attacks().getFirst().damage();
        }
        return creature.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? creature.getAttributeValue(Attributes.ATTACK_DAMAGE) : WEAKEST;
    }

    @Override
    public void onAirKey(PowerUse use, AirMoves.Key key) {
        if (key != AirMoves.Key.JUMP || !AirMoves.start(use)) {
            return;
        }
        ServerPlayer player = use.player();
        // The height of a jump grows with the square of its speed.
        double jump = (player.getAttributeValue(Attributes.JUMP_STRENGTH) + player.getJumpBoostPower()) * Math.sqrt(use.at(JUMP) / 100);
        Vec3 speed = player.getKnownMovement();
        player.setDeltaMovement(speed.x, Math.max(jump, speed.y), speed.z);
        player.syncVelocity = true;
        // It begins a new jump, so the fall until now doesn't hurt.
        player.resetFallDistance();
        show(use, player.position());
    }

    private static void show(PowerUse use, Vec3 at) {
        use.world().sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, 0.2, 0.1, 0.2, 0.03);
        use.world().playSound(null, at.x, at.y, at.z, MockmonkeyPower.POWER, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    @Override
    protected Object[] numbers(Family family, int level) {
        return switch (family) {
            case MELEE -> new Object[] {ThrownWeapon.RANGE.text(level), ThrownWeapon.DAMAGE.text(level)};
            case RANGED -> new Object[] {GHOSTS.text(level), GHOST.text(level)};
            case TOOLS -> new Object[] {ROW.text(level)};
            case GUARD -> new Object[] {GUARD.text(level)};
            case ARMOUR -> new Object[] {JUMP.text(level)};
        };
    }

    public static void register() {
        ThrownWeapon.register();
        GhostShot.register();
        PayloadTypeRegistry.serverboundPlay().register(ThrowPayload.TYPE, ThrowPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThrowPayload.TYPE, (payload, context) -> ThrownWeapon.throwFor(context.player()));
    }

    /** Whether there are trees for a whole troop around this spot on the ground. */
    public static boolean isRoomForTroop(Level level, BlockPos ground) {
        return Perches.above(level, ground).size() >= Mockmonkey.TROOP;
    }
}
