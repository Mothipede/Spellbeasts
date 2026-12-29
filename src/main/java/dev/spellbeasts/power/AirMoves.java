package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastType;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;

/**
 * Moves in mid-air that a beast in the armour gives: jump once more, or drop like a stone. No two beasts share a key, so
 * they can be chained before the player lands. A beast hears of a key in {@link BeastPower#onAirKey}.
 *
 * <p>Listens to the messages about the player's keys instead of looking at them once a tick. A client sends its keys before
 * its new position, so a jump off the ground is never taken for one in the air, however bad the connection is.
 */
public final class AirMoves {
    /** The keys that beasts listen to. */
    public enum Key {
        JUMP(Input::jump),
        SNEAK(Input::shift);

        private final Predicate<Input> isDown;

        Key(Predicate<Input> isDown) {
            this.isDown = isDown;
        }
    }

    /** The beasts that have moved the player since they left the ground. Missing while there are none. */
    private static final AttachmentType<Set<BeastType<?>>> MOVED = AttachmentRegistry.create(Spellbeasts.id("air_moves"));

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(AirMoves::landIfDown));
    }

    /** Notes that this beast moves the player now. Returns false if it has done so since they last left the ground. */
    public static boolean start(PowerUse use) {
        return use.player().getAttachedOrSet(MOVED, new HashSet<>()).add(use.beast());
    }

    /** Whether this beast has moved the player, who is still in the air. */
    public static boolean isMoving(PowerUse use) {
        Set<BeastType<?>> moved = use.player().getAttached(MOVED);
        return moved != null && moved.contains(use.beast());
    }

    /** Called when a client says which keys are down, while the player still has the keys from before. */
    public static void onInput(ServerPlayer player, Input now) {
        // The player may have landed since the last tick, and then this jump is one off the ground.
        landIfDown(player);
        for (Key key : Key.values()) {
            if (key.isDown.test(now) && !key.isDown.test(player.getLastClientInput()) && isAirborne(player)
                    && !(key == Key.JUMP && jumpFlies(player))) {
                PowerEvents.guarded(() -> PowerEvents.eachWorn(player, (power, use) -> power.onAirKey(use, key)));
            }
        }
    }

    /** Falling or jumping, and not held by anything: water, a ladder, a boat, wings or flying in Creative. */
    private static boolean isAirborne(ServerPlayer player) {
        return player.isAlive() && !player.onGround() && !player.isPassenger() && !player.isInLiquid() && !player.onClimbable()
                && !player.isFallFlying() && !player.getAbilities().flying && !player.isSpectator();
    }

    /** Whether the game itself uses the jump key in the air, to open an elytra or to fly in Creative. */
    private static boolean jumpFlies(ServerPlayer player) {
        return player.getAbilities().mayfly || EquipmentSlot.VALUES.stream()
                .anyMatch(slot -> LivingEntity.canGlideUsing(player.getItemBySlot(slot), slot));
    }

    /** Ends the moves of a player who isn't in the air any more, and tells the beasts if that was on solid ground. */
    private static void landIfDown(ServerPlayer player) {
        if (!player.hasAttached(MOVED) || isAirborne(player)) {
            return;
        }
        Set<BeastType<?>> moved = player.removeAttached(MOVED);
        if (player.isAlive() && player.onGround()) {
            PowerEvents.guarded(() -> PowerEvents.eachWorn(player, (power, use) -> {
                if (moved.contains(use.beast())) {
                    power.onLanding(use);
                }
            }));
        }
    }

    private AirMoves() {
    }
}
