package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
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
 * The ones that got away: a wild beast that kills a player gets a name and comes back for them, one level higher.
 */
final class OldFoes {
    /** The highest level an old foe grows to. */
    private static final int STRONGEST = 5;
    /** So many can wait for one player. */
    private static final int MOST = 3;
    private static final List<String> NAMES = List.of("Old Ashjaw", "Split-Ear", "Mother Thorn", "Grey Widow", "Half-Tail",
            "The Miller", "Crooked Nell", "Nobody's Friend", "Tatter", "Hollow Jack");
    /** As they will be when they come back. */
    private static final AttachmentType<List<Foe>> FOES = AttachmentRegistry.create(Spellbeasts.id("old_foes"),
            builder -> builder.persistent(Foe.CODEC.listOf()).copyOnDeath());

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

    static List<Foe> of(ServerPlayer player) {
        return player.getAttachedOrElse(FOES, List.of());
    }

    private static void remember(ServerPlayer player, BeastEntity beast) {
        // A boss's shape isn't a beast of its own, one that never leaves by itself can be found where it is, and curses have
        // their own way of coming back.
        if (beast.isBorrowed() || beast.isPersistenceRequired() || BeastTraits.of(beast.beastType()).curse()) {
            return;
        }
        List<Foe> foes = new ArrayList<>(of(player));
        Optional<String> known = ExtendedBeast.of(beast).givenName();
        foes.removeIf(foe -> known.filter(foe.name()::equals).isPresent());
        if (foes.size() >= MOST) {
            return;
        }
        List<String> free = NAMES.stream().filter(name -> foes.stream().noneMatch(foe -> foe.name().equals(name))).toList();
        String name = known.orElseGet(() -> Util.getRandom(free, player.getRandom()));
        // It only grows so far, but never gets weaker than it was.
        int next = Math.max(beast.beastLevel(), Math.min(beast.beastLevel() + 1, STRONGEST));
        Foe foe = new Foe(beast.beastType().id(), next, name);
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
        List<Foe> same = of(player).stream().filter(foe -> foe.type().equals(beast.beastType().id())).toList();
        if (!same.isEmpty() && player.getRandom().nextBoolean()) {
            Foe foe = Util.getRandom(same, player.getRandom());
            beast.setBeastLevel(foe.level());
            ExtendedBeast.of(beast).nameFoe(foe.name(), player.getUUID());
        }
    }

    /** It is dead. If its player isn't here right now, it stays on their list and comes once more. */
    static void settle(BeastEntity beast) {
        ServerPlayer player = ExtendedBeast.of(beast).foeOf() == null ? null : beast.level().getServer().getPlayerList().getPlayer(ExtendedBeast.of(beast).foeOf());
        if (player != null) {
            player.setAttached(FOES, of(player).stream().filter(foe -> !ExtendedBeast.of(beast).givenName().equals(Optional.of(foe.name()))).toList());
        }
    }

    private OldFoes() {
    }
}
