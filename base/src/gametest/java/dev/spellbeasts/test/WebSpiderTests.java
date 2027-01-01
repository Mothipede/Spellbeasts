package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.GroundMark;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.webspider.SilkThread;
import dev.spellbeasts.beast.webspider.SilkWeb;
import dev.spellbeasts.beast.webspider.WebSpider;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The Shroudspinner's fight. It looks along positive z, and decides nothing by itself unless a test says so. */
public final class WebSpiderTests {
    private static final Attack BITE = attack("bite");
    private static final Attack POUNCE = attack("pounce");
    private static final Attack SNARE = attack("snare");
    private static final Attack WEB = attack("web");
    private static final Attack FLURRY = attack("flurry");
    private static final Attack NET = attack("net");
    private static final Attack BROOD = attack("brood");

    private static final Vec3 START = new Vec3(4, 2, 1.2);
    private static final Vec3 FAR = new Vec3(4, 2, 6.8);
    /** The thread needs so long to get there, and then waits a moment before it hauls. */
    private static final int CAUGHT = SNARE.windUp() + 6;

    // The trick

    @GameTest(maxTicks = 160)
    public void aCutThreadThrowsItOnItsBack(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, SNARE);
        helper.runAfterDelay(CAUGHT, () -> {
            SilkThread thread = thread(helper);
            helper.assertTrue(thread.held() == player, "It should hold the player");
            helper.assertTrue(thread.isPickable() && thread.distanceTo(player) < 2.5, "The knot should be within reach");
            player.attack(thread);
            helper.assertTrue(thread.isRemoved() && spider.isOpen(), "It should lie on its back");
            float before = spider.getHealth();
            spider.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 5);
            helper.assertValueEqual(before - spider.getHealth(), 10F, "damage while open");
        });
        helper.runAfterDelay(CAUGHT + 68, () -> helper.assertTrue(spider.isOpen(), "70 ticks"));
        helper.runAfterDelay(CAUGHT + 73, () -> {
            helper.assertFalse(spider.isOpen(), "It should be up again");
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health of whoever has cut it");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 140)
    public void whoDoesNotCutItIsHauledInAndBitten(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, SNARE);
        boolean[] pulled = {false};
        helper.onEachTick(() -> {
            // Nobody moves this player, as a client would.
            if (player.getDeltaMovement().horizontalDistance() > 0.2) {
                pulled[0] = true;
                player.setPos(player.position().add(player.getDeltaMovement().multiply(1, 0, 1)));
                player.setDeltaMovement(Vec3.ZERO);
            }
        });
        helper.runAfterDelay(CAUGHT, () -> helper.assertFalse(pulled[0], "It hauls only after a moment"));
        helper.succeedWhen(() -> {
            helper.assertTrue(pulled[0] && player.getHealth() < player.getMaxHealth(), "They should be hauled in and bitten");
            helper.assertTrue(player.hasEffect(MobEffects.POISON), "The bite is venomous");
            helper.assertFalse(spider.isOpen(), "It has got what it wanted");
            Fixtures.leave(player);
        });
    }

    @GameTest(maxTicks = 80)
    public void whoStepsAsideIsNotCaught(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, SNARE);
        helper.runAfterDelay(SNARE.windUp() - 4, () -> {
            Vec3 aside = helper.absoluteVec(FAR.add(-2, 0, 0));
            player.setPos(aside.x, aside.y, aside.z);
        });
        helper.runAfterDelay(SNARE.windUp() + 14, () -> {
            helper.assertTrue(silk(helper, SilkThread.class).isEmpty(), "The thread should be gone");
            helper.assertFalse(spider.isOpen(), "To miss is no trick");
            helper.assertTrue(Poses.attackTicks(spider) >= SNARE.windUp() + SNARE.active() || spider.currentAttack() == null, "It should be over early");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void nobodyIsHauledThroughLava(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(x, 1, 4, Blocks.LAVA);
        }
        Poses.attack(spider, SNARE);
        helper.runAfterDelay(CAUGHT + 15, () -> {
            helper.assertTrue(silk(helper, SilkThread.class).isEmpty(), "It should have let go");
            helper.assertTrue(player.getDeltaMovement().horizontalDistance() < 0.1, "They should not be pulled");
            for (int x = 0; x < 8; x++) {
                helper.setBlock(x, 1, 4, Blocks.STONE);
            }
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void theThreadGoesWithItsSpider(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, SNARE);
        helper.runAfterDelay(CAUGHT, () -> {
            helper.assertValueEqual(silk(helper, SilkThread.class).size(), 1, "threads");
            spider.discard();
        });
        helper.runAfterDelay(CAUGHT + 3, () -> {
            helper.assertTrue(silk(helper, SilkThread.class).isEmpty(), "No thread without a spider");
            done(helper, player);
        });
    }

    // Webs

    @GameTest(maxTicks = 120)
    public void aWebSlowsAndAnyHitTearsIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, FAR.add(1, 0, 0));
        Poses.attack(spider, WEB);
        helper.runAfterDelay(WEB.windUp() + 25, () -> {
            List<SilkWeb> webs = silk(helper, SilkWeb.class);
            helper.assertValueEqual(webs.size(), 2, "webs");
            SilkWeb web = webs.getFirst();
            helper.assertTrue(web.isSpread() && web.distanceTo(player) < 1, "One should lie under the player");
            Vec3 before = pig.position();
            pig.move(MoverType.SELF, new Vec3(0, 0, -0.5));
            helper.assertTrue(before.z - pig.getZ() < 0.3, "It should hold whoever is in it, but they moved " + (before.z - pig.getZ()));
            webs.forEach(player::attack);
            helper.assertTrue(webs.stream().allMatch(Entity::isRemoved), "A hit should tear it");
            pig.discard();
            done(helper, player);
        });
    }

    /** Whoever gets stuck has to get off the mark: then it comes down there, hits all round and tears its own webs. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 130, skyAccess = true)
    public void itCrashesOnWhoeverIsStuck(GameTestHelper helper) {
        crashes(helper, true);
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = 130, skyAccess = true)
    public void itMissesWhoeverLeavesTheMark(GameTestHelper helper) {
        crashes(helper, false);
    }

    private static void crashes(GameTestHelper helper, boolean stays) {
        ground(helper);
        Vec3 place = new Vec3(22, 4, 22);
        ServerPlayer player = Fixtures.player(helper, place);
        WebSpider spider = fighting(helper, player, place.add(0, 0, -8), false);
        Poses.attack(spider, WEB);
        int[] began = {-1};
        helper.onEachTick(() -> {
            int tick = (int) helper.getTick();
            if (began[0] < 0 && spider.currentAttack() == POUNCE) {
                began[0] = tick;
            }
            if (began[0] >= 0 && tick == began[0] + 2) {
                helper.assertFalse(silk(helper, GroundMark.class).isEmpty(), "A mark should show the place");
            }
            helper.assertTrue(began[0] >= 0 || spider.currentAttack() == WEB || spider.currentAttack() == null, "First came " + spider.currentAttack());
            boolean isAway = !stays && began[0] >= 0 && tick > began[0] + 20;
            player.snapTo(helper.absoluteVec(isAway ? place.add(3.5, 0, 0) : place));
            player.setOnGround(true);
            if (began[0] >= 0 && tick == began[0] + POUNCE.windUp() + POUNCE.active() + 2) {
                helper.assertValueEqual(player.getHealth(), stays ? 20 - POUNCE.damage() : 20F, "health");
                helper.assertTrue(silk(helper, SilkWeb.class).isEmpty(), "It should have torn the webs");
                helper.assertTrue(spider.position().distanceTo(helper.absoluteVec(place)) < 1.5, "It should have landed there");
                spider.discard();
                done(helper, player);
            }
        });
    }

    @GameTest(maxTicks = 100)
    public void itThrowsARingOfWebs(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 4.5));
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, NET);
        helper.runAfterDelay(NET.windUp() + 30, () -> {
            helper.assertValueEqual(silk(helper, SilkWeb.class).size(), 5, "webs");
            spider.discard();
        });
        helper.runAfterDelay(NET.windUp() + 34, () -> {
            helper.assertTrue(silk(helper, SilkWeb.class).isEmpty(), "Its webs go with it");
            done(helper, player);
        });
    }

    // Its body

    @GameTest(maxTicks = 60)
    public void aBiteHitsOnceInFrontOfIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 2.4));
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, BITE);
        helper.runAfterDelay(BITE.windUp() - 1, () -> helper.assertValueEqual(player.getHealth(), 20F, "health before the strike"));
        helper.runAfterDelay(BITE.length(), () -> {
            helper.assertValueEqual(20 - player.getHealth(), BITE.damage(), "damage");
            helper.assertTrue(player.hasEffect(MobEffects.POISON), "It is venomous");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aPounceHitsWhoStays(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, new Vec3(4, 2, 5.5));
        WebSpider spider = spider(helper, player);
        Poses.attack(spider, POUNCE);
        helper.runAfterDelay(POUNCE.windUp() + 8, () -> {
            helper.assertValueEqual(20 - player.getHealth(), POUNCE.damage(), "damage");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 90)
    public void stabsComeOneAfterTheOther(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, START.add(0, 0, 2.6));
        WebSpider spider = spider(helper, player);
        // So that they last for all of them.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(100);
        int[] hits = {0};
        float[] last = {100};
        helper.onEachTick(() -> {
            player.damageCooldownTime = 0;
            if (player.getHealth() < last[0]) {
                hits[0]++;
            }
            last[0] = player.getHealth();
        });
        Poses.attack(spider, FLURRY);
        helper.runAfterDelay(FLURRY.length(), () -> {
            helper.assertValueEqual(hits[0], 5, "stabs");
            done(helper, player);
        });
    }

    @GameTest(maxTicks = 90)
    public void itsYoungComeOutAndGoWithIt(GameTestHelper helper) {
        ServerPlayer player = Fixtures.player(helper, FAR);
        WebSpider spider = spider(helper, player);
        helper.assertTrue(spider.hasEggs(), "It carries eggs");
        Poses.attack(spider, BROOD);
        helper.runAfterDelay(BROOD.windUp() + 2, () -> {
            helper.assertFalse(spider.hasEggs(), "They should have hatched");
            List<CaveSpider> young = silk(helper, CaveSpider.class);
            helper.assertValueEqual(young.size(), 3, "young");
            helper.assertTrue(young.stream().allMatch(small -> small.getTarget() == player), "They should be after the player");
            spider.discard();
            helper.assertTrue(silk(helper, CaveSpider.class).isEmpty(), "They go with their mother");
            done(helper, player);
        });
    }

    // Numbers

    @GameTest
    public void aRareOneIsTougherAndOnlyItHasTwoMore(GameTestHelper helper) {
        WebSpider spider = helper.spawn(WebSpiderModule.TYPE.entity(), START);
        spider.setBeastLevel(3);
        helper.assertValueEqual(spider.getMaxHealth(), Fixtures.healthOf(WebSpiderModule.TYPE), "health at level III");
        spider.setRare(true);
        helper.assertValueEqual(spider.getMaxHealth(), Fixtures.healthOf(WebSpiderModule.TYPE) * 1.5F, "health of a rare one");
        helper.assertValueEqual(WebSpiderModule.TYPE.rareAttacks(), List.of(FLURRY, BROOD), "rare attacks");
        spider.discard();
        helper.succeed();
    }

    /** Left to itself it uses everything it has, and an ordinary one nothing that belongs to a rare one. */
    @GameTest(structure = HitRates.GROUND, maxTicks = 9000, skyAccess = true)
    public void itUsesAllItsAttacks(GameTestHelper helper) {
        ground(helper);
        ServerPlayer player = Fixtures.player(helper, new Vec3(22, 4, 22));
        WebSpider ordinary = fighting(helper, player, new Vec3(30, 4, 22), false);
        Set<Attack> seen = new HashSet<>();
        boolean[] isSecond = {false};
        WebSpider[] now = {ordinary};
        helper.onEachTick(() -> {
            player.setHealth(20);
            player.removeAllEffects();
            // Near it for a while and then far away again, or it would have no use for some of them.
            boolean isNear = helper.getTick() % 200 < 60;
            Vec3 at = isNear ? now[0].position().add(0, 0, 2) : helper.absoluteVec(new Vec3(22, 4, 22));
            if (helper.getTick() % 200 == 0 || !isNear) {
                player.setPos(at.x, at.y, at.z);
            }
            if (now[0].currentAttack() != null) {
                seen.add(now[0].currentAttack());
            }
            helper.assertTrue(isSecond[0] || Set.of(BITE, POUNCE, SNARE, WEB, NET).containsAll(seen), "Only a rare one uses all of " + seen);
            if (!isSecond[0] && helper.getTick() >= 1000 && seen.size() == 5) {
                now[0].discard();
                now[0] = fighting(helper, player, new Vec3(30, 4, 22), true);
                isSecond[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(isSecond[0] && seen.size() == 7, "Seen so far: " + seen);
            Fixtures.leave(player);
        });
    }

    @GameTest(structure = HitRates.GROUND, maxTicks = HitRates.AT_MOST, skyAccess = true)
    public void itIsFairToWhoeverMoves(GameTestHelper helper) {
        HitRates rates = new HitRates(helper, WebSpiderModule.TYPE);
        rates.measure(() -> rates.assertFair("pounce", "snare"));
    }

    @GameTest
    public void itDropsStringAndEyes(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, FAR);
        Fixtures.kill(player, Fixtures.beast(helper, WebSpiderModule.TYPE, 3, START));
        helper.assertTrue(Fixtures.count(helper, Items.STRING) >= 3, "It should drop string");
        helper.assertTrue(Fixtures.count(helper, Items.SPIDER_EYE) >= 1, "It should drop an eye");
        done(helper, player);
    }

    // Help

    private static Attack attack(String name) {
        return WebSpiderModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    /** One that only does what the test tells it, on a floor. */
    private static WebSpider spider(GameTestHelper helper, ServerPlayer target) {
        Fixtures.floor(helper);
        WebSpider spider = helper.spawn(WebSpiderModule.TYPE.entity(), START);
        spider.setBeastLevel(3);
        spider.removeFreeWill();
        spider.snapTo(spider.getX(), spider.getY(), spider.getZ(), 0, 0);
        spider.setYBodyRot(0);
        spider.setTarget(target);
        return spider;
    }

    private static void ground(GameTestHelper helper) {
        for (int x = 0; x < 44; x++) {
            for (int z = 0; z < 44; z++) {
                helper.setBlock(x, 3, z, Blocks.STONE);
            }
        }
    }

    private static WebSpider fighting(GameTestHelper helper, ServerPlayer player, Vec3 at, boolean rare) {
        WebSpider spider = helper.spawn(WebSpiderModule.TYPE.entity(), at);
        spider.setBeastLevel(3);
        spider.setRare(rare);
        spider.setTarget(player);
        return spider;
    }

    private static <T extends Entity> List<T> silk(GameTestHelper helper, Class<T> kind) {
        return helper.getLevel().getEntitiesOfClass(kind, helper.getBounds().inflate(3));
    }

    private static SilkThread thread(GameTestHelper helper) {
        List<SilkThread> threads = silk(helper, SilkThread.class);
        helper.assertValueEqual(threads.size(), 1, "threads");
        return threads.getFirst();
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fixtures.leave(player);
        helper.succeed();
    }
}
