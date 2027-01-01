package dev.spellbeasts.beast;

import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.boss.Show;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.BinaryAnimator;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One of the few creatures that hardly anyone has ever seen. It lives in a lair and fights like any other beast, but it is far
 * stronger, and its name stands over the fight. A rare one is stronger still and looks different, but has no attacks of its own.
 */
public abstract class SpellBoss extends BeastEntity {
    /** As far as its name is seen, in blocks. */
    private static final double SEEN_FROM = 40;
    /** Ticks for which it stays after the fight. */
    private static final int STAYS = 100;
    private static final int BLAZES_UP = 8;
    private static final float TURNS = 1;
    private static final float BLAZING_TURNS = 9;
    /** So fast it leaves a trail, in blocks a tick, with one burst every so many ticks. */
    private static final double FAST = 0.3;
    private static final int TRAIL_EVERY = 4;
    /** Blows that reach no further than this land in front of its feet. */
    private static final double SHORT = 6;

    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), beastType().displayName(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private int alone = STAYS;
    /** Client: how far the halo of a super rare one has turned, in degrees, and how much it blazes up in an attack. */
    private float turned;
    private float turnedBefore;
    public final BinaryAnimator blaze = new BinaryAnimator(BLAZES_UP);

    /** What is still to come out of an attack, also after it has ended. */
    private final List<Planned> planned = new ArrayList<>();

    private record Planned(int at, Runnable what) {
    }

    protected SpellBoss(EntityType<? extends SpellBoss> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean isBoss() {
        return true;
    }

    /** Whether this is a super rare one. Its attacks are the same, but all of them are made of white, gold and black. */
    public static boolean isGodly(Fighter fighter) {
        return fighter instanceof SpellBoss boss && boss.isRare();
    }

    /** How wide the flecks are spread that rise round it, in blocks, and 0 while there are none. */
    public float auraWidth() {
        return isInvisible() ? 0 : getBbWidth();
    }

    public int auraFlecks() {
        return 12;
    }

    /** Works on the client, for its halo. */
    public final float turned(float partialTicks) {
        return Mth.lerp(partialTicks, turnedBefore, turned);
    }

    /** Client: once a tick. One on a trophy does nothing else. */
    public final void turnHalo() {
        blaze.tick(shownAttack() != null);
        turnedBefore = turned;
        turned += haloTurn();
    }

    /** How far it turns in this tick, in degrees. */
    protected float haloTurn() {
        return Mth.lerp(blaze.getFactor(1), TURNS, BLAZING_TURNS);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            turnHalo();
        } else if (isRare() && currentAttack() != null) {
            showOff(currentAttack(), attackTicks() - currentAttack().windUp());
        }
        if (level() instanceof ServerLevel level && isAlive()) {
            List<Planned> due = planned.stream().filter(next -> next.at <= tickCount).toList();
            planned.removeAll(due);
            due.forEach(next -> next.what.run());
            alone = getTarget() == null ? alone + 1 : 0;
            bar.setColor(barColor());
            bar.setProgress(getHealth() / getMaxHealth());
            if (tickCount % 10 == 0) {
                boolean isFighting = alone < STAYS && !hidesBar();
                List.copyOf(bar.getPlayers()).stream().filter(player -> !isFighting || !sees(player)).forEach(bar::removePlayer);
                if (isFighting) {
                    level.getPlayers(this::sees).forEach(bar::addPlayer);
                }
            }
        }
    }

    protected BossEvent.BossBarColor barColor() {
        return isRare() ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE;
    }

    /** Whether its name doesn't stand over the fight, although it fights. */
    protected boolean hidesBar() {
        return isHelper();
    }

    /** @param since ticks since the blow began */
    private void showOff(Attack attack, int since) {
        if (since == 1 && attack.reach() > 0 && attack.reach() < SHORT) {
            Burst.show(this, position().add(aim().scale(getBbWidth() / 2 + 1)), 1.4F);
        } else if (since > 0 && since < attack.active() && since % TRAIL_EVERY == 0 && getDeltaMovement().horizontalDistance() > FAST) {
            Burst.show(this, position(), 1);
        }
    }

    private boolean sees(ServerPlayer player) {
        return player.level() == level() && player.distanceTo(this) < SEEN_FROM;
    }

    /** Does this so many ticks from now, unless it is dead by then. */
    protected final void later(int ticks, Runnable what) {
        planned.add(new Planned(tickCount + ticks, what));
    }

    /**
     * A wave that runs along the floor and has to be jumped.
     *
     * @param degrees how wide it is to each side of the yaw, 180 for all round
     * @param life    ticks until it is as far as it gets
     */
    protected final Show wave(Vec3 at, float yaw, double degrees, double size, int life, Attack attack) {
        return Show.of(this, Show.Kind.WAVE, floor(at), yaw, life).size(size).wide(degrees).hits(victim -> {
            if (hasLineOfSight(victim)) {
                strike(victim, attack, strikeSource());
            }
        });
    }

    /** What comes up out of the floor here: what the floor is made of, or gold, white and black for a super rare one. */
    protected final BlockState ground(Vec3 at) {
        if (isRare()) {
            return List.of(Blocks.GOLD_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.POLISHED_BLACKSTONE).get(random.nextInt(3)).defaultBlockState();
        }
        BlockState state = level().getBlockState(BlockPos.containing(floor(at).subtract(0, 0.1, 0)));
        return state.isAir() ? Blocks.STONE.defaultBlockState() : state;
    }

    /** One stone that shoots up out of the ground and leans this way. */
    protected final void spike(Vec3 at, float yaw, double height, int life) {
        Show.of(this, Show.Kind.SPIKE, floor(at), yaw, life).size(height).wide(18 + random.nextFloat() * 14).block(ground(at)).appear();
    }

    /** Where something that falls onto this place comes from, seen from there: under the ceiling, if there is one. */
    protected final Vec3 above(Vec3 at, Vec3 from) {
        Vec3 start = at.add(0, 0.5, 0);
        BlockHitResult hit = level().clip(new ClipContext(start, start.add(from), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getLocation().subtract(at).scale(hit.getType() == HitResult.Type.MISS ? 1 : 0.9);
    }

    /** The floor under this place, or this place if there is none near it. */
    protected final Vec3 floor(Vec3 at) {
        BlockHitResult hit = level().clip(new ClipContext(at.add(0, 1.5, 0), at.subtract(0, 6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }

    /** So far along the ground from here, or to the wall in between. */
    protected final Vec3 wayTo(Vec3 from, Vec3 way, double length) {
        Vec3 start = from.add(0, 1.2, 0);
        return level().clip(new ClipContext(start, start.add(way.scale(length)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getLocation().subtract(0, 1.2, 0);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (isDeadOrDying()) {
            bar.removeAllPlayers();
        }
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        bar.removeAllPlayers();
    }
}
