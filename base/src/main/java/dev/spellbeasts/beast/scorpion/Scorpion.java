package dev.spellbeasts.beast.scorpion;

import net.minecraft.world.level.block.Blocks;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.beast.GroundMark;
import java.util.List;
import java.util.ArrayList;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Holds with its pincers and stabs over its head, through armour. From farther away it comes under the ground, with only the
 * stinger showing, and bursts out where its target will be. Water floods it out of there. A rare one first cuts right past its
 * target with the spines on its back above the sand, and only then comes back to burst out.
 */
public final class Scorpion extends BeastEntity {
    static final Attack SNIP = new Attack("snip", 12, 3, 17, 1.9F, 7);
    static final Attack STING = new Attack("sting", 16, 3, 26, 2, 8);
    /** The way under the ground. Only the spines of a rare one hurt on it. {@link #ERUPT} follows. */
    static final Attack BURROW = new Attack("burrow", 16, 60, 1, 24, 6);
    static final Attack ERUPT = new Attack("erupt", 18, 4, 20, 2.2F, 10);
    static final Attack VENOM = new Attack("venom", 20, 10, 16, 10, 6);
    static final Attack WHIRL = new Attack("whirl", 14, 6, 22, 2.6F, 8);
    // Only the rare one has these.
    static final Attack TWIN_STING = new Attack("twin_sting", 14, 14, 24, 2, 4);
    /** Its stinger works its way under the ground and comes up again and again, everywhere its target has just been. */
    static final Attack TRAIL = new Attack("trail", 18, 50, 20, 14, 6);

    /** In degrees. A stab is narrow: one step aside is enough. */
    private static final float SNIP_WIDTH = 100;
    private static final float STING_WIDTH = 38;
    private static final float VENOM_WIDTH = 44;
    /** It throws itself forward with the stab, once its aim is fixed: so fast, for so many ticks, but not into its target. */
    private static final double LUNGE = 0.5;
    private static final int LUNGE_TICKS = 4;
    private static final double LUNGE_ENDS_AT = 2;
    /** It stabs at whoever is this near, less than the reach and the lunge together, because its target moves too. */
    private static final double STING_WITHIN = 3;
    /** The levels of Breach in its stinger, which is what a win over it can give. */
    private static final int BREACH = 3;
    private static final int RARE_BREACH = 4;
    private static final int POISON = 5 * 20;
    /** How long whoever the pincers have caught is slowed. Until just before the stab that follows: that is the moment to get away. */
    private static final int HELD = 30;

    /** Of the twin sting: the ticks in which it aims again, and when it lands. */
    private static final int SECOND_AIM_FROM = 17;
    private static final int SECOND_AIM_UNTIL = 18;
    private static final int SECOND_STAB = 24;
    /** A weak one stabs again as soon as it has pulled the stinger out. */
    private static final int STABS_AGAIN = 12;

    private static final double BURROW_FROM = 3.5;
    /** From the end of one way under the ground to the next one, in ticks. */
    private static final int BURROW_PAUSE = 140;
    /** Under the ground, in blocks a tick: faster than anyone runs. */
    private static final double BURROW_SPEED = 0.42;
    /** It aims this many ticks ahead: a little less than it takes to come out, or whoever runs in a circle would never be caught. */
    private static final int BURROW_AHEAD = 13;
    /** So many blocks from the place it wants to be, it comes up. */
    private static final double THERE = 0.8;
    private static final int DEEPEST_DROP = 2;
    /** How much of a hit gets through to it under the ground, when only the tail can be hit. */
    private static final float BURROWED_TAKES = 0.25F;
    private static final int FLOODED = 90;
    private static final double THROWS_UP = 1.6;

    // The rare one's way under the ground.
    /** It cuts past its target in a straight line: in blocks a tick, and so many blocks beyond. */
    private static final double CUT_SPEED = 0.5;
    private static final double CUTS_PAST = 4;
    /** If its target is farther away than it gets in this many ticks, it leaves the cut out, or there would be no time to come back. */
    private static final int LONGEST_CUT = 32;
    /** How far from its middle the spines catch someone, and how hard they throw them aside. */
    private static final double SPINES = 0.4;
    private static final double SPINES_THROW = 0.5;
    /** It comes up this far from its target, so that the spines spare whoever has dodged them. The eruption reaches farther. */
    private static final double RARE_THERE = 1.8;

    private static final double VENOM_FROM = 3.5;
    private static final int VENOM_PAUSE = 160;
    /** How far behind its middle the bulbs hang while they fill, in blocks. */
    private static final double BULBS_BACK = 1.6;
    private static final ParticleOptions VENOM_DROP = new DustParticleOptions(0x4FD9B4, 1.6F);
    /** For the second skin, whose venom is amber. */
    private static final ParticleOptions VENOM_DROP_B = new DustParticleOptions(0xF2B436, 1.6F);

    /** From one place that it notes to the next, how many it notes, and how long after that the stinger comes up there. */
    private static final int TRACK_EVERY = 8;
    private static final int TRACKS = 5;
    private static final int STINGS_AFTER = 16;
    private static final double TRACK_RADIUS = 1.1;
    private static final int STINGER_STANDS = 14;
    private static final int TRAIL_PAUSE = 220;

    /** Where its target has been during {@link #TRAIL}. */
    private final List<Vec3> tracks = new ArrayList<>();
    private long nextBurrowAt;
    /** The tick of {@link #BURROW} at which the straight cut past its target ends. */
    private int cutEnds;
    /** Whether the pincers have just caught somebody, so that the stab comes at once. */
    private boolean holds;
    /** Whether this is the second stab in a row, which it does when it is weak. */
    private boolean secondSting;
    /** Counts as what it strikes with while it stabs. Never seen and never dropped. */
    private @Nullable ItemStack stinger;

    public Scorpion(EntityType<? extends Scorpion> type, Level level) {
        super(type, level);
    }

    // Choosing

    /**
     * It grips, and stabs who it holds. From farther away it comes under the ground, and that is also how it gets rid of
     * whoever crowds it. It also whirls round at those, and spits at who keeps away. The stinger of a rare one follows people's tracks.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        double gap = distance - getBbWidth() / 2;
        if (holds) {
            holds = false;
            // Whoever has got away meanwhile isn't stabbed at.
            if (gap < STING_WITHIN && hasLineOfSight(target)) {
                return stab();
            }
        }
        boolean sees = hasLineOfSight(target);
        boolean isGone = distance >= BURROW_FROM;
        // Looking for a way under the ground takes a while, so it isn't done every tick. What else reaches far waits for that too,
        // or it would always come first.
        boolean looksAhead = tickCount % 10 == 0;
        boolean canDig = looksAhead && (isGone || isCrowded()) && level().getGameTime() >= nextBurrowAt && canBurrow() && canReach(target);
        Attack next = choose()
                .add(sees && gap < SNIP.reach(), SNIP, 3)
                .add(sees && gap < STING_WITHIN, STING, 1.5)
                .add(canDig, BURROW, isGone ? 6 : 4)
                .add(sees && lastAttack() != null && gap < WHIRL.reach() - 0.5, WHIRL, isAtItsBack(target) || isCrowded() ? 6 : 1)
                .add(sees && looksAhead && distance >= VENOM_FROM && distance < VENOM.reach() && hasRested(VENOM, VENOM_PAUSE), VENOM, isKeptAway() ? 7 : 4)
                .add(sees && looksAhead && isRare() && distance < TRAIL.reach() && hasRested(TRAIL, TRAIL_PAUSE), TRAIL, 4)
                .pick();
        return next == STING ? stab() : next;
    }

    private Attack stab() {
        secondSting = false;
        return isRare() && getRandom().nextBoolean() ? TWIN_STING : STING;
    }

    /** It needs dry ground to dig in. From a book it stays where its owner can see it. */
    private boolean canBurrow() {
        return !isHelper() && onGround() && !isInWater();
    }

    /** Cuts off the way of whoever runs past. The venom flies one block a tick. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        if (attack == BURROW) {
            return AIM_LOCK + distance / CUT_SPEED;
        }
        return attack == VENOM ? AIM_LOCK + distance : attack == STING || attack == TWIN_STING ? AIM_LOCK : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        // The pincers hold only for a moment.
        return attack == SNIP && holds ? 0 : 30;
    }

    // Attacking

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == SNIP) {
            tickSnip(tick);
        } else if (attack == STING) {
            tickSting(tick);
        } else if (attack == BURROW) {
            tickBurrow(level, tick);
        } else if (attack == ERUPT) {
            tickErupt(level, tick);
        } else if (attack == TWIN_STING) {
            tickTwinSting(tick);
        } else if (attack == VENOM) {
            tickVenom(level, tick);
        } else if (attack == TRAIL) {
            tickTrail(level, tick);
        } else {
            tickWhirl(level, tick);
        }
    }

    private void tickSnip(int tick) {
        if (tick == 0) {
            holds = false;
        }
        if (tick == SNIP.windUp()) {
            playSound(ScorpionModule.SNIP);
        }
        if (SNIP.isActive(tick)) {
            strikeInFront(SNIP, SNIP_WIDTH);
        }
    }

    private void tickSting(int tick) {
        if (tick == 0) {
            playSound(ScorpionModule.RATTLE);
        }
        stabAt(STING, tick, STING.windUp());
        if (tick == STING.windUp() + STABS_AGAIN && isWeak() && !secondSting && getTarget() != null) {
            startAttack(STING);
            secondSting = true;
        }
    }

    private void tickTwinSting(int tick) {
        if (tick == 0) {
            playSound(ScorpionModule.RATTLE);
        }
        stabAt(TWIN_STING, tick, TWIN_STING.windUp());
        if (tick >= SECOND_AIM_FROM && tick <= SECOND_AIM_UNTIL && getTarget() != null) {
            turnAim(aimedPlace(TWIN_STING, getTarget()), 60);
        }
        if (tick == SECOND_STAB - 1) {
            nextStrike();
        }
        stabAt(TWIN_STING, tick, SECOND_STAB);
    }

    /** One stab that lands at this tick of the attack and can hurt for three. It lunges with it. */
    private void stabAt(Attack attack, int tick, int lands) {
        if (tick > lands - LUNGE_TICKS && tick <= lands) {
            boolean isNear = getTarget() != null && distanceTo(getTarget()) < LUNGE_ENDS_AT;
            if (!isNear && !isEdgeAhead(BURROW_SPEED, 1, DEEPEST_DROP)) {
                dash(LUNGE);
            }
        }
        if (tick == lands) {
            playSound(ScorpionModule.STING);
        }
        if (tick >= lands && tick < lands + 3) {
            strikeInFront(attack, STING_WIDTH);
        }
    }

    private void tickBurrow(ServerLevel level, int tick) {
        if (tick % 5 == 0) {
            playSound(ScorpionModule.DIG);
            throwUpGround(level, tick < BURROW.windUp() ? 30 : 12, 0.6);
        }
        if (tick < BURROW.windUp()) {
            return;
        }
        LivingEntity target = getTarget();
        if (tick == BURROW.windUp()) {
            cutEnds = isRare() && target != null ? tick + (int) ((distanceTo(target) + CUTS_PAST) / CUT_SPEED) : 0;
            if (cutEnds > tick + LONGEST_CUT) {
                cutEnds = 0;
            }
        }
        if (isRare()) {
            strikeAround(position(), SPINES, BURROW);
        }
        if (tick < cutEnds && !horizontalCollision && !isEdgeAhead(BURROW_SPEED, 1, DEEPEST_DROP)) {
            // Its aim is fixed: one step aside, and it rushes by.
            dash(CUT_SPEED);
            return;
        }
        cutEnds = 0;
        // The place where whoever runs on will be when it comes out.
        Vec3 way = target == null ? Vec3.ZERO : ahead(target, BURROW_AHEAD).subtract(position()).multiply(1, 0, 1);
        boolean isThere = way.length() < (isRare() ? RARE_THERE : THERE) || tick >= BURROW.windUp() + BURROW.active() - 1;
        if (!isThere) {
            turnAim(position().add(way), 25);
        }
        if (isThere || isEdgeAhead(BURROW_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            nextBurrowAt = level.getGameTime() + ERUPT.length() + BURROW_PAUSE;
            startAttack(ERUPT);
        } else {
            dash(Math.min(BURROW_SPEED, way.length()));
        }
    }

    private void tickErupt(ServerLevel level, int tick) {
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (tick < ERUPT.windUp()) {
            // The whole circle that it will break up trembles.
            for (int i = 0; i < 10; i++) {
                double angle = getRandom().nextDouble() * Math.TAU;
                double from = ERUPT.reach() * Math.sqrt(getRandom().nextDouble());
                WarningParticles.send(level, ground(), getX() + Math.cos(angle) * from, getY() + 0.1, getZ() + Math.sin(angle) * from,
                        1, 0, 0, 0, 0.05);
            }
            if (tick % 6 == 0) {
                playSound(ScorpionModule.DIG);
            }
            return;
        }
        if (tick == ERUPT.windUp()) {
            playSound(ScorpionModule.ERUPT);
            throwUpGround(level, 120, 1.2);
        }
        if (ERUPT.isActive(tick)) {
            strikeAround(position(), ERUPT.reach(), ERUPT);
        }
    }

    /** A spray that runs forward from the stingers, and hurts everyone it reaches. */
    private void tickVenom(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ScorpionModule.RATTLE);
        }
        if (tick < VENOM.windUp()) {
            // It drips from the bulbs, high over its back.
            Vec3 bulbs = position().subtract(aim().scale(BULBS_BACK));
            WarningParticles.send(level, venomDrop(), bulbs.x, bulbs.y + 2.4, bulbs.z, 2, 0.2, 0.1, 0.2, 0);
            return;
        }
        if (tick == VENOM.windUp()) {
            playSound(ScorpionModule.VENOM);
        }
        if (!VENOM.isActive(tick)) {
            return;
        }
        double from = tick - VENOM.windUp();
        // Falls from the height of the tail to the ground on its way.
        double height = 2.2 - 0.18 * from;
        for (int i = -4; i <= 4; i++) {
            Vec3 drop = aim().yRot((float) Math.toRadians(i * VENOM_WIDTH / 8)).scale(from + 1).add(position());
            WarningParticles.send(level, venomDrop(), drop.x, drop.y + height, drop.z, 3, 0.25, 0.25, 0.25, 0);
        }
        double limit = Math.cos(Math.toRadians(VENOM_WIDTH / 2));
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(VENOM.reach(), 2, VENOM.reach()))) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            double distance = to.length();
            boolean isReached = distance >= from - 0.5 && distance < from + 1.5 && to.normalize().dot(aim()) >= limit;
            if (isReached && hasLineOfSight(victim)) {
                strike(victim, VENOM, strikeSource());
            }
        }
    }

    /** Whoever goes on is always one step ahead of it, and whoever stops or turns back isn't. */
    private void tickTrail(ServerLevel level, int tick) {
        if (tick == 0) {
            tracks.clear();
            playSound(ScorpionModule.RATTLE);
        } else if (tick == TRAIL.windUp()) {
            playSound(ScorpionModule.STING);
            throwUpGround(level, 40, 0.6);
        }
        int since = tick - TRAIL.windUp();
        if (since < 0) {
            return;
        }
        if (since == tracks.size() * TRACK_EVERY && tracks.size() < TRACKS && getTarget() != null) {
            Vec3 at = ahead(getTarget(), 0);
            tracks.add(at);
            GroundMark.place(this, TRAIL, GroundMark.Style.EARTH, at, (float) TRACK_RADIUS, STINGS_AFTER);
        }
        int next = since - STINGS_AFTER;
        if (next >= 0 && next % TRACK_EVERY == 0 && next / TRACK_EVERY < tracks.size()) {
            Vec3 at = tracks.get(next / TRACK_EVERY);
            Show.of(this, Show.Kind.SPIKE, at, getRandom().nextInt(360), STINGER_STANDS).size(1.8).wide(16)
                    .block(Blocks.POLISHED_BLACKSTONE.defaultBlockState()).appear();
            level.playSound(null, at.x, at.y, at.z, ScorpionModule.STING, getSoundSource(), 1.5F, 0.8F);
            WarningParticles.send(level, venomDrop(), at.x, at.y + 1.6, at.z, 12, 0.2, 0.3, 0.2, 0);
            nextStrike();
            strikeAround(at, TRACK_RADIUS, TRAIL);
        }
    }

    private ParticleOptions venomDrop() {
        return showsSecondSkin() ? VENOM_DROP_B : VENOM_DROP;
    }

    private void tickWhirl(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(ScorpionModule.RATTLE);
        }
        if (tick == WHIRL.windUp()) {
            playSound(ScorpionModule.STING);
            throwUpGround(level, 40, 1.6);
        }
        if (WHIRL.isActive(tick)) {
            strikeInFront(WHIRL, 360);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == SNIP) {
            holds = true;
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HELD, 1), this);
        } else if (attack == ERUPT) {
            // A wild one lifts players and beasts alike; those who resist being thrown stay down.
            Targets.lift(victim, THROWS_UP);
        } else if (attack == WHIRL) {
            toss(victim, victim.position().subtract(position()), 0.8);
            playSound(ScorpionModule.STINGS);
        } else if (attack == BURROW) {
            toss(victim, victim.position().subtract(position()), SPINES_THROW);
        } else {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON), this);
        }
    }

    /** What the damage goes by: the stinger goes through armour as if it had Breach on it. */
    @Override
    public ItemStack getWeaponItem() {
        if (!(level() instanceof ServerLevel level) || currentAttack() != STING && currentAttack() != TWIN_STING) {
            return super.getWeaponItem();
        }
        if (stinger == null) {
            stinger = new ItemStack(Items.IRON_SWORD);
            stinger.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BREACH),
                    isRare() ? RARE_BREACH : BREACH);
        }
        return stinger;
    }

    // Under the ground

    /** Whether all of it but the tail is under the ground. Works on both sides. */
    private boolean isBurrowed() {
        return shownAttack() == BURROW && attackTicks() >= BURROW.windUp() || shownAttack() == ERUPT && attackTicks() < ERUPT.windUp();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel && isAlive() && isInWater()) {
            flood();
        }
    }

    @Override
    public void onSplash(PotionContents potion) {
        super.onSplash(potion);
        flood();
    }

    /** Water runs into its hole, and it comes out gasping. */
    private void flood() {
        if (isBurrowed() && level() instanceof ServerLevel level && open(FLOODED)) {
            nextBurrowAt = level.getGameTime() + FLOODED + BURROW_PAUSE;
            setDeltaMovement(0, 0, 0);
            level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.4, getZ(), 60, 0.9, 0.2, 0.9, 0.2);
            throwUpGround(level, 60, 1);
            playSound(ScorpionModule.FLOODED);
        }
    }

    @Override
    protected float damageTaken(DamageSource source, float amount) {
        boolean isSheltered = isBurrowed() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        return super.damageTaken(source, amount) * (isSheltered ? BURROWED_TAKES : 1);
    }

    @Override
    public boolean isPushable() {
        return !isBurrowed() && super.isPushable();
    }

    private BlockParticleOption ground() {
        return new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn());
    }

    private void throwUpGround(ServerLevel level, int amount, double spread) {
        if (!getBlockStateOn().isAir()) {
            // Also with few particles: under the ground this is how one sees it coming.
            WarningParticles.send(level, ground(), getX(), getY() + 0.15, getZ(), amount, spread, 0.1, spread, 0.15);
        }
    }

    // Sounds

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (!isBurrowed()) {
            playSound(ScorpionModule.STEP, 0.5F, 1);
        }
    }
}
