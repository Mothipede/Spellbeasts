package dev.spellbeasts.beast;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

/**
 * The name and the health that stand over a fight. They tell how rare a beast is, so nobody sees them by only coming near: a
 * player has to be attacked first, or to hit it. A pack has one bar for all of it.
 */
public final class FightBar {
    /** As far as it is seen, in blocks. */
    private static final double SEEN_FROM = 40;
    /** Ticks for which it stays after the fight. */
    private static final int STAYS = 100;
    private static final int LOOKS_EVERY = 10;

    private final ServerBossEvent bar;
    /** Everyone who has been in this fight. */
    private final Set<UUID> fighters = new HashSet<>();
    private int quietFor = STAYS;
    /** How many the pack had when none of them was beaten yet. */
    private int most;

    public FightBar(BossEvent.BossBarOverlay overlay) {
        bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.WHITE, overlay);
    }

    /** This player has hit it. */
    public void hitBy(ServerPlayer player) {
        quietFor = 0;
        fighters.add(player.getUUID());
    }

    /**
     * Every tick while the one it belongs to lives.
     *
     * @param pack      everyone whose health it shows, and who makes somebody part of the fight by attacking them
     * @param seenByAll whether also those see it who only stand near the fight
     */
    public void tick(ServerLevel level, List<? extends Fighter> pack, Supplier<Component> name, BossEvent.BossBarColor color, boolean seenByAll) {
        boolean isQuiet = true;
        // In parts of each one's health, because that changes with the number of players near it.
        float left = 0;
        for (Fighter one : pack) {
            left += one.getHealth() / one.getMaxHealth();
            if (one.getTarget() != null) {
                isQuiet = false;
                if (one.getTarget() instanceof ServerPlayer player) {
                    fighters.add(player.getUUID());
                }
            }
        }
        quietFor = isQuiet ? quietFor + 1 : 0;
        most = Math.max(most, pack.size());
        bar.setColor(color);
        bar.setProgress(left / most);
        if (level.getGameTime() % LOOKS_EVERY != 0) {
            return;
        }
        if (quietFor >= STAYS) {
            hide();
            return;
        }
        bar.setName(name.get());
        Predicate<ServerPlayer> sees = player -> player.level() == level && player.distanceTo(pack.getFirst()) < SEEN_FROM
                && (seenByAll || fighters.contains(player.getUUID()));
        List.copyOf(bar.getPlayers()).stream().filter(sees.negate()).forEach(bar::removePlayer);
        level.getPlayers(sees).forEach(bar::addPlayer);
    }

    /** The fight is over, and the next one begins without knowing anybody. */
    public void hide() {
        bar.removeAllPlayers();
        fighters.clear();
    }

    /** Works on the server, for tests. */
    public ServerBossEvent shown() {
        return bar;
    }
}
