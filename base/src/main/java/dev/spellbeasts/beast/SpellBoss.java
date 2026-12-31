package dev.spellbeasts.beast;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * One of the few creatures that hardly anyone has ever seen. It lives in a lair and fights like any other beast, but it is far
 * stronger, and its name stands over the fight. A rare one is stronger still and looks different, but has no attacks of its own.
 */
public abstract class SpellBoss extends BeastEntity {
    /** As far as its name is seen, in blocks. */
    private static final double SEEN_FROM = 40;
    /** Ticks for which it stays after the fight. */
    private static final int STAYS = 100;

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), beastType().displayName(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private int alone = STAYS;

    protected SpellBoss(EntityType<? extends SpellBoss> type, Level level) {
        super(type, level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && isAlive()) {
            alone = getTarget() == null ? alone + 1 : 0;
            bar.setProgress(getHealth() / getMaxHealth());
            if (tickCount % 10 == 0) {
                boolean isFighting = alone < STAYS && !isHelper();
                List.copyOf(bar.getPlayers()).stream().filter(player -> !isFighting || !sees(player)).forEach(bar::removePlayer);
                if (isFighting) {
                    level.getPlayers(this::sees).forEach(bar::addPlayer);
                }
            }
        }
    }

    private boolean sees(ServerPlayer player) {
        return player.level() == level() && player.distanceTo(this) < SEEN_FROM;
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        bar.removeAllPlayers();
    }
}
