package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.BoundBeast;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;

/**
 * The ones that got away: a wild beast that kills a player gets a name and comes back for them, one level higher. The name
 * goes into the item with it.
 */
final class OldFoes {
    /** The highest level an old foe grows to. */
    private static final int STRONGEST = 5;
    /** So many can wait for one player. */
    private static final int MOST = 3;
    private static final List<String> NAMES = List.of("Old Ashjaw", "Split-Ear", "Mother Thorn", "Grey Widow", "Half-Tail",
            "The Miller", "Crooked Nell", "Nobody's Friend", "Tatter", "Hollow Jack");
    /** As they will be when they come back. */
    private static final AttachmentType<List<BoundBeast>> FOES = AttachmentRegistry.create(Spellbeasts.id("old_foes"),
            builder -> builder.persistent(BoundBeast.CODEC.listOf()).copyOnDeath());

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (victim instanceof ServerPlayer player) {
                // The fire or the fall after its blow is its kill too.
                LivingEntity killer = source.getEntity() instanceof BeastEntity beast ? beast : player.getKillCredit();
                if (killer instanceof BeastEntity beast) {
                    remember(player, beast);
                }
            }
        });
    }

    static List<BoundBeast> of(ServerPlayer player) {
        return player.getAttachedOrElse(FOES, List.of());
    }

    private static void remember(ServerPlayer player, BeastEntity beast) {
        // One from an item goes back there, one that never leaves by itself can be found where it is, or belongs to a boss, and
        // curses have their own way of coming back.
        if (beast.isBorrowed() || beast.isPersistenceRequired() || BeastTraits.of(beast.beastType()).curse()) {
            return;
        }
        List<BoundBeast> foes = new ArrayList<>(of(player));
        Optional<String> known = ExtendedBeast.of(beast).givenName();
        foes.removeIf(foe -> known.isPresent() && foe.name().equals(known));
        if (foes.size() >= MOST) {
            return;
        }
        List<String> free = NAMES.stream().filter(name -> foes.stream().noneMatch(foe -> foe.name().equals(Optional.of(name)))).toList();
        String name = known.orElseGet(() -> Util.getRandom(free, player.getRandom()));
        // It only grows so far, but never gets weaker than it was.
        int next = Math.max(beast.beastLevel(), Math.min(beast.beastLevel() + 1, STRONGEST));
        BoundBeast foe = new BoundBeast(beast.beastType().id(), next, false, Optional.of(name));
        foes.add(foe);
        player.setAttached(FOES, foes);
        if (beast.holdsPower()) {
            // It is still here, so the player may settle this at once.
            ExtendedBeast.of(beast).nameFoe(name, player.getUUID());
        }
        player.sendSystemMessage(Component.translatable("spellbeasts.foe.remembers", foe.displayName()));
    }

    /** A beast has just appeared for this player. Half the time it is one they have met before, if there is one of its kind. */
    static void mayBe(BeastEntity beast, ServerPlayer player) {
        List<BoundBeast> same = of(player).stream().filter(foe -> foe.type().equals(beast.beastType().id())).toList();
        if (!same.isEmpty() && player.getRandom().nextBoolean()) {
            BoundBeast foe = Util.getRandom(same, player.getRandom());
            beast.setBeastLevel(foe.level());
            ExtendedBeast.of(beast).nameFoe(foe.name().orElseThrow(), player.getUUID());
        }
    }

    /** It is dead or caught. If its player isn't here right now, it stays on their list and comes once more. */
    static void settle(BeastEntity beast) {
        ServerPlayer player = ExtendedBeast.of(beast).foeOf() == null ? null : beast.level().getServer().getPlayerList().getPlayer(ExtendedBeast.of(beast).foeOf());
        if (player != null) {
            player.setAttached(FOES, of(player).stream().filter(foe -> !foe.name().equals(ExtendedBeast.of(beast).givenName())).toList());
        }
    }

    private OldFoes() {
    }
}
