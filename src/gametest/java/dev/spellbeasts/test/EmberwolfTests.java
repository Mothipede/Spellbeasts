package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.journal.Journal;
import dev.spellbeasts.journal.Page;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** The Emberwolf's fight, as its sheet in {@code docs/FIGHTS.md} describes it. */
public final class EmberwolfTests {
    /** 24 x 8 x 24 blocks of air: enough for a pack to run round a player. */
    private static final String ARENA = "spellbeasts_test:arena";
    private static final int SIZE = 24;
    private static final Vec3 CENTRE = new Vec3(12, 2, 12);

    private static final Attack LUNGE = attack("lunge");
    private static final Attack SNAP = attack("snap");
    private static final Attack HOWL = attack("howl");
    private static final Attack ENCIRCLE = attack("encircle");
    private static final Attack HARRY = attack("harry");

    // Lunge and snap

    @GameTest(structure = ARENA, maxTicks = 60)
    public void lungeHitsAfterItsWindUpAndBurns(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7.5));
        long start = helper.getTick();
        Poses.attack(wolf, LUNGE);
        helper.onEachTick(() -> {
            long tick = helper.getTick() - start;
            if (player.getHealth() < 20) {
                helper.assertTrue(tick >= LUNGE.windUp() && tick <= LUNGE.windUp() + LUNGE.active() + 1, "It hit at tick " + tick);
                helper.assertValueEqual(player.getHealth(), 8F, "health after the lunge");
                helper.assertTrue(player.getRemainingFireTicks() > 40, "The player should burn");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void lungeClearsAStep(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        BlockPos.betweenClosed(8, 2, 11, 16, 2, 16).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        stand(helper, player, CENTRE.add(0, 1, 0));
        Poses.attack(wolf(helper, player, new Vec3(12, 2, 8)), LUNGE);
        helper.runAfterDelay(LUNGE.length(), () -> {
            helper.assertTrue(player.getHealth() < 20, "One block higher is no safe place");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void steppingAsideDodgesTheLunge(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7.5));
        long start = helper.getTick();
        Poses.attack(wolf, LUNGE);
        helper.onEachTick(() -> {
            // From the moment the aim is fixed the player walks aside, at walking speed.
            long steps = Math.clamp(helper.getTick() - start - (LUNGE.windUp() - 6), 0, 12);
            stand(helper, player, CENTRE.add(steps * 0.215, 0, 0));
        });
        helper.runAfterDelay(LUNGE.length(), () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after stepping aside");
            helper.assertTrue(helper.relativeVec(wolf.position()).z > 11, "The wolf should have leapt past");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 100)
    public void shieldThrowsItBackAndOpensIt(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.snapTo(player.getX(), player.getY(), player.getZ(), 180, 0);
        player.setYHeadRot(180);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        helper.onEachTick(player::doTick);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7.5));
        // A shield needs a moment before it covers its owner.
        helper.runAfterDelay(8, () -> Poses.attack(wolf, LUNGE));
        int[] openTicks = {0};
        helper.onEachTick(() -> openTicks[0] += wolf.isOpen() ? 1 : 0);
        helper.runAfterDelay(85, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health behind the shield");
            helper.assertTrue(Math.abs(openTicks[0] - 30) <= 1, "Open for " + openTicks[0] + " ticks and not 30");
            helper.assertFalse(Journal.of(player).page(EmberwolfModule.TYPE.id()).has(Page.Note.TRICK), "A shield isn't its trick");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void snapsAtWhoStandsClose(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 10.6));
        long start = helper.getTick();
        Poses.attack(wolf, SNAP);
        helper.onEachTick(() -> {
            if (player.getHealth() < 20) {
                helper.assertTrue(helper.getTick() - start >= SNAP.windUp(), "It bit too soon");
                helper.assertValueEqual(player.getHealth(), 13F, "health after the snap");
                helper.assertFalse(player.isOnFire(), "A snap doesn't burn");
                Fixtures.leave(player);
                helper.succeed();
            }
        });
    }

    @GameTest(structure = ARENA, maxTicks = 120)
    public void woundedLeaderLungesTwice(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        // Out of the way, so that it doesn't matter where the lunges go.
        Emberwolf wolf = wolf(helper, player, new Vec3(3, 2, 3));
        wolf.setHealth(wolf.getMaxHealth() / 5);
        Poses.attack(wolf, LUNGE);
        int[] ticks = {0};
        helper.onEachTick(() -> ticks[0] += wolf.currentAttack() == LUNGE ? 1 : 0);
        helper.runAfterDelay(2 * LUNGE.length() + 10, () -> {
            helper.assertTrue(Math.abs(ticks[0] - 2 * LUNGE.length()) <= 2, "It lunged for " + ticks[0] + " ticks, not twice");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    // The rare one

    /** The ring is closed all round, its fire burns, and the middle of it is free. */
    @GameTest(structure = ARENA, maxTicks = 120)
    public void encircleLeavesARingOfFire(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7.5));
        wolf.setRare(true);
        Poses.attack(wolf, ENCIRCLE);
        boolean[] ranOn = new boolean[1];
        helper.onEachTick(() -> {
            if (wolf.currentAttack() == LUNGE && !ranOn[0]) {
                ranOn[0] = true;
                helper.assertValueEqual(player.getHealth(), 20F, "health in the middle of the ring");
                wolf.setNoAi(true);
                // Into the fire, on the side where the wolf isn't.
                Vec3 away = player.position().subtract(wolf.position()).multiply(1, 0, 1).normalize().scale(3.6);
                player.snapTo(player.getX() + away.x, player.getY(), player.getZ() + away.z);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(ranOn[0], "It should lunge when the ring is closed");
            helper.assertTrue(player.getHealth() < 20 && player.isOnFire(), "The ring should burn");
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = ARENA, maxTicks = 120)
    public void waterPutsTheRingOut(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7.5));
        wolf.setRare(true);
        Poses.attack(wolf, ENCIRCLE);
        helper.runAfterDelay(ENCIRCLE.windUp() + 20, () -> {
            helper.assertTrue(wolf.currentAttack() == ENCIRCLE, "It should still run");
            wolf.soak();
            wolf.setNoAi(true);
        });
        helper.runAfterDelay(ENCIRCLE.windUp() + 22, () -> {
            // All the way round, and nothing burns any more.
            for (int i = 0; i < 24; i++) {
                stand(helper, player, CENTRE.add(3.6 * Math.cos(i * Math.PI / 12), 0, 3.6 * Math.sin(i * Math.PI / 12)));
            }
        });
        helper.runAfterDelay(ENCIRCLE.windUp() + 30, () -> {
            helper.assertFalse(player.isOnFire(), "The ring should be out");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 120)
    public void harryHitsThreeTimesWhoStandsStill(GameTestHelper helper) {
        helper.assertValueEqual(HARRY.length(), 96, "as long as its animation");
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 8));
        wolf.setRare(true);
        Poses.attack(wolf, HARRY);
        int[] blows = {0};
        helper.onEachTick(() -> {
            // Fire takes 1, a bite 14.
            blows[0] += player.getHealth() < 15 ? 1 : 0;
            player.setHealth(20);
            stand(helper, player, CENTRE);
        });
        helper.runAfterDelay(HARRY.length() - 2, () -> {
            helper.assertValueEqual(blows[0], 3, "bites");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 120)
    public void steppingAsideEachTimeDodgesHarry(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 8));
        wolf.setRare(true);
        Poses.attack(wolf, HARRY);
        long start = helper.getTick();
        Vec3[] at = {CENTRE};
        helper.onEachTick(() -> {
            // Stands still until the aim is fixed, and then walks across its way until it has passed.
            long tick = helper.getTick() - start - (HARRY.windUp() - 5);
            if (tick >= 0 && tick < 60 && tick % 20 < 11) {
                Vec3 aim = Vec3.directionFromRotation(0, wolf.yBodyRot);
                at[0] = at[0].add(-aim.z * 0.215, 0, aim.x * 0.215);
            }
            stand(helper, player, at[0]);
        });
        helper.runAfterDelay(HARRY.length() - 2, () -> {
            helper.assertValueEqual(player.getHealth(), 20F, "health after three steps aside");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 420)
    public void onlyTheRareOneUsesTheRareAttacks(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Emberwolf> pack = pack(helper, 2);
        Emberwolf leader = leader(pack);
        leader.setRare(true);
        pack.getFirst().setTarget(player);
        Set<String> used = new HashSet<>();
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.clearFire();
            stand(helper, player, CENTRE);
            for (Emberwolf wolf : pack) {
                if (wolf.currentAttack() != null && EmberwolfModule.TYPE.rareAttacks().contains(wolf.currentAttack())) {
                    helper.assertTrue(wolf == leader, "An ordinary wolf used a rare attack");
                    used.add(wolf.currentAttack().name());
                }
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertFalse(used.isEmpty(), "It never used a rare attack");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Whoever is left when the rare leader is dead still gives as much as it did. */
    @GameTest(structure = ARENA)
    public void theLastWolfIsWorthAsMuchAsTheRareLeader(GameTestHelper helper) {
        floor(helper);
        List<Emberwolf> pack = pack(helper, 2);
        leader(pack).setRare(true);
        leader(pack).kill(helper.getLevel());
        List<Emberwolf> left = pack.stream().filter(Emberwolf::isAlive).toList();
        helper.assertValueEqual(left.stream().filter(wolf -> wolf.worth() == 2).count(), 1L, "wolves worth two levels");
        helper.assertTrue(left.stream().noneMatch(Emberwolf::isRare), "The others stay ordinary");
        helper.succeed();
    }

    // The pack

    @GameTest(structure = ARENA)
    public void aPackAppearsTogether(GameTestHelper helper) {
        floor(helper);
        List<Emberwolf> small = pack(helper, 2);
        helper.assertValueEqual(small.size(), 3, "wolves at level II");
        small.forEach(Emberwolf::discard);
        List<Emberwolf> pack = pack(helper, 3);
        helper.assertValueEqual(pack.size(), 4, "wolves at level III");
        helper.assertValueEqual(pack.stream().filter(Emberwolf::isLeader).count(), 1L, "leaders");
        helper.assertTrue(pack.stream().allMatch(wolf -> wolf.beastLevel() == 3), "They should have one level");
        helper.assertTrue(pack.stream().allMatch(wolf -> Math.round(wolf.getHealth()) == (wolf.isLeader() ? 70 : 42)), "health");
        helper.succeed();
    }

    /** Watches one long hunt, and checks who attacks when. */
    @GameTest(structure = ARENA, maxTicks = 700)
    public void theyTakeTurnsAndAnswerTheHowl(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Emberwolf> pack = pack(helper, 2);
        pack.getFirst().setTarget(player);
        helper.assertTrue(pack.stream().allMatch(wolf -> wolf.getTarget() == player), "The whole pack should come");
        Map<Emberwolf, Attack> before = new HashMap<>();
        Set<Emberwolf> lunged = new HashSet<>();
        long first = helper.getTick();
        long[] last = {first};
        int[] answered = {0};
        helper.onEachTick(() -> {
            // It has to stand there for the whole test.
            player.setHealth(20);
            player.clearFire();
            stand(helper, player, CENTRE);
            long now = helper.getTick();
            List<Emberwolf> starting = new ArrayList<>();
            boolean howling = false;
            for (Emberwolf wolf : pack) {
                Attack attack = wolf.currentAttack();
                if (attack != null && before.get(wolf) == null) {
                    starting.add(wolf);
                }
                howling |= attack == HOWL && before.get(wolf) == HOWL;
                before.put(wolf, attack);
            }
            if (starting.isEmpty()) {
                return;
            }
            if (last[0] == first) {
                helper.assertTrue(now - first >= 60, "The first attack came after " + (now - first) + " ticks");
            } else {
                helper.assertTrue(now - last[0] >= 32, "Only " + (now - last[0]) + " ticks between two attacks");
            }
            last[0] = now;
            starting.stream().filter(wolf -> wolf.currentAttack() == LUNGE).forEach(lunged::add);
            helper.assertTrue(starting.size() <= 2, "Too many at once");
            if (starting.size() == 2) {
                helper.assertTrue(howling, "Two wolves only attack together after a howl");
                Vec3 a = starting.get(0).position().subtract(player.position()).multiply(1, 0, 1).normalize();
                Vec3 b = starting.get(1).position().subtract(player.position()).multiply(1, 0, 1).normalize();
                helper.assertTrue(a.dot(b) < -0.4, "They should come from opposite sides, but a.b is " + a.dot(b));
                answered[0]++;
            }
        });
        helper.runAfterDelay(650, () -> {
            // Chance picks them, so now and then one of the three gets no turn.
            helper.assertTrue(lunged.size() >= 2, "The same wolf attacked every time");
            helper.assertTrue(answered[0] >= 1, "No howl was answered");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    /** Being hit makes the game drop a wolf's prey for a moment. The hunt has to go on as if nothing had happened. */
    @GameTest(structure = ARENA, maxTicks = 200)
    public void hittingWolvesDoesNotHoldThePackUp(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Emberwolf> pack = pack(helper, 2);
        pack.getFirst().setTarget(player);
        for (int i = 0; i < 3; i++) {
            Emberwolf wolf = pack.get(i);
            helper.runAfterDelay(40 * (i + 1), () -> wolf.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1));
        }
        boolean[] attacked = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            stand(helper, player, CENTRE);
            attacked[0] |= pack.stream().anyMatch(wolf -> wolf.currentAttack() != null);
        });
        // A pause of 60 ticks after the last hit would still last.
        helper.runAfterDelay(165, () -> {
            helper.assertTrue(attacked[0], "Nobody has attacked yet");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 200)
    public void theOthersWaitForBothLungesOfAWoundedLeader(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Emberwolf> pack = pack(helper, 2);
        Emberwolf leader = pack.getFirst();
        leader.setTarget(player);
        leader.setHealth(leader.getMaxHealth() / 5);
        long[] end = {Long.MAX_VALUE};
        helper.onEachTick(() -> {
            player.setHealth(20);
            stand(helper, player, CENTRE);
            if (helper.getTick() < end[0]) {
                helper.assertTrue(pack.stream().allMatch(wolf -> wolf == leader || wolf.currentAttack() == null), "Not its turn yet");
            }
        });
        helper.runAfterDelay(30, () -> {
            Poses.attack(leader, LUNGE);
            end[0] = helper.getTick() + LUNGE.length() + 30;
        });
        helper.runAfterDelay(30 + LUNGE.length() + 32, () -> {
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA, maxTicks = 400)
    public void aHitStopsTheHowl(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        List<Emberwolf> pack = pack(helper, 2);
        Emberwolf leader = pack.getFirst();
        leader.setTarget(player);
        boolean[] howled = {false};
        helper.onEachTick(() -> {
            player.setHealth(20);
            stand(helper, player, CENTRE);
            if (howled[0] || leader.currentAttack() != HOWL) {
                return;
            }
            howled[0] = true;
            helper.runAfterDelay(15, () -> {
                leader.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
                helper.assertTrue(leader.currentAttack() == null, "It should have stopped");
            });
            // One tick after the answer would begin, and one before the next wolf may take its turn.
            helper.runAfterDelay(HOWL.windUp() + HOWL.active() + 1, () -> {
                helper.assertTrue(pack.stream().allMatch(wolf -> wolf.currentAttack() == null), "The pack should have lost its turn");
                Fixtures.leave(player);
                helper.succeed();
            });
        });
    }

    @GameTest(structure = ARENA)
    public void aColdKillPassesThePowerOn(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        List<Emberwolf> pack = pack(helper, 3);
        for (int left = 3; left > 0; left--) {
            Fixtures.kill(player, leader(pack));
            pack.removeIf(wolf -> !wolf.isAlive());
            helper.assertValueEqual(pack.size(), left, "wolves left");
            helper.assertValueEqual(leader(pack).getMaxHealth(), 70F, "health a leader can have");
            helper.assertTrue(leader(pack).getHealth() < 42.01F, "The new leader isn't healed");
            helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 0, "essence while the power lives on");
        }
        Fixtures.kill(player, leader(pack));
        helper.assertTrue(Fixtures.count(helper, ModItems.BEAST_ESSENCE) >= 4, "The last one leaves essence");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void thePowerAlsoSurvivesAnAccident(GameTestHelper helper) {
        floor(helper);
        List<Emberwolf> pack = pack(helper, 2);
        leader(pack).kill(helper.getLevel());
        pack.removeIf(wolf -> !wolf.isAlive());
        helper.assertValueEqual(pack.stream().filter(Emberwolf::isLeader).count(), 1L, "leaders");
        helper.succeed();
    }

    @GameTest(structure = ARENA, maxTicks = 60)
    public void aHotKillSendsTheRestRunning(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, true);
        List<Emberwolf> pack = pack(helper, 2);
        Emberwolf leader = pack.getFirst();
        leader.setTarget(player);
        // Close to the player, so that there is room to run.
        List<Emberwolf> others = pack.subList(1, pack.size());
        others.forEach(wolf -> wolf.snapTo(player.getX() + 2, player.getY(), player.getZ()));
        Fixtures.kill(player, leader);
        helper.assertValueEqual(BeastItems.level(sword, EmberwolfModule.TYPE.id()), 2, "level in the sword");
        helper.runAfterDelay(45, () -> {
            for (Emberwolf wolf : others) {
                helper.assertTrue(wolf.isSoaked() && !wolf.isLeader() && wolf.getTarget() == null, "It should have given up");
                helper.assertFalse(wolf.shouldBeSaved(), "It is as good as gone");
                helper.assertTrue(wolf.distanceTo(player) > 5, "It ran only " + wolf.distanceTo(player) + " blocks away");
            }
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest(structure = ARENA)
    public void aBookCatchesOnlyTheLeader(GameTestHelper helper) {
        floor(helper);
        List<Emberwolf> pack = pack(helper, 2);
        // Weak enough for a book.
        pack.forEach(wolf -> wolf.setHealth(1));
        Emberwolf mate = pack.getLast();
        helper.assertTrue(Poses.catchInBook(mate) == null && mate.isAlive(), "A packmate has nothing for a book");
        helper.assertTrue(Poses.catchInBook(leader(pack)) != null, "The leader fits");
        helper.assertTrue(mate.isSoaked() && !mate.isLeader() && !mate.shouldBeSaved(), "The others should run");
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void aPackmateHoldsNoPower(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, true);
        List<Emberwolf> pack = pack(helper, 2);
        Fixtures.kill(player, pack.getLast());
        helper.assertFalse(BeastItems.hasBeasts(sword), "Only the leader goes into the sword");
        helper.assertValueEqual(Fixtures.count(helper, ModItems.BEAST_ESSENCE), 0, "essence");
        helper.assertTrue(leader(pack).isAlive() && !leader(pack).isSoaked(), "The others fight on");
        Fixtures.leave(player);
        helper.succeed();
    }

    @GameTest(structure = ARENA)
    public void aPackSurvivesSaving(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Fixtures.hold(player, Items.IRON_SWORD, false);
        List<Emberwolf> pack = pack(helper, 1);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        pack.getLast().saveWithoutId(saved);
        pack.subList(1, pack.size()).forEach(Emberwolf::discard);
        Emberwolf loaded = EmberwolfModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        helper.getLevel().addFreshEntity(loaded);
        helper.assertFalse(loaded.isLeader(), "It was no leader");
        helper.assertValueEqual(Math.round(loaded.getMaxHealth() * 10), 273, "ten times its health at level I");
        Fixtures.kill(player, pack.getFirst());
        helper.assertTrue(loaded.isLeader(), "It still belongs to the pack, so it takes over");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** 40 wolves each: far more than chance needs to show the difference. */
    @GameTest(structure = ARENA)
    public void leavesCoalAndMoreWithLooting(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        ItemStack sword = Fixtures.hold(player, Items.IRON_SWORD, false);
        killMany(helper, player);
        int plain = Fixtures.count(helper, Items.COAL);
        helper.assertTrue(plain > 20 && plain < 60, "About 40 pieces of coal, not " + plain);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), 3);
        killMany(helper, player);
        int more = Fixtures.count(helper, Items.COAL) - plain;
        helper.assertTrue(more > 70 && more < 130, "About 100 pieces of coal with Looting III, not " + more);
        Fixtures.leave(player);
        helper.succeed();
    }

    private static void killMany(GameTestHelper helper, ServerPlayer player) {
        for (int i = 0; i < 40; i++) {
            Fixtures.kill(player, Fixtures.beast(helper, EmberwolfModule.TYPE, 1, CENTRE.add(3, 0, 0)));
        }
    }

    // Water

    @GameTest(structure = ARENA, maxTicks = 200)
    public void aWaterBottlePutsItOut(GameTestHelper helper) {
        ServerPlayer player = arena(helper);
        Emberwolf wolf = wolf(helper, player, new Vec3(12, 2, 7));
        double speed = wolf.getAttributeValue(Attributes.MOVEMENT_SPEED);
        splash(helper, Potions.FIRE_RESISTANCE, wolf.position().add(0, 0.5, 0));
        helper.runAfterDelay(5, () -> {
            helper.assertFalse(wolf.isSoaked(), "Only water puts it out");
            Poses.attack(wolf, LUNGE);
        });
        helper.runAfterDelay(8, () -> splash(helper, Potions.WATER, wolf.position().add(3, 0.5, 0)));
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(wolf.isSoaked(), "It should be soaked from 3 blocks away");
            helper.assertTrue(wolf.currentAttack() == null, "The lunge should have ended");
            double ratio = wolf.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed;
            helper.assertTrue(Math.abs(ratio * ratio - 0.5) < 0.01, "It should walk at half speed, not at " + ratio * ratio);
        });
        helper.onEachTick(() -> {
            player.setHealth(20);
            helper.assertFalse(wolf.isSoaked() && wolf.currentAttack() == LUNGE, "A soaked wolf can't lunge");
        });
        helper.runAfterDelay(125, () -> helper.assertTrue(wolf.isSoaked(), "120 ticks aren't over yet"));
        helper.runAfterDelay(140, () -> {
            helper.assertFalse(wolf.isSoaked(), "It should burn again");
            Fixtures.leave(player);
            helper.succeed();
        });
    }

    @GameTest
    public void waterAlsoStopsAHowl(GameTestHelper helper) {
        Fixtures.floor(helper);
        Emberwolf wolf = helper.spawn(EmberwolfModule.TYPE.entity(), Fixtures.MIDDLE);
        Poses.attack(wolf, HOWL);
        wolf.onSplash(new PotionContents(Potions.WATER));
        helper.assertTrue(wolf.isSoaked() && wolf.currentAttack() == null, "It should be soaked and silent");
        helper.succeed();
    }

    @GameTest(maxTicks = 20)
    public void standingInWaterPutsItOut(GameTestHelper helper) {
        Fixtures.floor(helper);
        helper.setBlock(4, 2, 4, Blocks.WATER);
        Emberwolf wolf = helper.spawn(EmberwolfModule.TYPE.entity(), Fixtures.MIDDLE.add(0.5, 0, 0.5));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(wolf.isSoaked(), "It should be soaked");
            helper.succeed();
        });
    }

    @GameTest(environment = "spellbeasts_test:rain", skyAccess = true, maxTicks = 60)
    public void rainPutsItOut(GameTestHelper helper) {
        Fixtures.floor(helper);
        Emberwolf wolf = helper.spawn(EmberwolfModule.TYPE.entity(), Fixtures.MIDDLE);
        // The tests stand in a desert, where it never rains. The rain also needs a moment to begin.
        helper.setBiome(Biomes.PLAINS);
        helper.succeedWhen(() -> helper.assertTrue(wolf.isSoaked(), "It should be soaked"));
    }

    // Help

    private static Attack attack(String name) {
        return EmberwolfModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    /** A floor with a player in the middle who looks south. */
    private static ServerPlayer arena(GameTestHelper helper) {
        floor(helper);
        return Fixtures.player(helper, CENTRE);
    }

    private static void floor(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 1, 0, SIZE - 1, 1, SIZE - 1).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Vec3 pos = helper.absoluteVec(at);
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
    }

    /** One wolf that looks at the player and has them as its prey. It won't attack by itself for 3 seconds. */
    private static Emberwolf wolf(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        Emberwolf wolf = helper.spawn(EmberwolfModule.TYPE.entity(), at);
        wolf.setBeastLevel(3);
        wolf.setYRot(0);
        wolf.setYBodyRot(0);
        wolf.setTarget(player);
        return wolf;
    }

    /** A pack that has just appeared. The leader comes first. */
    private static List<Emberwolf> pack(GameTestHelper helper, int level) {
        Emberwolf leader = helper.spawn(EmberwolfModule.TYPE.entity(), new Vec3(4, 2, 12));
        leader.setBeastLevel(level);
        Poses.appear(leader);
        List<Emberwolf> pack = new ArrayList<>(helper.getEntities(EmberwolfModule.TYPE.entity()));
        pack.sort((a, b) -> Boolean.compare(b.isLeader(), a.isLeader()));
        return pack;
    }

    private static Emberwolf leader(List<Emberwolf> pack) {
        return pack.stream().filter(Emberwolf::isLeader).findFirst().orElseThrow();
    }

    private static void splash(GameTestHelper helper, Holder<Potion> potion, Vec3 at) {
        ItemStack bottle = PotionContents.createItemStack(Items.SPLASH_POTION, potion);
        ThrownSplashPotion thrown = new ThrownSplashPotion(helper.getLevel(), at.x, at.y, at.z, bottle);
        thrown.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(thrown);
    }
}
