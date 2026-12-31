package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.WingControl;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A magpie that dives at players, takes a gem or ingot and flies home with it from perch to perch.
 * In the base mod it guards a lair instead: it attacks on sight, and goes on fighting with the loot in its beak until somebody
 * takes that from it. A rare one, armed with blades from its hoard, dives three times in a row with a steel spur on each foot,
 * throws feathers and the blades of its wings three times, through the gaps between the first ones, and spins with wings and tail
 * spread.
 *
 * <p>What it stole is the item in its main hand. So the game itself saves it, and shows it to clients. It leaves the hand
 * in only two ways: into the nest, or onto the ground with {@link #dropLoot}, which every end of the bird goes through.
 */
public final class Goldwing extends BeastEntity {
    static final Attack SWOOP = new Attack("swoop", 20, 12, 30, 1, 13);
    static final Attack FEATHERS = new Attack("feathers", 16, 2, 20, 16, 10);
    static final Attack PECK = new Attack("peck", 12, 3, 10, 1.8F, 10);
    /** Three dives without a rest. */
    static final Attack REAP = new Attack("reap", 20, 64, 26, 1, 12);
    /** Three fans, the second through the gaps of the others. */
    static final Attack STORM = new Attack("storm", 18, 26, 22, 16, 9);
    /** Rare: round on the spot, with a blade on each wing. */
    static final Attack WHIRL = new Attack("whirl", 14, 10, 18, 2.6F, 13);
    /** Rare: it flies over its target and lets a row of blades fall, turns round and lays a second row across the first. */
    static final Attack BOMBS = new Attack("bombs", 20, 48, 24, 13, 10);

    /** What it likes to steal. */
    static final TagKey<Item> LOOT = TagKey.create(Registries.ITEM, Spellbeasts.id("goldwing_loot"));

    /** Blocks a tick, a little slower than a sprinting player. */
    private static final double FLIGHT_SPEED = 5.2 / 20;
    private static final int DIVE_TICKS = 7;
    private static final double FASTEST_DIVE = 1.6;
    private static final double CIRCLE = 6;
    /** Flies this high above its target if branches are in its way further up. */
    private static final double LOW = 3;
    private static final int CIRCLE_TICKS = 50;
    /** After this long without a free way it dives all the same. */
    private static final int DIVES_ANYWAY = 160;
    /** From higher above its target than this it comes down before anything else. */
    private static final double HIGHEST = 9;
    /** How long it tries to get to a place from where it can throw. */
    private static final int LANDS_WITHIN = 100;
    /** Without a nest it comes down this far from its target to throw feathers. */
    private static final double LANDS_AT = 8;
    /** From one dive of a {@link #REAP} to the next, and from one fan of a {@link #STORM} to the next. */
    private static final int REAP_EVERY = 26;
    /** Counted from the start of a dive: until then it flies up and away from its target. */
    private static final int REAP_CLIMBS = 15;
    private static final int STORM_EVERY = 12;
    private static final int TIMES = 3;
    private static final int BOMBS_INTERVAL = 300;
    /** From one row of blades to the next, and for how long it drops them. In the rest of the time it turns round. */
    private static final int ROW_EVERY = 26;
    private static final int ROW = 16;
    private static final double BOMBER_SPEED = 0.8;
    private static final double BOMBER_HEIGHT = 3.5;
    /** How long the gold on its feathers gleams before each throw. */
    private static final int GLEAMS = 9;
    /** Degrees between two of the five feathers: wide enough to stand between them from 5 blocks on. */
    private static final int FEATHER_SPREAD = 18;

    private static final int HIT_WHILE_STEALING = 40;
    private static final int HOOKED = 100;
    private static final int SHOT_DOWN = 30;
    private static final float HARD_SHOT = 8;

    private static final int NEST_RANGE = 24;
    private static final int GUARD_RANGE = 8;
    private static final int LONGEST_TRIP = 64;
    private static final int HOP = 13;
    private static final int HOP_WITHOUT_NEST = 20;
    private static final int PERCH_TICKS = 50;
    /** How long it leaves everyone's pockets alone after a theft. */
    private static final int NEXT_THEFT = 60 * 20;

    private final PathNavigation wings = navigation;
    private final PathNavigation legs;
    private final MoveControl<?> legControl = new MoveControl<>(this);

    private @Nullable BlockPos nest;
    private boolean lookedForNest;
    private long nextTheft;
    /** Whose things it took last. */
    private @Nullable UUID robbed;
    private @Nullable BlockPos lastGround;

    /** Ticks since the last attack, spent circling or standing guard. */
    private int waited;
    /** Whether it wants to throw feathers from its nest next, instead of diving. Takes turns. */
    private boolean feathersNext = true;
    /** Where it flies in a straight line, because it found no other way there. */
    private @Nullable Vec3 straightTo;
    /** Whether it holds its height without a place to go. */
    private boolean hovering;
    /** From the start of a swoop until it can't hurt any more. A hit in this time spoils it. */
    private boolean stealing;
    /** Where the attack goes, fixed when the aim locks. */
    private Vec3 aimedAt = Vec3.ZERO;
    private Vec3 dive = Vec3.ZERO;


    /** Client: how much it is flying, 0 to 1, now and a tick ago, so that wings open and fold smoothly. */
    private float flight;
    private float flightBefore;

    public Goldwing(EntityType<? extends Goldwing> type, Level level) {
        super(type, level);
        moveControl = new Wings();
        legs = new GroundPathNavigation(this, level);
        legs.setCanFloat(true);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level);
        flying.setCanFloat(true);
        return flying;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new CarryGoal());
        // Before the walk that all beasts take, so that a healthy bird is mostly seen on treetops.
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            protected @Nullable Vec3 getPosition() {
                // In a lair there are no treetops, only a way out through the roof.
                return canFly() && !guardsLair() ? somewhereToSit() : null;
            }
        });
    }

    // Whom it bothers

    /** Whether it lives in a lair or den and fights whoever comes in, instead of roaming about to steal. */
    private boolean guardsLair() {
        return extra().keepsToLair();
    }

    /** Outside of a lair it leaves everyone in peace who has nothing to steal, stays away from its nest and didn't hurt it. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return super.canAttack(target) && (isBorrowed() || guardsLair() || !(target instanceof Player player)
                || wantsToRob(player) || isNear(nest, player, GUARD_RANGE) || getLastHurtByMob() == player);
    }

    /**
     * Whether this player has something for it, and it is free to take it. A borrowed bird never steals: it isn't saved, so
     * the loot would be gone with it.
     */
    private boolean wantsToRob(Player player) {
        return !isBorrowed() && canFly() && loot().isEmpty() && level().getGameTime() >= nextTheft && !player.hasInfiniteMaterials()
                && !lootOf(player).isEmpty();
    }

    /** Every stack it could steal from: the whole inventory and the off hand, but nothing that is worn. */
    private static List<ItemStack> lootOf(Player player) {
        return Stream.concat(player.getInventory().getNonEquipmentItems().stream(), Stream.of(player.getOffhandItem()))
                .filter(stack -> stack.is(LOOT)).toList();
    }

    /** False if there is no such place. */
    private static boolean isNear(@Nullable BlockPos pos, Entity entity, double range) {
        return pos != null && pos.closerToCenterThan(entity.position(), range);
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return isHelper() || canFly() && hasLineOfSight(target) || super.canReach(target);
    }

    // Attacks

    /**
     * Whoever reaches it on the ground gets the beak, or the whirl of a rare one if they stay there. From its nest it throws
     * feathers, and from the air it dives once it has the room.
     */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (isHelper()) {
            return null;
        }
        boolean isNear = onGround() && distance < PECK.reach() + getBbWidth();
        if (!isNear && !hasLineOfSight(target)) {
            return null;
        }
        // With a broken wing it can still throw.
        boolean throwsNow = !canFly() || wantsToThrow(target);
        boolean canThrow = !isNear && throwsNow && onGround() && distance > 4 && distance < FEATHERS.reach() - 1;
        boolean canDive = !isNear && !throwsNow && waited >= CIRCLE_TICKS && distance < 13
                && (waited >= DIVES_ANYWAY || hasRoomToDive(position(), target));
        boolean canDoMore = lastAttack() != null;
        return choose()
                .add(isNear, PECK, 3)
                .add(isNear && canDoMore && isRare(), WHIRL, isCrowded() ? 8 : 3)
                .add(canThrow, FEATHERS, 3)
                .add(canThrow && canDoMore, STORM, 4)
                .add(canDive, SWOOP, 3)
                .add(canDive && canDoMore, REAP, 3)
                .add(canDive && canDoMore && isRare() && hasRested(BOMBS, BOMBS_INTERVAL), BOMBS, 6)
                .pick();
    }

    /** Whether its whole body fits through on a dive from there. Otherwise it would only bump into a branch, so it circles on. */
    private boolean hasRoomToDive(Vec3 from, LivingEntity target) {
        // Where they will be when it gets there, and it rises by half a block before.
        Vec3 to = ahead(target, SWOOP.windUp() + DIVE_TICKS).add(0, target.getBbHeight() * 0.5, 0);
        Vec3 start = from.add(0, 0.5, 0);
        Vec3 way = to.subtract(start);
        int steps = Mth.ceil(way.length() * 2);
        return IntStream.rangeClosed(0, steps)
                .allMatch(i -> level().noCollision(this, getDimensions(getPose()).makeBoundingBox(start.add(way.scale((double) i / steps)))));
    }

    /**
     * Whether it sits down now and throws, rather than circling: on its nest, or, if it guards a lair, anywhere on the ground.
     * Gives up when it gets no clear throw.
     */
    private boolean wantsToThrow(LivingEntity target) {
        return feathersNext && waited < LANDS_WITHIN && (guardsLair() || isNear(nest, target, FEATHERS.reach()));
    }

    /** A place on the ground on its own side of the target, at a good distance for throwing. */
    private Vec3 placeToThrowFrom(LivingEntity target) {
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(LANDS_AT);
        Vec3 eyes = target.getEyePosition();
        // Not behind a wall, and from there straight down.
        Vec3 over = clip(eyes, eyes.add(out)).subtract(out.normalize().scale(getBbWidth()));
        return clip(over, over.subtract(0, 6, 0));
    }

    /** Where a line between two points meets the first block, or its end. */
    private Vec3 clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        waited++;
        if (isHelper()) {
            return;
        }
        if (!canFly()) {
            super.moveInFight(target, distance);
            return;
        }
        boolean lands = wantsToThrow(target);
        hovering = !lands;
        if (tickCount % 10 == 0) {
            Vec3 place = !lands ? placeInTheAir(target) : nest == null ? placeToThrowFrom(target) : above(nest);
            // High up, a search for a way often finds none, and it would hang there for ever, out of reach of everybody.
            boolean isTooHigh = getY() > target.getY() + HIGHEST && hasLineOfSight(target);
            boolean hasWay = !isTooHigh && getNavigation().moveTo(place.x, place.y, place.z, nest == null || !lands ? 1.4 : 1);
            straightTo = hasWay ? null : place;
            if (!hasWay) {
                getNavigation().stop();
            }
        }
        if (straightTo != null) {
            getMoveControl().setWantedPosition(straightTo.x, straightTo.y, straightTo.z, 1.4);
        }
    }

    /** The next place on its circle round the target. Between walls the circle is smaller, and under branches it is lower. */
    private Vec3 placeInTheAir(LivingEntity target) {
        Vec3 out = position().subtract(target.position()).multiply(1, 0, 1).normalize().yRot(getId() % 2 == 0 ? 0.9F : -0.9F);
        double height = headroom(target);
        Vec3 high = onCircle(target, out, height);
        Vec3 low = onCircle(target, out, Math.min(height, LOW));
        return !hasRoomToDive(high, target) && hasRoomToDive(low, target) ? low : high;
    }

    private Vec3 onCircle(LivingEntity target, Vec3 out, double height) {
        Vec3 over = target.position().add(0, height, 0);
        Vec3 wall = clip(over, over.add(out.scale(CIRCLE + getBbWidth())));
        return wall.subtract(out.scale(getBbWidth()));
    }

    /** How high above the target it can fly: 6 blocks, or less under a roof. */
    private double headroom(LivingEntity target) {
        Vec3 eyes = target.getEyePosition();
        Vec3 up = clip(eyes, eyes.add(0, 6, 0));
        return Math.max(1.5, up.y - target.getY() - getBbHeight());
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (tick == 0) {
            waited = 0;
            feathersNext = attack != FEATHERS && attack != STORM;
            stealing = attack == SWOOP || attack == REAP;
        }
        if (tick == attack.windUp() - AIM_LOCK) {
            fixAim(attack);
        }
        if (attack == SWOOP) {
            swoop(level, attack, tick, SWOOP.windUp());
        } else if (attack == REAP) {
            reap(level, tick);
        } else if (attack == FEATHERS) {
            if (tick == attack.windUp()) {
                throwFeathers(level, attack, 0);
            }
        } else if (attack == STORM) {
            storm(level, tick);
        } else if (attack == BOMBS) {
            bomb(level, tick);
        } else if (attack == WHIRL) {
            if (tick == attack.windUp()) {
                playSound(GoldwingModule.BLADES, 1, 0.8F);
            }
            if (attack.isActive(tick)) {
                strikeInFront(attack, 360);
            }
        } else if (attack.isActive(tick)) {
            strikeInFront(attack, 80);
        }
    }

    /** From here on the attack goes to this place, wherever its target goes. */
    private void fixAim(Attack attack) {
        LivingEntity target = getTarget();
        aimedAt = target == null ? position().add(aim().scale(6)) : aimedPlace(attack, target).add(0, target.getBbHeight() * 0.5, 0);
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == SWOOP || attack == REAP ? AIM_LOCK + Math.max(DIVE_TICKS, distance / FASTEST_DIVE)
                : attack == BOMBS ? AIM_LOCK + distance / BOMBER_SPEED
                : attack == FEATHERS || attack == STORM ? AIM_LOCK + distance / GoldFeather.SPEED : 0;
    }

    /** Three dives. After each it climbs, turns round in the air and hangs there for a moment, as before the first. */
    private void reap(ServerLevel level, int tick) {
        int dives = Math.clamp((tick - REAP.windUp()) / REAP_EVERY, 0, TIMES - 1);
        int start = REAP.windUp() + dives * REAP_EVERY;
        int ticks = tick - start;
        if (dives == TIMES - 1 || ticks < DIVE_TICKS) {
            swoop(level, REAP, tick, start);
            return;
        }
        if (ticks == DIVE_TICKS) {
            // The next one can hit everybody again, and be spoiled like the first.
            nextStrike();
            stealing = true;
        }
        if (ticks < REAP_CLIMBS) {
            // On past its target, or it would hang right over it, where nobody can step aside.
            setDeltaMovement(dive.multiply(1, 0, 1).normalize().scale(0.4).add(0, 0.3, 0));
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.6));
        }
        if (ticks == REAP_CLIMBS) {
            glint(level);
        }
        if (ticks == REAP_EVERY - AIM_LOCK) {
            fixAim(REAP);
        } else if (ticks < REAP_EVERY - AIM_LOCK && getTarget() != null) {
            turnAim(getTarget().position(), 30);
        }
    }

    /** Straight on over the place where its target will be. The blades fall right under it, so one step to the side is enough. */
    private void bomb(ServerLevel level, int tick) {
        int since = tick - BOMBS.windUp();
        LivingEntity target = getTarget();
        if (since < 0 || since >= BOMBS.active()) {
            setDeltaMovement(getDeltaMovement().scale(0.7));
            if (tick == 8) {
                glint(level);
            }
            return;
        }
        int inRow = since % ROW_EVERY;
        if (inRow == 0) {
            dive = aimedAt.subtract(position()).multiply(1, 0, 1).normalize().scale(BOMBER_SPEED);
            playSound(GoldwingModule.WINGS, 1.5F, 0.8F);
        }
        if (inRow < ROW && !horizontalCollision) {
            double rise = Math.clamp(aimedAt.y + BOMBER_HEIGHT - getY(), -0.3, 0.3);
            setDeltaMovement(dive.add(0, clip(position(), position().add(0, 2.5, 0)).y - getY() < 2 ? Math.min(rise, 0) : rise, 0));
            level.addFreshEntity(new GoldFeather(level, this, BOMBS, position(), new Vec3(0, -1, 0), true));
            if (inRow % 4 == 0) {
                playSound(GoldwingModule.FEATHERS, 1, 0.8F + inRow * 0.02F);
            }
            return;
        }
        setDeltaMovement(getDeltaMovement().scale(0.6));
        if (target != null && inRow < ROW_EVERY - AIM_LOCK) {
            turnAim(target.position(), 30);
        } else if (inRow == ROW_EVERY - AIM_LOCK) {
            nextStrike();
            fixAim(BOMBS);
        }
    }

    private void glint(ServerLevel level) {
        playSound(GoldwingModule.GLINT, 1, 1);
        glitter(level, getEyePosition(), 10, 0.4);
    }

    /**
     * Hangs in the air, dives at the fixed point and robs the first player it touches, then pulls up.
     *
     * @param start the tick at which this dive begins
     */
    private void swoop(ServerLevel level, Attack attack, int tick, int start) {
        if (tick < start) {
            // Hangs in the air, rising a little, with a glint of gold just before it folds its wings.
            setDeltaMovement(getDeltaMovement().multiply(0.7, 0, 0.7).add(0, tick < 10 ? 0.05 : 0, 0));
            if (tick == 8) {
                glint(level);
            }
            return;
        }
        if (tick == start) {
            Vec3 way = aimedAt.subtract(position());
            dive = way.scale(Math.min(1.0 / DIVE_TICKS, FASTEST_DIVE / way.length()));
            playSound(GoldwingModule.WINGS, 1, 1.4F);
        }
        if (stealing && tick < start + DIVE_TICKS && !horizontalCollision) {
            setDeltaMovement(dive);
        } else {
            // Pulls up, and has lost its speed 20 ticks later, about 3 blocks higher.
            double left = Math.max(0, 1 - (tick - start - DIVE_TICKS) / 20.0);
            setDeltaMovement(aim().scale(0.3 * left).add(0, 0.3 * left, 0));
        }
        if (stealing) {
            // It dives past everyone else, or a cow beside you would keep your things safe.
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4),
                    one -> one instanceof Player || one == getTarget())) {
                if (strike(victim, attack)) {
                    stealing = false;
                    if (victim instanceof ServerPlayer player && player.isAlive() && wantsToRob(player)) {
                        rob(player);
                    }
                    break;
                }
            }
        }
        if (tick >= start + SWOOP.active()) {
            stealing = false;
        }
    }

    /** Takes one gem or ingot, two of the same from level III, out of the inventory and into its beak. */
    private void rob(ServerPlayer player) {
        List<ItemStack> wanted = lootOf(player);
        ItemStack loot = wanted.get(random.nextInt(wanted.size())).split(beastLevel() < 3 ? 1 : 2);
        player.sendOverlayMessage(Component.translatable("spellbeasts.goldwing.stole", loot.getHoverName()));
        setItemSlot(EquipmentSlot.MAINHAND, loot);
        robbed = player.getUUID();
        playSound(GoldwingModule.STEAL, 1, 1);
    }

    /** Three fans. The second flies through the gaps of the first, so whoever has found one has to step back again. */
    private void storm(ServerLevel level, int tick) {
        int ticks = tick - STORM.windUp();
        if (ticks >= 0 && ticks < TIMES * STORM_EVERY && ticks % STORM_EVERY == 0) {
            nextStrike();
            throwFeathers(level, STORM, ticks == STORM_EVERY ? FEATHER_SPREAD / 2.0 : 0);
        }
    }

    /**
     * Five feathers in a fan. In a {@link #STORM} of a rare one the two beside the middle are blades, one out of each wing. The middle one
     * goes where the aim was fixed, so it hits whoever stands still.
     *
     * @param turned how far the whole fan is turned to the side, in degrees
     */
    private void throwFeathers(ServerLevel level, Attack attack, double turned) {
        Vec3 from = getEyePosition();
        Vec3 ahead = aimedAt.subtract(from).normalize();
        Vec3 side = ahead.cross(new Vec3(0, 1, 0)).normalize();
        for (int i = -2; i <= 2; i++) {
            double angle = Math.toRadians(i * FEATHER_SPREAD + turned);
            Vec3 way = ahead.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
            level.addFreshEntity(new GoldFeather(level, this, attack, from, way, attack == STORM && isRare() && Math.abs(i) == 1));
        }
        playSound(GoldwingModule.FEATHERS, 1, 1);
    }

    /** Called by a feather that has hit someone. */
    void featherHit(GoldFeather feather, Attack attack, LivingEntity victim) {
        strike(victim, attack, damageSources().mobProjectile(feather, this));
    }

    // Its trick, and what else brings it down

    @Override
    public void onReeled(ServerPlayer player) {
        super.onReeled(player);
        // Also while it can't be opened again yet: the hook always tears the loot out of its beak.
        dropLoot();
        open(HOOKED);
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (stealing) {
            spoilTheft();
        }
    }

    /** It takes nothing, also if it can't be opened again yet. */
    private void spoilTheft() {
        stealing = false;
        openByChance(HIT_WHILE_STEALING);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean spoiled = stealing;
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && !isHelper() && source.getEntity() instanceof Player) {
            if (spoiled) {
                spoilTheft();
            } else if (source.getDirectEntity() instanceof AbstractArrow && before - getHealth() >= HARD_SHOT) {
                // The health it lost counts, because powers add their damage only inside of super.
                openByChance(SHOT_DOWN);
            }
        }
        return hurt;
    }

    /** Falls out of the air, and can't hold on to anything. */
    @Override
    public boolean open(int ticks) {
        boolean opened = super.open(ticks);
        if (opened) {
            stealing = false;
            setNoGravity(false);
            dropLoot();
        }
        return opened;
    }

    // What it carries

    /** What it stole and still has, or nothing. */
    private ItemStack loot() {
        return getMainHandItem();
    }

    /** Empties the beak. Whoever calls this has to put the loot somewhere. From here on it waits before it steals again. */
    private ItemStack takeLoot() {
        ItemStack loot = loot();
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        nextTheft = level().getGameTime() + NEXT_THEFT;
        return loot;
    }

    /** Lets the loot fall where it is. Does nothing if it carries none, so call it whenever it might be needed. */
    private void dropLoot() {
        if (loot().isEmpty() || isHelper() || !(level() instanceof ServerLevel level)) {
            return;
        }
        layDown(level, isOverVoid(level, position()) ? safePlace(level) : position(), takeLoot());
    }

    /** Where the loot goes from the void: to the player it belongs to, or else to the last ground the bird stood on. */
    private Vec3 safePlace(ServerLevel level) {
        Player victim = robbed == null ? null : level.getPlayerByUUID(robbed);
        if (victim != null && !isOverVoid(level, victim.position())) {
            return victim.position();
        }
        return Vec3.atBottomCenterOf(lastGround == null ? appearedAt() : lastGround);
    }

    /** Whether something that falls here falls out of the world. */
    private static boolean isOverVoid(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        while (pos.getY() >= level.getMinY()) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
            pos.move(Direction.DOWN);
        }
        return true;
    }

    /** Puts a player's belongings on the ground so that neither lava, fire, explosions, the void nor time destroy them. */
    static void layDown(ServerLevel level, Vec3 at, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, at.x, at.y + 0.25, at.z, stack);
        if (isOverVoid(level, at)) {
            // Better hanging in the air than gone.
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
        }
        item.setPermanentlyInvulnerable(true);
        item.setUnlimitedLifetime();
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    /** What doesn't fit falls beside the nest. */
    private void putInNest(ServerLevel level, GoldwingNestEntity home) {
        ItemStack left = HopperBlockEntity.addItem(null, home, takeLoot(), null);
        if (!left.isEmpty()) {
            layDown(level, above(home.getBlockPos()), left);
        }
        playSound(GoldwingModule.NEST, 1, 1);
    }

    @Override
    public void die(DamageSource source) {
        // Before the usual drops, which treat things in the hand as equipment and may destroy them.
        dropLoot();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        // Leaving without dying: Peaceful, a command, the void. Unloading is no such reason; then the loot is saved.
        if (reason.shouldDestroy()) {
            dropLoot();
        }
        super.remove(reason);
    }

    @Override
    public boolean requiresCustomPersistence() {
        return !loot().isEmpty() || super.requiresCustomPersistence();
    }

    // Flying

    /** At a quarter of its health a wing breaks. */
    private boolean canFly() {
        return isHelper() || !isWeak();
    }

    @Override
    public void aiStep() {
        if (level() instanceof ServerLevel level && isAlive()) {
            // A bird that guards a lair needs no other home.
            if (!lookedForNest && !isBorrowed() && !guardsLair()) {
                lookedForNest = true;
                nest = findOrBuildNest(level);
            }
            useWingsOrLegs();
            if (onGround()) {
                lastGround = blockPosition();
            } else if (!isOpen()) {
                if (tickCount % 12 == 0) {
                    playSound(GoldwingModule.WINGS, 0.4F, 1);
                }
                if (!loot().isEmpty() && tickCount % 4 == 0) {
                    glitter(level, position(), 1, 0.1);
                }
            }
        } else if (level().isClientSide()) {
            flightBefore = flight;
            flight = Math.clamp(flight + (onGround() ? -0.2F : 0.2F), 0, 1);
        }
        super.aiStep();
        if (!onGround() && !isOpen() && canFly() && getDeltaMovement().y < 0 && !isNoGravity()) {
            // Glides down to land.
            setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
        }
    }

    /** Changes the way it moves when a wing breaks or has healed. */
    private void useWingsOrLegs() {
        boolean fly = canFly();
        if (fly == (navigation == wings)) {
            return;
        }
        navigation.stop();
        navigation = fly ? wings : legs;
        moveControl = fly ? new Wings() : legControl;
        if (!fly) {
            // A wing breaks, also in the middle of a dive.
            stealing = false;
            stopAttack();
            setNoGravity(false);
            dropLoot();
        }
    }

    @Override
    protected boolean omnidirectionalAirMover() {
        return isNoGravity();
    }

    /** It has wings, also when it falls out of the sky. */
    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
    }

    /** Client: how much it is flying in this frame, 0 to 1. */
    public float flight(float partialTicks) {
        return flightBefore + (flight - flightBefore) * partialTicks;
    }

    /** Whether it holds feathers ready to throw in this moment. Works on both sides. */
    public boolean isAboutToThrow() {
        Attack attack = shownAttack();
        if (attack != FEATHERS && attack != STORM) {
            return false;
        }
        int untilLast = attack.windUp() + (attack == STORM ? (TIMES - 1) * STORM_EVERY : 0) - attackTicks();
        return untilLast >= 0 && untilLast % STORM_EVERY < GLEAMS;
    }

    /** The game's own control is far too slow for a chase. */
    private final class Wings extends WingControl<Goldwing> {
        private Wings() {
            super(Goldwing.this, FLIGHT_SPEED, 20);
        }

        @Override
        public void tick() {
            mob.setNoGravity(operation == Operation.MOVE_TO || currentAttack() == SWOOP || currentAttack() == REAP || currentAttack() == BOMBS || hovering && getTarget() != null);
            super.tick();
        }
    }

    // Nest and perches

    /** The place in the air above the nest, from where it sinks into the bowl. Paths can't end inside a block. */
    private static Vec3 above(BlockPos nest) {
        return Vec3.atBottomCenterOf(nest.above());
    }

    /**
     * A nest that is there already, so that they don't pile up, or a new one on natural leaves, or null. Looks once at the top
     * of each column around.
     */
    private @Nullable BlockPos findOrBuildNest(ServerLevel level) {
        BlockPos best = null;
        int candidates = 0;
        for (BlockPos column : BlockPos.betweenClosed(appearedAt().offset(-NEST_RANGE, 0, -NEST_RANGE), appearedAt().offset(NEST_RANGE, 0, NEST_RANGE))) {
            if (!level.hasChunkAt(column)) {
                continue;
            }
            BlockPos above = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            if (!above.closerThan(appearedAt(), NEST_RANGE)) {
                continue;
            }
            // For the heightmap the top is what a nest lies on, so the nest itself is one higher.
            if (level.getBlockState(above).is(GoldwingModule.NEST_BLOCK)) {
                return above;
            }
            BlockState top = level.getBlockState(above.below());
            boolean natural = top.is(BlockTags.LEAVES) && !top.getValueOrElse(LeavesBlock.PERSISTENT, true);
            // Every place gets the same chance.
            if (natural && level.getBlockState(above).canBeReplaced() && random.nextInt(++candidates) == 0) {
                best = above;
            }
        }
        if (best == null || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return null;
        }
        level.setBlockAndUpdate(best, GoldwingModule.NEST_BLOCK.defaultBlockState());
        if (level.getBlockEntity(best) instanceof GoldwingNestEntity home) {
            home.setLootTable(GoldwingNestEntity.FIRST_CONTENTS, random.nextLong());
        }
        return best;
    }

    /** Its nest's contents, or null if it has none any more, or the way is too far. */
    private @Nullable GoldwingNestEntity home(ServerLevel level) {
        return nest != null && nest.closerThan(blockPosition(), LONGEST_TRIP) && level.isLoaded(nest)
                && level.getBlockEntity(nest) instanceof GoldwingNestEntity home ? home : null;
    }

    /** Where it goes when nothing is happening: never far from its nest, or from the place where it appeared. */
    private @Nullable Vec3 somewhereToSit() {
        Vec3 middle = Vec3.atCenterOf(nest == null ? appearedAt() : nest);
        return findPerch(middle.subtract(position()).multiply(1, 0, 1).add(random.nextGaussian() * 8, 0, random.nextGaussian() * 8), HOP);
    }

    /**
     * A treetop or piece of ground to land on, roughly in this direction. Prefers low branches, which a player on foot can
     * see and reach with a hook. Null if there is none in the part of the world that is moving.
     */
    private @Nullable Vec3 findPerch(Vec3 way, double distance) {
        ServerLevel level = (ServerLevel) level();
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < 12; i++) {
            Vec3 to = position().add(way.normalize().yRot((random.nextFloat() - 0.5F) * 1.4F).scale(distance * (0.7 + 0.3 * random.nextFloat())));
            BlockPos column = BlockPos.containing(to);
            if (!level.isPositionEntityTicking(column)) {
                continue;
            }
            BlockPos above = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
            if (above.getY() <= level.getMinY() || !level.getFluidState(above.below()).isEmpty()) {
                continue;
            }
            int height = above.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, above.getX(), above.getZ());
            double score = Math.abs(height - 4) + Math.abs(above.getY() - getY()) * 0.5;
            if (score < bestScore) {
                bestScore = score;
                best = Vec3.atBottomCenterOf(above);
            }
        }
        return best;
    }

    /** Brings the loot home in short hops, with a rest on each perch, so that a player on foot can follow. */
    private final class CarryGoal extends Goal {
        private @Nullable Vec3 stop;
        private boolean lastStop;
        private int rest;
        private int flying;
        private int failures;

        private CarryGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            // In a lair it has nowhere to bring it, and fights on.
            return !guardsLair() && !isHelper() && !loot().isEmpty() && canFly() && currentAttack() == null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            hovering = false;
            stop = null;
            rest = 0;
            failures = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            ServerLevel level = (ServerLevel) level();
            if (rest > 0) {
                rest--;
                Player follower = level.getNearestPlayer(Goldwing.this, 32);
                if (follower != null) {
                    getLookControl().setLookAt(follower, 30, 30);
                }
            } else if (stop == null) {
                takeOff(level);
            } else if (position().closerThan(stop, 1) || getNavigation().isDone() && position().closerThan(stop, 2.5)) {
                // The game's paths may end a good block away from where they lead, and that is close enough.
                land(level);
            } else if (++flying > 200 || flying > 10 && getNavigation().isDone()) {
                fail();
            }
        }

        /** Chooses the next perch, or the nest if that is close enough. */
        private void takeOff(ServerLevel level) {
            GoldwingNestEntity home = home(level);
            if (home == null) {
                // Nowhere to bring it: one flight away from the player, and that's it.
                Player follower = level.getNearestPlayer(Goldwing.this, 32);
                // Not where it looks, because looking up or down would shorten the flight.
                Vec3 way = follower == null ? Vec3.directionFromRotation(0, getYRot()) : position().subtract(follower.position()).multiply(1, 0, 1);
                stop = findPerch(way, HOP_WITHOUT_NEST);
                lastStop = true;
            } else {
                Vec3 way = above(home.getBlockPos()).subtract(position());
                lastStop = way.horizontalDistance() < HOP + 3;
                stop = lastStop ? above(home.getBlockPos()) : findPerch(way.multiply(1, 0, 1), HOP);
            }
            flying = 0;
            if (stop == null || !getNavigation().moveTo(stop.x, stop.y, stop.z, 1)) {
                fail();
            }
        }

        /** Rests on the perch. On the last one it lets go of the loot, into the nest if it still has one. */
        private void land(ServerLevel level) {
            getNavigation().stop();
            stop = null;
            failures = 0;
            rest = PERCH_TICKS;
            // The rattle tells a follower where it sits.
            playAmbientSound();
            if (lastStop) {
                GoldwingNestEntity home = home(level);
                if (home == null) {
                    dropLoot();
                } else {
                    putInNest(level, home);
                }
            }
        }

        /** Tries another perch. After three it gives up: better on the ground here than with a bird that is stuck. */
        private void fail() {
            stop = null;
            if (++failures >= 3) {
                dropLoot();
            }
        }
    }

    // Helping from a book

    // Saving. The loot is saved as an item in the hand.

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Nest", BlockPos.CODEC, nest);
        output.putBoolean("LookedForNest", lookedForNest);
        output.putLong("NextTheft", nextTheft);
        output.storeNullable("Robbed", UUIDUtil.CODEC, robbed);
        output.storeNullable("LastGround", BlockPos.CODEC, lastGround);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        nest = input.read("Nest", BlockPos.CODEC).orElse(null);
        lookedForNest = input.getBooleanOr("LookedForNest", false);
        nextTheft = input.getLongOr("NextTheft", 0);
        robbed = input.read("Robbed", UUIDUtil.CODEC).orElse(null);
        lastGround = input.read("LastGround", BlockPos.CODEC).orElse(null);
    }

    /** Golden dust, the sign of everything this bird does. */
    static void glitter(ServerLevel level, Vec3 at, int count, double spread) {
        level.sendParticles(new DustParticleOptions(GoldwingModule.GOLD, 1), at.x, at.y, at.z, count, spread, spread, spread, 0);
    }
}
