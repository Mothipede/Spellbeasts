package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.Rank;
import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.journal.Deed;
import dev.spellbeasts.runesilver.LastLevel;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The boss of the bosses, in the middle of the colosseum: the first of the Shifters, and no archivist. It is one of
 * the six spell bosses for a while, then itself for a move or two, and then another boss. Each of them comes back with the health
 * that it had left, and the island of its lands is tied to that. As long as one of them is left, hardly anything hurts The Founder
 * itself. Once all are beaten, it only fights as itself, and every blow counts. Beaten, it kneels and fades away, and the way back
 * bursts open in a light from the middle of the arena.
 *
 * <p>Its own attacks: cuts that fly out like a fan, a sweep all round it, stones that fall where its enemy goes, and waves of the
 * floor. Whoever keeps away finds it right in front of them.
 */
public final class Founder extends Shapeshifter {
    // The times belong to the movements in art/models/extended/founder.model.
    static final Attack CUTS = new Attack("cuts", 16, 2, 16, 18, 14);
    static final Attack SWEEP = new Attack("sweep", 20, 14, 18, 7, 16);
    static final Attack RAIN = new Attack("rain", 50, 20, 0, 24, 14);
    static final Attack SLAM = new Attack("slam", 30, 14, 16, 16, 16);

    // How hard the fight is: 5 on the ladder of docs/FIGHTS.md for somebody in the best gear, and far too much in diamond.
    /** The health of the spell bosses it turns into, compared with wild ones. */
    private static final float SHAPE_HEALTH = 1;
    /** How hard its bosses hit, and how hard it hits itself. */
    private static final float SHAPE_DAMAGE = 1.8F;
    private static final float DAMAGE = 1.1F;

    /** It is one boss for so many ticks, and then until the end of what that is doing. */
    private static final int SHAPED_FOR = 300;
    /** With so little of its health left, a boss fights to the end. */
    private static final float FIGHTS_ON_BELOW = 0.1F;
    /** So many moves of its own at most before the next boss, and so many ticks if it finds nobody to hit. */
    private static final int MOVES_BETWEEN = 2;
    private static final int BETWEEN_AT_MOST = 240;
    /** Ticks until its first move when it is back. */
    private static final int GATHERS_FOR = 20;
    /** What is left of a blow while there are bosses to beat. */
    private static final float PROTECTED = 0.1F;

    /** How far from the middle of the arena it and its shapes may go, in blocks. */
    static final int STAYS_WITHIN = 36;
    private static final int CUT_FLIES = 14;
    private static final int STONE_EVERY = 8;
    private static final int STONE_FALLS = 22;
    private static final float STONE_RADIUS = 2.4F;
    private static final int WAVE_EVERY = 12;
    private static final double STEPS_FROM = 10;
    private static final int STEP_PAUSE = 100;

    /** Ticks for which it stands there before each shape, and the rune on its robe turns into that of the lands that the boss is from. */
    public static final int CHANGES_FOR = 50;
    /** Client: ticks until it has come together again after a boss. */
    public static final int COMES_BACK_FOR = 12;

    // Its end, in ticks since it has been beaten. The movement is "death" in its model file.
    /** It kneels on its arm by now, and begins to fade. */
    public static final int FADES_FROM = 45;
    public static final int FADES_FOR = 60;
    /** Light comes out of the middle of the arena, more and more, until that bursts and the way back is there. */
    public static final int LIGHT_FROM = 40;
    public static final int BURSTS_AT = 115;
    /** So long the light takes to go out after that. */
    public static final int GOES_OUT_FOR = 20;
    /** While it fades, pieces fall off it so often. */
    private static final int CRUMBLES_EVERY = 9;

    /** What breaks off it is white like its robe. */
    private static final int SCRAPS = 0xEAE4D9;

    /** The health that each boss has left, from 1 to 0, in the order of {@link Lands}. */
    private final float[] left = new float[Lands.values().length];
    /** So many moves are still to come before it turns into the next boss. */
    private int moves;
    private int steppedAt;
    /** Client: for how long it has been changing. */
    private int changing;
    /** Client: for how long it has been there again after the last boss. Whoever has just come sees it whole. */
    private int backFor = COMES_BACK_FOR;

    Founder(EntityType<? extends Founder> type, Level level) {
        super(type, level);
    }

    // Its shapes

    @Override
    protected void onWake(ServerLevel level) {
        Arrays.fill(left, 1);
        nextBoss(level);
    }

    /** Any that isn't beaten, but not the same one twice in a row unless it is the last. */
    private void nextBoss(ServerLevel level) {
        List<Lands> all = Arrays.stream(Lands.values()).filter(lands -> left[lands.ordinal()] > 0).toList();
        List<Lands> others = all.stream().filter(lands -> lands != lands()).toList();
        setLands(Util.getRandom(others.isEmpty() ? all : others, random));
        change(level);
    }

    private boolean hasBossesLeft() {
        for (float health : left) {
            if (health > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected BeastType<?> nextShape() {
        return lands().spellBoss();
    }

    @Override
    protected float nextHealth() {
        return left[lands().ordinal()];
    }

    @Override
    protected Vec3 changesAt() {
        return floor(position());
    }

    @Override
    public float shapeHealth() {
        return SHAPE_HEALTH;
    }

    @Override
    public float shapeDamage() {
        return SHAPE_DAMAGE;
    }

    @Override
    protected int changesFor() {
        return CHANGES_FOR;
    }

    @Override
    protected boolean isSeenChanging() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            changing = state() == State.CHANGING ? changing + 1 : 0;
            backFor = isInvisible() ? 0 : Math.min(backFor + 1, COMES_BACK_FOR);
        } else if (level() instanceof ServerLevel level && isAlive() && isItself() && hasBossesLeft()) {
            boolean isDone = moves <= 0 && currentAttack() == null || inState() > BETWEEN_AT_MOST;
            if (isDone && !isOpen()) {
                nextBoss(level);
            }
        }
    }

    /** Client: for how many ticks it has been changing into the next boss, or 0. */
    public int changing() {
        return changing;
    }

    /** Client: for how many ticks it has been back, at most {@link #COMES_BACK_FOR}. */
    public int backFor() {
        return backFor;
    }

    /** Whether it fights as itself, between two bosses or after the last. */
    boolean isItself() {
        return state() == State.ITSELF;
    }

    @Override
    protected boolean isRareShape(int number) {
        return false;
    }

    /** The spell bosses that it turns into have auras of their own. */
    @Override
    public float auraWidth() {
        return isInvisible() ? 0 : getBbWidth();
    }

    @Override
    protected void glitter(ServerLevel level, int count) {
        level.sendParticles(new DustParticleOptions(SCRAPS, 1.2F), getX(), getY() + 1.6, getZ(), count, 0.6, 0.9, 0.6, 0);
    }

    @Override
    protected SoundEvent wakingVoice() {
        return ShapeshifterModule.FOUNDER_WAKES;
    }

    @Override
    protected SoundEvent changingVoice() {
        return ShapeshifterModule.FOUNDER_STRAINS;
    }

    /** One hears it breathe whenever it is there. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isInvisible() ? null : ShapeshifterModule.FOUNDER_BREATHES;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }

    /** The same for all lands. */
    @Override
    public float getVoicePitch() {
        return 0.95F + random.nextFloat() * 0.1F;
    }

    @Override
    protected double wakesWithin() {
        return ColosseumModule.WAKING_DISTANCE;
    }

    /** All of the colosseum, up to where one arrives. */
    @Override
    protected double fightsWithin() {
        return 100;
    }

    @Override
    protected double shapesStayWithin() {
        return STAYS_WITHIN;
    }

    /** The bosses have bars of their own. */
    @Override
    protected boolean hasBar() {
        return super.hasBar() && state() != State.SHAPED;
    }

    /** There is only one of it, so its bar and its name have colours of their own. */
    @Override
    protected @Nullable Rank rank() {
        return null;
    }

    /** It has the lands of the boss that it turns into, but not the name of their Shifter. */
    @Override
    protected Component getTypeName() {
        return getType().getDescription();
    }

    @Override
    protected Component barName() {
        return beastType().displayName();
    }

    /** Everyone in the colosseum is part of this fight. */
    @Override
    protected boolean showsBarToAll() {
        return true;
    }

    /** White as long as its bosses protect it. */
    @Override
    protected BossEvent.BossBarColor barColor() {
        return hasBossesLeft() ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.RED;
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        float taken = super.damageTaken(source, amount);
        // It can't die before its bosses, except by a command.
        return !hasBossesLeft() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? taken : Math.min(taken * PROTECTED, getHealth() - 1);
    }

    /** In the fight its lands are those of its shape, which gives it their colour. While it waits, those of the first one. */
    @Override
    protected void lookAround(ServerLevel level) {
        setLands(Lands.values()[0]);
    }

    @Override
    protected void onShapeHealth(ServerLevel level, BeastEntity shape, float health) {
        left[lands().ordinal()] = health;
        FounderFight.setIsland(level, lands(), health);
        if (health > FIGHTS_ON_BELOW && inState() > SHAPED_FOR && shape.currentAttack() == null && !shape.isOpen()) {
            leaveShape(level);
        }
    }

    @Override
    protected void afterShape(ServerLevel level) {
        enter(State.ITSELF);
        setTarget(level.getNearestPlayer(this, fightsWithin()));
        moves = 1 + random.nextInt(MOVES_BETWEEN);
        if (!hasBossesLeft()) {
            // For everyone to see: now it can be beaten.
            Burst.show(this, position(), 5);
            wave(position(), 0, 180, 14, 20, SLAM).hits(null).appear();
            playSound(ShapeshifterModule.FOUNDER_RISES, 4, 1);
        }
    }

    @Override
    protected void onReset(ServerLevel level) {
        FounderFight.prepare(level);
    }

    /** What it turns into stays a surprise, so the bestiary isn't told. */
    @Override
    protected void onNewShape(BeastType<?> shape, List<ServerPlayer> fighters) {
    }

    @Override
    protected void onWin(ServerLevel level, List<ServerPlayer> winners) {
        winners.forEach(LastLevel::give);
        winners.forEach(Deed.FOUNDER_BEATEN::done);
        FounderFight.won(level);
    }

    // Its end

    /** Where the light comes from. Works on both sides. */
    public Vec3 heart() {
        return level().dimension() == ColosseumModule.DIMENSION ? ColosseumModule.MIDDLE : position();
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        int since = deathTime - BURSTS_AT;
        if (!(level() instanceof ServerLevel level)) {
            if (since == 0) {
                level().players().stream().filter(Player::isLocalPlayer).forEach(this::jolt);
            }
            return;
        }
        int fading = deathTime - FADES_FROM;
        if (fading >= 0 && fading < FADES_FOR && fading % CRUMBLES_EVERY == 0) {
            playSound(ShapeshifterModule.FOUNDER_CRUMBLES, 1.5F, getVoicePitch());
        }
        if (deathTime == LIGHT_FROM) {
            level.playSound(null, BlockPos.containing(heart()), ShapeshifterModule.FOUNDER_LIGHT, getSoundSource(), 4, 1);
        } else if (since == 0) {
            burst(level);
        } else if (since >= GOES_OUT_FOR) {
            remove(RemovalReason.KILLED);
        }
    }

    /** Client: the screen jerks away from the light once, as when TNT hurts somebody. */
    private void jolt(Player player) {
        Vec3 to = heart().subtract(player.position());
        player.animateHurt((float) Math.toDegrees(Mth.atan2(to.z, to.x)) - player.getYRot());
    }

    /** Only looks and sounds like an explosion. */
    private void burst(ServerLevel level) {
        Vec3 heart = heart();
        level.playSound(null, BlockPos.containing(heart), ShapeshifterModule.FOUNDER_BURSTS, getSoundSource(), 8, 1);
        // Seen from everywhere in the arena.
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, heart.x, heart.y + 1.5, heart.z, 3, 1.5, 1, 1.5, 0);
        level.sendParticles(ParticleTypes.END_ROD, true, true, heart.x, heart.y + 1.5, heart.z, 160, 0.5, 0.5, 0.5, 0.6);
        wave(heart, 0, 180, STAYS_WITHIN / 2F, 24, SLAM).hits(null).appear();
        FounderFight.openWayBack(level);
    }

    // Itself

    @Override
    protected float damageOf(Attack attack) {
        return super.damageOf(attack) * DAMAGE;
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (inState() < GATHERS_FOR) {
            return null;
        }
        if (distance > STEPS_FROM && tickCount - steppedAt > STEP_PAUSE) {
            stepTo(target);
            return CUTS;
        }
        return choose()
                .add(distance < SWEEP.reach(), SWEEP, isCrowded() ? 10 : 5)
                .add(distance < CUTS.reach(), CUTS, 5)
                .add(distance < SLAM.reach() - 3, SLAM, 4)
                .add(hasRested(RAIN, 200), RAIN, 4)
                .pick();
    }

    @Override
    protected int restAfter(Attack attack) {
        return isWeak() ? 8 : 18;
    }

    /** Gone, and there again five blocks in front of its enemy. */
    private void stepTo(LivingEntity target) {
        steppedAt = tickCount;
        Vec3 from = position();
        Vec3 away = from.subtract(target.position()).multiply(1, 0, 1).normalize();
        Vec3 to = floor(target.position().add(away.scale(5)));
        Burst.show(this, from, 2);
        teleportTo(to.x, to.y, to.z);
        setDeltaMovement(Vec3.ZERO);
        Burst.show(this, to, 2);
        playSound(ShapeshifterModule.CUT, 2, 0.6F);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        int since = tick - attack.windUp();
        if (tick == 0) {
            moves--;
            playSound(attack == SLAM || attack == RAIN ? ShapeshifterModule.FOUNDER_STRAINS : ShapeshifterModule.FOUNDER_GRUNTS, 2, getVoicePitch());
        }
        if (attack == CUTS && since == 0) {
            playSound(ShapeshifterModule.CUT, 2, 1);
            int side = isWeak() ? 3 : 2;
            for (int i = -side; i <= side; i++) {
                Show.of(this, Show.Kind.SLASH, position().add(0, 0.6, 0), yawOf(aim()) + i * 24, CUT_FLIES).size(CUTS.reach()).wide(1.4)
                        .hits(victim -> strike(victim, CUTS)).appear();
            }
        } else if (attack == SWEEP) {
            if (since == 0) {
                playSound(ShapeshifterModule.SWEEP, 2, 1);
            }
            if (attack.isActive(tick)) {
                strikeInFront(SWEEP, 200);
            }
            if (since == attack.active()) {
                wave(position(), yawOf(aim()), 70, 12, 14, SWEEP).appear();
            }
        } else if (attack == RAIN && tick >= 10 && tick % STONE_EVERY == 2 && tick < attack.length() - 6 && getTarget() != null) {
            stone(level, floor(tick % (3 * STONE_EVERY) == 2 ? ahead(getTarget(), STONE_FALLS * 0.7) : getTarget().position()));
        } else if (attack == SLAM && since >= 0 && since % WAVE_EVERY == 0) {
            playSound(ShapeshifterModule.CRASH, 3, 1);
            wave(position(), 0, 180, SLAM.reach(), 20, SLAM).appear();
            for (int i = 0; i < 10; i++) {
                Vec3 out = Vec3.directionFromRotation(0, i * 36);
                spike(position().add(out.scale(2.4)), yawOf(out), 2.2, 24);
            }
        }
    }

    private void stone(ServerLevel level, Vec3 at) {
        GroundMark.place(this, null, GroundMark.Style.GOLD, at, STONE_RADIUS, STONE_FALLS);
        Show.of(this, Show.Kind.FALL, at, 0, STONE_FALLS).size(2.2).block(ground(at)).from(above(at, new Vec3(3, 16, 3))).appear();
        later(STONE_FALLS, () -> {
            level.playSound(null, BlockPos.containing(at), ShapeshifterModule.CRASH, getSoundSource(), 2, 1.2F);
            nextStrike();
            strikeAround(at, STONE_RADIUS, RAIN);
            wave(at, 0, 180, STONE_RADIUS + 1, 6, RAIN).hits(null).appear();
        });
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SWEEP || attack == SLAM) {
            toss(victim, victim.position().subtract(position()), 0.9);
        }
    }
}
