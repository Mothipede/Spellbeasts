package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.ArenaThing;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The blades of Nine Swords, and the answer to each of its attacks. */
public final class NineSwordsTests {

    // The blades

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void aLooseBladeComesOutAndOpensIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        // A shield must not get in the way of the hand.
        fight.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.put(0, -7);
                    fight.player.snapTo(fight.at(2, -7));
                    fight.pull();
                    helper.assertFalse(fight.boss.isOpen(), "Nothing is loose yet");
                    fight.assertLoses(10, 4, "closed");
                    fight.boss.loosen(NineSwords.LEFT);
                    fight.pull();
                    helper.assertTrue(fight.boss.isOpen(), "Without its blade it is open");
                    helper.assertFalse(fight.player.isUsingItem(), "The shield stays down");
                    helper.assertValueEqual(fight.pulled(), 1L, "blades that are out");
                    fight.assertLoses(10, 15, "open");
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    List<OldBlade> blades = fight.boss.bladesInTheGround();
                    helper.assertValueEqual(blades.size(), 1, "blades in the ground");
                    OldBlade blade = blades.getFirst();
                    helper.assertTrue(blade.pose() == OldBlade.Pose.STUCK && blade.position().equals(blade.home()), "It has landed");
                    double away = blade.position().subtract(fight.boss.position()).horizontalDistance();
                    helper.assertTrue(away > 4.99 && away < 8.01, "It flew " + away + " blocks");
                    helper.assertTrue(fight.lectern.arena().contains(blade.position()), "It is in the arena");
                })
                .thenIdle(NineSwords.OPEN_FOR - 40)
                .thenExecute(() -> helper.assertTrue(fight.boss.isOpen(), "Open for as long as it says"))
                .thenIdle(15)
                .thenExecute(() -> {
                    helper.assertFalse(fight.boss.isOpen(), "Not longer");
                    helper.assertFalse(fight.blade().isRemoved(), "The blade stays");
                    fight.leave();
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(fight.all(OldBlade.class).isEmpty(), "Its blades go with it"))
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void aBladeIsLooseForAMoment(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.loosen(NineSwords.RIGHT);
                    helper.assertTrue(fight.isLooseIn(NineSwords.RIGHT, NineSwords.NECK), "One in its right flank");
                })
                .thenIdle(NineSwords.LOOSE_FOR - 3)
                .thenExecute(() -> helper.assertTrue(fight.isLooseIn(NineSwords.RIGHT, NineSwords.NECK), "Still loose"))
                .thenIdle(6)
                .thenExecute(() -> {
                    fight.pull();
                    helper.assertFalse(fight.boss.isOpen(), "Too late");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1000)
    public void withoutAnyBladeItIsSofter(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        GameTestSequence test = helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.put(0, -7);
                });
        for (int i = 0; i < NineSwords.BLADES; i++) {
            int blade = i;
            int from = i < NineSwords.RIGHT ? NineSwords.LEFT : i < NineSwords.NECK ? NineSwords.RIGHT : NineSwords.NECK;
            int to = i < NineSwords.RIGHT ? NineSwords.RIGHT : i < NineSwords.NECK ? NineSwords.NECK : NineSwords.BLADES;
            test.thenExecute(() -> {
                fight.boss.loosen(NineSwords.LEFT);
                helper.assertTrue(fight.isLooseIn(from, to), "First the left flank, then the right one, then the neck: " + blade);
                fight.pullAtOnce();
                helper.assertValueEqual(fight.pulled(), blade + 1L, "blades that are out");
                // For 60 ticks after an opening it can't be opened again.
            }).thenIdle(62);
        }
        test.thenExecute(() -> {
            fight.assertLoses(10, 7, "without any iron");
            fight.boss.loosen(NineSwords.LEFT);
            helper.assertFalse(fight.isLooseIn(0, NineSwords.BLADES), "Nothing is left to come loose");
            fight.leave();
        }).thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theThirdTuskLoosensTheLeft(GameTestHelper helper) {
        loosens(helper, NineSwords.TUSK_LEFT, NineSwords.TUSK_HIGH, NineSwords.LEFT, NineSwords.RIGHT);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void theWayBackLoosensTheRight(GameTestHelper helper) {
        loosens(helper, NineSwords.GALLOP, NineSwords.GALLOP_BACK, NineSwords.RIGHT, NineSwords.NECK);
    }

    /** After this attack, and those that follow it by themselves, a blade of this flank is loose. */
    private static void loosens(GameTestHelper helper, Attack first, Attack last, int from, int to) {
        Fight fight = new Fight(helper);
        helper.onEachTick(fight::heal);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(first, -7, 0, -3))
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == last, "It goes on with " + last.name()))
                .thenExecute(() -> helper.assertFalse(fight.isLooseIn(0, NineSwords.BLADES), "Not before the end"))
                .thenIdle(last.windUp() + last.active() + 2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.isLooseIn(from, to), "A blade is loose");
                    fight.leave();
                })
                .thenSucceed();
    }

    // Its attacks

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tuskHits(GameTestHelper helper) {
        attack(helper, NineSwords.TUSK_LEFT, 0, -3.5, 0, -3.5, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void tuskMissesItsBack(GameTestHelper helper) {
        attack(helper, NineSwords.TUSK_LEFT, 0, -3.5, 0, -9.5, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void wallowHitsItsSide(GameTestHelper helper) {
        attack(helper, NineSwords.WALLOW_LEFT, 2.5, -7, 2.5, -7, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void wallowMissesTheOtherSide(GameTestHelper helper) {
        attack(helper, NineSwords.WALLOW_LEFT, 2.5, -7, -2.5, -7, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void gallopHits(GameTestHelper helper) {
        attack(helper, NineSwords.GALLOP, 0, 2, 0, 2, true);
    }

    /** Whoever leaps aside at the last moment is past its tusks before it can turn. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void gallopMissesWhoeverStepsAsideLate(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(NineSwords.GALLOP, -7, 0, 2))
                .thenIdle(NineSwords.GALLOP.windUp() + 8)
                .thenExecute(() -> fight.player.snapTo(fight.at(2.6, 2)))
                .thenIdle(14)
                .thenExecute(() -> {
                    fight.assertUnhurt("It has run past");
                    helper.assertTrue(fight.boss.getZ() > fight.player.getZ(), "It really has");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void gallopStopsAtTheWall(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                // Only 6 blocks to the wall behind the player, so it can't run all the way.
                .thenExecute(() -> fight.attack(NineSwords.GALLOP, 3, 0, 9))
                .thenIdle(NineSwords.GALLOP.windUp() + NineSwords.GALLOP.active())
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.position().distanceTo(fight.at(0, 0)) < NineSwordsArena.RADIUS - 1, "It brakes in front of the wall");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void bristlesSpareWhoeverComesClose(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(NineSwords.BRISTLE_RAIN, -3, 0, -3 + NineSwords.RINGS[0]);
                    helper.assertTrue(fight.all(ArenaThing.class).isEmpty(), "The rings come a moment later");
                })
                .thenIdle(NineSwords.BRISTLE_RAIN.windUp() - 2)
                .thenExecute(() -> {
                    fight.assertUnhurt("The first ring hasn't come down yet");
                    helper.assertValueEqual(fight.all(ArenaThing.class).size(), NineSwords.RINGS.length, "rings");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(fight.player.getHealth() < fight.player.getMaxHealth(), "It hits whoever stays on it");
                    fight.heal();
                    fight.player.snapTo(fight.at(1.8, -3));
                })
                .thenIdle(NineSwords.BRISTLE_RAIN.active() + 10)
                .thenExecute(() -> {
                    fight.assertUnhurt("Inside the last ring it is dry");
                    helper.assertTrue(fight.all(ArenaThing.class).isEmpty(), "The rings are gone");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void oldIronHitsOnItsLine(GameTestHelper helper) {
        iron(helper, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void oldIronMissesBesideItsLine(GameTestHelper helper) {
        iron(helper, 2, false);
    }

    /** A player stands this far beside the way of the only blade. */
    private static void iron(GameTestHelper helper, double beside, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.put(0, -7);
                    fight.player.snapTo(fight.at(0, -4.5));
                    fight.boss.loosen(NineSwords.LEFT);
                    fight.pullAtOnce();
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    fight.boss.setNoAi(false);
                    Vec3 way = fight.blade().home().subtract(fight.boss.position());
                    fight.player.snapTo(fight.boss.position().add(way.scale(0.6)).add(way.normalize().yRot((float) Math.PI / 2).scale(beside)));
                    fight.boss.setTarget(fight.player);
                    Poses.attack(fight.boss, NineSwords.OLD_IRON);
                })
                .thenIdle(NineSwords.OLD_IRON.windUp() - 2)
                .thenExecute(() -> {
                    fight.assertUnhurt("The blade only shakes");
                    helper.assertTrue(fight.blade().pose() == OldBlade.Pose.SHAKING, "It does");
                })
                .thenIdle(14)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.player.getHealth() < fight.player.getMaxHealth(), hits, "the blade hits");
                    helper.assertTrue(fight.blade().pose() == OldBlade.Pose.SPINNING, "It has glanced off");
                })
                .thenIdle(NineSwords.OLD_IRON.active())
                .thenExecute(() -> {
                    helper.assertTrue(fight.blade().position().equals(fight.blade().home()), "It is back where it was");
                    helper.assertTrue(fight.boss.isLoose(NineSwords.NECK), "Now the one in the neck is loose");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void eachPhaseBeginsWithWhatIsNew(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.onEachTick(fight::heal);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.loosen(NineSwords.LEFT);
                    fight.pullAtOnce();
                    BossTests.hit(fight.boss, fight.player, 10000);
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == NineSwords.BRISTLE_RAIN, "Phase 2 begins with bristles"))
                .thenIdle(NineSwords.BRISTLE_RAIN.length() + 1)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.currentAttack() == NineSwords.GALLOP, "A gallop follows at once");
                    BossTests.hit(fight.boss, fight.player, 10000);
                    helper.assertValueEqual(fight.boss.getHealth(), fight.boss.getMaxHealth() / 3, "health at the end of phase 2");
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.currentAttack() == NineSwords.OLD_IRON, "Phase 3 begins with old iron"))
                .thenExecute(fight::leave)
                .thenSucceed();
    }

    // The Elder

    @GameTest
    public void bloodUpGrowsUntilItsOwnerIsHurt(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        LivingEntity ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, Fixtures.MIDDLE.add(2, 0, 0));
        float plain = blow(player, ravager);
        helper.assertValueEqual(blow(player, ravager), plain, "damage of a second blow without the Elder");
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        BeastItems.put(chestplate, new BoundBeast(RazorbackModule.TYPE.id(), BoundBeast.MAX_LEVEL, true));
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        for (int i = 0; i <= BloodUp.MOST + 1; i++) {
            helper.assertValueEqual(blow(player, ravager), plain + Math.min(i, BloodUp.MOST), "damage after " + i + " hits");
        }
        player.hurtServer(helper.getLevel(), player.damageSources().cactus(), 4);
        helper.assertValueEqual(blow(player, ravager), plain, "damage after being hurt");
        Fixtures.leave(player);
        helper.succeed();
    }

    /** One full blow of 2 damage. @return what it took */
    private static float blow(ServerPlayer player, LivingEntity victim) {
        float before = victim.getHealth();
        victim.damageCooldownTime = 0;
        victim.hurtServer(player.level(), player.damageSources().playerAttack(player), 2);
        return before - victim.getHealth();
    }

    // Helpers

    /** It attacks a player at the first place, who goes to the second one when the aim no longer follows. */
    private static void attack(GameTestHelper helper, Attack attack, double x, double z, double dodgeX, double dodgeZ, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(attack, -7, x, z))
                .thenIdle(attack.windUp() - 4)
                .thenExecute(() -> {
                    fight.assertUnhurt("Nothing hurts during the wind-up");
                    fight.player.snapTo(fight.at(dodgeX, dodgeZ));
                })
                .thenIdle(attack.active() + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.player.getHealth() < fight.player.getMaxHealth(), hits, attack.name() + " hits");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and Nine Swords, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final NineSwords boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, NineSwordsModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** Puts the boar here, looking to the door, so that its left is at plus x. */
        private void put(double x, double z) {
            Vec3 place = at(x, z);
            boss.snapTo(place.x, place.y, place.z, 0, 0);
            boss.yBodyRot = 0;
        }

        /** Starts an attack from this far behind the lectern on a player at this place. */
        private void attack(Attack attack, double from, double x, double z) {
            put(0, from);
            player.snapTo(at(x, z));
            boss.setTarget(player);
            Poses.attack(boss, attack);
        }

        /** What a click on the boar does. */
        private void pull() {
            player.interactOn(boss, InteractionHand.MAIN_HAND, Vec3.ZERO);
        }

        /** The same, but it gets up again at once. */
        private void pullAtOnce() {
            pull();
            Poses.idle(boss);
        }

        private boolean isLooseIn(int from, int to) {
            return IntStream.range(from, to).anyMatch(boss::isLoose);
        }

        private long pulled() {
            return IntStream.range(0, NineSwords.BLADES).filter(boss::isPulled).count();
        }

        private OldBlade blade() {
            return boss.bladesInTheGround().getFirst();
        }

        private <T extends Entity> List<T> all(Class<T> kind) {
            return helper.getLevel().getEntitiesOfClass(kind, AABB.of(lectern.arena().bounds()));
        }

        private void assertLoses(float damage, float expected, String message) {
            boss.damageCooldownTime = 0;
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            float lost = before - boss.getHealth();
            helper.assertTrue(Math.abs(lost - expected) < 0.01F, "It lost " + lost + " and not " + expected + ": " + message);
        }

        private void heal() {
            player.setHealth(player.getMaxHealth());
        }

        private void assertUnhurt(String message) {
            helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), message);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}