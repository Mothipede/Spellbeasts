package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.mendingstag.MendingHind;
import dev.spellbeasts.beast.rimehare.RimePlate;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.switchtail.SwitchtailModule;
import dev.spellbeasts.beast.switchtail.TailRing;
import dev.spellbeasts.binder.KeyTrap;
import dev.spellbeasts.binder.Keymaster;
import dev.spellbeasts.binder.Scribe;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lets one kind of beast or Binder fight a player who never stands still, and counts how often each of its attacks hits: first
 * someone who only runs about, in the three ways of {@link Runner.Way}, and then someone who circles it but heeds its
 * warnings. The beast decides everything itself, so an attack that it hardly ever finds a use for counts less often.
 */
final class HitRates {
    /** 44 x 14 x 44 blocks of air. */
    static final String GROUND = "spellbeasts_test:running_ground";
    /** For the {@link GameTestHelper}: more than all ways of moving take together. */
    static final int AT_MOST = 15000;
    private static final int SIZE = 44;
    private static final Vec3 MIDDLE = new Vec3(22, 4, 22);
    private static final double RADIUS = 19;
    private static final int TRIES = 12;
    /** One way of moving ends after this many ticks, even if a rare attack hasn't had all its tries. */
    private static final int TICKS = 3000;
    /** With fewer tries than this at someone who heeds the warnings, that way goes on for as long again. Chance can keep a beast away. */
    private static final int TOO_FEW = 6;
    /** Of the stag's hinds. Its duel only begins without them. */
    private static final int HINDS_LEAVE = 1200;
    /** After the three careless ways comes the one who heeds the warnings. */
    private static final int HEEDS = Runner.Way.values().length;
    /** What that player sees is this many ticks old: a quarter of a second to react, and two ticks for the connection. */
    private static final int LATE = 7;

    /** Throws something in an arc to where one will be. */
    private static final String THROWN = "stone";
    /** Fall from above or come out of the ground, and show each place on it, see {@link #withRings}. */
    private static final Set<String> MARKED = Set.of("bones", "fangs");
    /** Throws three things in a row across one's view, so to stop is no answer. */
    private static final String THROWN_ACROSS = "three";
    /** Three runs at its target, so nearly everybody who never looks gets caught by one of them. */
    private static final String RUNS_THREE_TIMES = "gnaw";

    /** Short blows that come along with their target, or sweep wide or all round: nobody gets past those, but they end soon. */
    static final Set<String> BACK_OFF = Set.of("slap", "shove", "gulp", "arm_lash", "chain_sweep", "sweep", "whirl", "burn");
    /** So near to the middle of a Scribe's ink one turns round. It is 2.5 blocks wide to each side. */
    private static final double NEAR_INK = 4;
    /** From this near to the middle of a Switchtail's ring one goes straight out of it, and this near one doesn't run towards it. */
    private static final double IN_RING = 1.9;
    private static final double NEAR_RING = 3.5;
    /** Degrees between two of the Keymaster's keys. */
    private static final double KEY_ANGLE = 16;
    /** The same for the Rattlequill's quills. Those of its second fan fly through the gaps of the first. */
    private static final double QUILL_ANGLE = 20;
    private static final String VOLLEY = "volley";

    /** The Rimehare leaps when its ice has missed. The two are one try, or each track would count twice. */
    private static final String FOLLOW_UP = "leap";
    /** What a beast does once its leap has brought it onto a back. That is no try of its own. */
    private static final Set<String> HOLDS = Set.of("cling", "drink");

    /** How often an attack began, and how often it hurt the player. */
    static final class Count {
        int tries;
        int hits;

        void add(Count other) {
            tries += other.tries;
            hits += other.hits;
        }

        /** One hit either way doesn't count, because with so few tries it is no more than chance. */
        boolean isAtLeast(double share) {
            return hits > 0 && hits + 1 >= share * tries;
        }

        boolean isAtMost(double share) {
            return hits - 1 <= share * tries;
        }

        @Override
        public String toString() {
            return hits + "/" + tries;
        }
    }

    /** What one beast is doing. */
    private static final class Doing {
        private Attack attack;
        private boolean wasWindingUp;
        private boolean hasHit;
        /** What a player saw of it in the last ticks, oldest first. */
        private final Deque<Seen> seen = new ArrayDeque<>();
    }

    /** One moment as a player sees it. */
    private record Seen(@Nullable Attack attack, int ticks, boolean isWindingUp, Vec3 at, Vec3 facing) {
    }

    private final GameTestHelper helper;
    private final EntityType<? extends Fighter> type;
    /** For each attack one count for each way of moving, and the last one for {@link #HEEDS}. */
    private final Map<String, List<Count>> counts = new LinkedHashMap<>();
    private final Map<Fighter, Doing> doing = new HashMap<>();
    private final Set<Attack> harmful = new HashSet<>();
    private ServerPlayer player;
    private Runner runner;
    private boolean isRare;
    private int way;
    private Function<Fighter, Collection<Vec3>> rings = beast -> List.of();
    private double ringRadius;
    /** How many ticks each ring on the ground has shown. */
    private final Map<Vec3, Integer> shownFor = new HashMap<>();
    /** Whether the player who heeds the warnings has stopped because of a throw. */
    private boolean stands;
    /** Where the last ink was poured out, and the ticks between which the player who heeds the warnings sees it. */
    private Vec3 ink = Vec3.ZERO;
    private int inkShows;
    private int inkDries;
    private int ticks;

    HitRates(GameTestHelper helper, BeastType<?> type) {
        // It isn't a rare one, so it would never come to the attacks of those.
        this(helper, type.entity(), type.attacks().stream().filter(attack -> !type.rareAttacks().contains(attack)).toList());
    }

    /** Takes a rare one, with all its attacks. */
    static HitRates ofRare(GameTestHelper helper, BeastType<?> type) {
        HitRates rates = new HitRates(helper, type.entity(), type.attacks());
        rates.isRare = true;
        return rates;
    }

    HitRates(GameTestHelper helper, EntityType<? extends Fighter> type, List<Attack> attacks) {
        this.helper = helper;
        this.type = type;
        attacks.stream().filter(attack -> attack.damage() > 0 && !HOLDS.contains(attack.name())).forEach(harmful::add);
        for (Attack attack : attacks) {
            if (harmful.contains(attack)) {
                counts.put(attack.name(), Stream.generate(Count::new).limit(HEEDS + 1).toList());
            }
        }
        // Three deep, because a Quarrymole needs something to dig in.
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 3, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    /** Hangs treetops over the ground, natural ones, as places to sit and to build a nest. */
    HitRates withTrees() {
        for (int x = 4; x < SIZE - 2; x += 6) {
            for (int z = 4; z < SIZE - 2; z += 6) {
                helper.setBlock(x, 9, z, Blocks.OAK_LOG);
                BlockPos.betweenClosed(x - 1, 9, z - 1, x + 1, 9, z + 1).forEach(pos -> {
                    if (!helper.getBlockState(pos).is(Blocks.OAK_LOG)) {
                        helper.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState());
                    }
                });
            }
        }
        return this;
    }

    /** Measures all ways of moving one after the other, writes the numbers into the log and then calls this. */
    void measure(Runnable afterwards) {
        begin();
        helper.onEachTick(() -> {
            if (way > HEEDS) {
                return;
            }
            tick();
            if (++ticks >= (isTooEarly() ? 2 * TICKS : TICKS) || counts.values().stream().allMatch(row -> row.get(way).tries >= TRIES)) {
                end();
                if (++way <= HEEDS) {
                    begin();
                } else {
                    counts.forEach((attack, row) -> Spellbeasts.LOGGER.info("RATE {} {} {}", BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(), attack, row));
                    afterwards.run();
                    helper.succeed();
                }
            }
        });
    }

    private boolean isTooEarly() {
        return way == HEEDS && counts.values().stream().mapToInt(row -> row.get(way).tries).sum() < TOO_FEW;
    }

    /** Fails unless these attacks together hit someone careless now and then, over all three ways of moving. */
    void assertHitsCareless(String... attacks) {
        Count careless = new Count();
        for (String attack : attacks) {
            counts.get(attack).subList(0, HEEDS).forEach(careless::add);
        }
        // Much wider than the 30 to 60 % we want, because a few dozen tries still vary. Too many hits on somebody who never
        // looks are no harm, as long as somebody who does gets away. Only an attack that can't miss would be dull.
        double most = List.of(attacks).contains(RUNS_THREE_TIMES) ? 0.98 : 0.9;
        helper.assertTrue(careless.isAtLeast(0.2) && careless.isAtMost(most),
                String.join(", ", attacks) + " hit someone careless " + careless);
    }

    /** Also fails if they hit someone who heeds the warnings more than hardly ever, or never tried to. */
    void assertFair(String... attacks) {
        assertHitsCareless(attacks);
        Count heedful = new Count();
        for (String attack : attacks) {
            heedful.add(counts.get(attack).get(HEEDS));
        }
        helper.assertTrue(heedful.tries >= 4 && heedful.isAtMost(0.2),
                String.join(", ", attacks) + " hit someone who heeds the warnings " + heedful);
    }

    private void begin() {
        ticks = 0;
        stands = false;
        inkDries = 0;
        player = Fixtures.player(helper, MIDDLE);
        // Some blows would kill a player without armour, and one who has died once is hardly ever hit again.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(player.getMaxHealth());
        // For the Goldwing.
        player.getInventory().setItem(20, new ItemStack(Items.GOLD_INGOT, 64));
        runner = new Runner(player, way == HEEDS ? Runner.Way.CIRCLES : Runner.Way.values()[way], helper.absoluteVec(MIDDLE), RADIUS);
        spawn();
    }

    private void end() {
        beasts().forEach(Entity::discard);
        hinds().forEach(Entity::discard);
        doing.clear();
        Fixtures.leave(player);
    }

    /** As with a command, so that a pack brings the others. */
    private void spawn() {
        ServerLevel level = helper.getLevel();
        Fighter beast = type.create(level, EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(MIDDLE.add(8, 0, 0));
        beast.snapTo(at.x, at.y, at.z, 90, 0);
        beast.setBeastLevel(3);
        beast.finalizeSpawn(level, level.getCurrentDifficultyAt(beast.blockPosition()), EntitySpawnReason.COMMAND, null);
        if (isRare) {
            ((BeastEntity) beast).setRare(true);
        }
        level.addFreshEntity(beast);
        beast.setTarget(player);
    }

    private List<Fighter> beasts() {
        return helper.getLevel().getEntitiesOfClass(Fighter.class, reach(), beast -> beast.getType() == type);
    }

    private List<MendingHind> hinds() {
        return helper.getLevel().getEntitiesOfClass(MendingHind.class, reach());
    }

    /** Also a little beside the ground, and as high up as a Leadtoad leaps. */
    private AABB reach() {
        return helper.getBounds().inflate(4, 30, 4);
    }

    private void tick() {
        List<Fighter> beasts = beasts();
        if (beasts.isEmpty()) {
            spawn();
            return;
        }
        for (Fighter beast : beasts) {
            if (!beast.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
                // It has what it wanted and would leave the player alone for a minute.
                beast.discard();
                return;
            }
            if (beast.getTarget() != player) {
                beast.setTarget(player);
            }
            watch(beast);
        }
        if (ticks == HINDS_LEAVE) {
            hinds().forEach(Entity::discard);
        }
        if (player.getHealth() < player.getMaxHealth()) {
            countHit(player.getLastDamageSource().getEntity());
        }
        player.damageCooldownTime = 0;
        // The burning after a hit is no second hit.
        player.clearFire();
        player.removeAllEffects();
        // Last, because the Omen Cat's curse takes hearts away, and that is no hit either.
        player.setHealth(player.getMaxHealth());
        player.doTick();
        Fighter nearest = nearest(beasts);
        // First all of them, because each call also notes what the player sees of that beast.
        Vec3 answer = way == HEEDS ? beasts.stream().map(this::answerTo).toList().stream().filter(Objects::nonNull).findFirst().orElse(null) : null;
        if (way == HEEDS) {
            beasts.forEach(this::turnFromInk);
            Vec3 out = outOfRing();
            Vec3 mark = outOfMarks(beasts);
            answer = mark != null ? mark : out != null ? out : answer;
            if (answer != null && seesInkAt(answer)) {
                // The other side is as good, and dry.
                answer = player.position().scale(2).subtract(answer);
            }
        }
        if (answer == null) {
            runner.tick(nearest);
        } else {
            runner.walkTo(answer);
        }
    }

    /**
     * Where to go from an attack that this beast has begun, or null if the player hasn't noticed one yet. Nearly always the
     * answer is the same: out of the line it faces, to the side one is on. From something in the air just away from under it, and
     * from some blows straight back.
     * Things that are thrown fly to where one will be, so at each throw one stops, or runs on if one stood. If three of them
     * lie in a row, one goes back from them once they fly. Between keys there is room. The Scribe's
     * ink has its own answer, {@link #turnFromInk}.
     */
    private @Nullable Vec3 answerTo(Fighter beast) {
        Deque<Seen> seen = doing.get(beast).seen;
        seen.addLast(new Seen(beast.currentAttack(), Poses.attackTicks(beast), beast.isWindingUp(), beast.position(),
                Vec3.directionFromRotation(0, beast.yBodyRot)));
        if (seen.size() <= LATE) {
            return null;
        }
        Seen then = seen.removeFirst();
        if (then.attack == null || !harmful.contains(then.attack)) {
            return null;
        }
        if (then.attack == Scribe.BLOT || type == SwitchtailModule.TYPE.entity() && then.attack.name().equals("snare")) {
            // What it leaves on the ground tells where to go, not the way it faces.
            return null;
        }
        if (then.attack == Keymaster.SHUT) {
            return outOfTheRing();
        }
        if (type == RimehareModule.TYPE.entity() && then.attack.name().equals("track")) {
            return offTheIce();
        }
        if (then.attack.name().equals(THROWN)) {
            if (then.isWindingUp && !seen.getFirst().isWindingUp) {
                stands = !stands;
            }
            return stands ? player.position() : null;
        }
        if (MARKED.contains(then.attack.name())) {
            // Only what shows on the ground tells where to go.
            return null;
        }
        boolean isAcross = then.attack.name().equals(THROWN_ACROSS);
        if (isAcross && then.isWindingUp) {
            return null;
        }
        Vec3 from = player.position().subtract(then.at);
        Vec3 left = then.facing.yRot(Mth.HALF_PI);
        if (then.attack == Keymaster.KEY_FAN) {
            return between(then.at, then.facing, from, KEY_ANGLE, 0.5);
        }
        if (then.attack.name().equals(VOLLEY)) {
            // It shoots backwards. Once the first fan flies, the next gap is where a quill was.
            return between(then.at, then.facing.reverse(), from, QUILL_ANGLE, then.isWindingUp ? 0.5 : 0);
        }
        boolean isAbove = from.y < -2 && from.horizontalDistance() < 6;
        Vec3 way = isAbove || isAcross || BACK_OFF.contains(then.attack.name()) ? from.multiply(1, 0, 1) : left.scale(from.dot(left) >= 0 ? 1 : -1);
        return player.position().add(way.normalize().scale(3));
    }

    /** The shortest way out of a ring of keys, once the player has noticed one around them. */
    private @Nullable Vec3 outOfTheRing() {
        return helper.getLevel().getEntitiesOfClass(KeyTrap.class, reach(), ring -> ring.tickCount > LATE && ring.distanceTo(player) < KeyTrap.RADIUS + 0.5)
                .stream().findFirst().map(ring -> {
                    Vec3 out = player.position().subtract(ring.position()).multiply(1, 0, 1);
                    // From its very middle any way is as short.
                    return ring.position().add((out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(KeyTrap.RADIUS + 3));
                }).orElse(null);
    }

    /** Away from the middle of the ice that lies round the player. */
    private @Nullable Vec3 offTheIce() {
        List<RimePlate> ice = helper.getLevel().getEntitiesOfClass(RimePlate.class, player.getBoundingBox().inflate(3), plate -> !plate.isShattered());
        Vec3 middle = ice.stream().map(Entity::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / Math.max(1, ice.size()));
        Vec3 out = player.position().subtract(middle).multiply(1, 0, 1);
        return ice.isEmpty() ? null : middle.add((out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(5));
    }

    /** Ink is poured out where one is running to, and lies there for a while. Whoever sees it turns round instead of running into it. */
    private void turnFromInk(Fighter beast) {
        Vec3 running = player.getKnownMovement().multiply(1, 0, 1);
        if (beast.currentAttack() == Scribe.BLOT && Poses.attackTicks(beast) == Scribe.BLOT.windUp() - Scribe.BLOT_SPREADS) {
            ink = player.position().add(running.scale(Scribe.BLOT_SPREADS));
            inkShows = ticks + LATE;
            inkDries = ticks + Scribe.BLOT_SPREADS + Scribe.BLOT.active();
        }
        if (seesInkAt(player.position()) && ink.subtract(player.position()).dot(running) > 0) {
            runner.turnRound();
        }
    }

    /** Where to go from a Switchtail's ring that the player is in, or null. Before one that lies ahead the player turns round. */
    private @Nullable Vec3 outOfRing() {
        for (TailRing ring : helper.getLevel().getEntitiesOfClass(TailRing.class, player.getBoundingBox().inflate(NEAR_RING, 1, NEAR_RING))) {
            Vec3 from = player.position().subtract(ring.position()).multiply(1, 0, 1);
            if (ring.tickCount < LATE || ring.isSnapped()) {
                continue;
            }
            if (from.length() < IN_RING) {
                return player.position().add(from.normalize().scale(3));
            }
            if (from.length() < NEAR_RING && from.dot(player.getKnownMovement()) < 0) {
                runner.turnRound();
            }
        }
        return null;
    }

    /**
     * Rings that a beast draws on the ground where something is about to land. Whoever heeds the warnings walks out of one
     * around them and doesn't walk into one ahead.
     *
     * @param rings  the middles of all that show now
     * @param radius of each
     */
    HitRates withRings(Function<Fighter, Collection<Vec3>> rings, double radius) {
        this.rings = rings;
        ringRadius = radius;
        return this;
    }

    /** Where to go from a ring on the ground that the player has noticed, or null. */
    private @Nullable Vec3 outOfMarks(List<Fighter> beasts) {
        List<Vec3> now = beasts.stream().flatMap(beast -> rings.apply(beast).stream()).toList();
        shownFor.keySet().retainAll(now);
        now.forEach(ring -> shownFor.merge(ring, 1, Integer::sum));
        Vec3 out = null;
        for (Vec3 ring : now) {
            Vec3 from = player.position().subtract(ring).multiply(1, 0, 1);
            if (shownFor.get(ring) < LATE) {
                continue;
            }
            if (from.length() < ringRadius + 0.5) {
                out = (out == null ? player.position() : out).add(from.normalize().scale(3));
            } else if (from.length() < ringRadius + 1 && out == null) {
                out = player.position();
            }
        }
        return out;
    }

    private boolean seesInkAt(Vec3 place) {
        return ticks >= inkShows && ticks < inkDries && ink.subtract(place).horizontalDistance() < NEAR_INK;
    }

    /**
     * The nearest gap in a fan that flies this way, as far from where it comes from as the player is now.
     *
     * @param from  from there to the player
     * @param angle degrees between two of what flies
     * @param shift where the gaps are, as a part of that angle: 0.5 if something flies straight ahead, 0 if a gap is there
     */
    private static Vec3 between(Vec3 at, Vec3 ahead, Vec3 from, double angle, double shift) {
        double now = Math.toDegrees(Mth.atan2(from.dot(ahead.yRot(Mth.HALF_PI)), from.dot(ahead)));
        double gap = (Math.round(now / angle - shift) + shift) * angle;
        return at.add(ahead.yRot((float) Math.toRadians(gap)).scale(from.horizontalDistance()));
    }

    private Fighter nearest(List<Fighter> beasts) {
        Fighter best = beasts.getFirst();
        for (Fighter beast : beasts) {
            best = beast.distanceToSqr(player) < best.distanceToSqr(player) ? beast : best;
        }
        return best;
    }

    /** Notes when a new attack begins. The same one can follow itself without a pause, but its wind-up comes back. */
    private void watch(Fighter beast) {
        Doing now = doing.computeIfAbsent(beast, key -> new Doing());
        if (beast.currentAttack() != null && HOLDS.contains(beast.currentAttack().name())) {
            // The hit is counted now, for the attack that brought it here. The player shakes it off at once.
            countHit(beast);
            Poses.idle(beast);
        }
        boolean isNew = beast.currentAttack() != null
                && (beast.currentAttack() != now.attack || beast.isWindingUp() && !now.wasWindingUp);
        boolean isFollowUp = isNew && type == RimehareModule.TYPE.entity() && beast.currentAttack().name().equals(FOLLOW_UP);
        if (isNew && !isFollowUp) {
            now.attack = beast.currentAttack();
            now.hasHit = false;
            if (harmful.contains(now.attack)) {
                counts.get(now.attack.name()).get(way).tries++;
            }
        }
        now.wasWindingUp = beast.isWindingUp();
    }

    /** A stone can still be on its way when its attack is over, so this counts for the last one that began. */
    private void countHit(@Nullable Entity by) {
        Doing now = by instanceof Fighter beast ? doing.get(beast) : null;
        if (now != null && now.attack != null && !now.hasHit && harmful.contains(now.attack)) {
            now.hasHit = true;
            counts.get(now.attack.name()).get(way).hits++;
        }
    }
}
