package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.ArenaThing;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.FloorLine;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Long Thunder's attacks, each with the way out of it, its song, and the power it leaves. */
public final class LongThunderTests {
    // The song

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void theRightSongOpensIt(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        List<Integer> seen = new ArrayList<>();
        helper.onEachTick(() -> {
            int lit = fight.litCloud();
            if (lit > 0 && (seen.isEmpty() || seen.getLast() != lit)) {
                seen.add(lit);
            }
        });
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    helper.assertValueEqual(fight.lossFrom(10), 1F, "damage while closed");
                    fight.use(1);
                    helper.assertTrue(fight.isRaised(1), "A rod works between two songs, and the arena lets it");
                })
                .thenExecute(() -> {
                    Vec3 cloud = Vec3.atCenterOf(LongThunderArena.cloud(fight.lectern.arena(), 3));
                    fight.player.lookAt(EntityAnchorArgument.Anchor.EYES, cloud);
                    fight.boss.setTarget(fight.player);
                    fight.boss.song().begin(helper.getLevel());
                    helper.assertValueEqual(fight.boss.song().notes().getFirst(), 3, "first note, where the player looks");
                    helper.assertFalse(fight.isRaised(1), "All rods go down for the song");
                    fight.use(fight.boss.song().notes().getFirst());
                    helper.assertFalse(fight.isRaised(fight.boss.song().notes().getFirst()), "No rod moves while the clouds play");
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The song ends"))
                .thenExecute(() -> {
                    List<Integer> notes = fight.boss.song().notes();
                    helper.assertValueEqual(notes.size(), 3, "notes in phase 1");
                    helper.assertValueEqual(seen, notes, "clouds that lit up");
                    fight.use(notes.get(0));
                    // Twice by mistake, which is forgiven.
                    fight.use(notes.get(0));
                    fight.use(notes.get(1));
                    helper.assertFalse(fight.boss.isOpen(), "Not before the last note");
                    fight.boss.damageCooldownTime = 0;
                    fight.lossFrom(10);
                    fight.use(notes.get(2));
                    helper.assertTrue(fight.boss.isOpen(), "The bolt strikes it down");
                    helper.assertFalse(fight.isRaised(notes.get(2)), "The rods go down");
                    helper.assertValueEqual(fight.lossFrom(10), 20F, "damage while open, right after a blow while closed");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** Two players share the notes, press the same rod at once and strike at once. Neither spoils it for the other. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 700)
    public void twoPlayersShareASong(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ServerPlayer friend = BossTests.playerIn(helper, fight.lectern);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.song().begin(helper.getLevel());
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The song ends"))
                .thenExecute(() -> {
                    for (int note : fight.boss.song().notes()) {
                        fight.use(note);
                        fight.use(friend, note);
                    }
                    helper.assertTrue(fight.boss.isOpen(), "They strike it down together");
                    float before = fight.boss.getHealth();
                    BossTests.hit(fight.boss, friend, 2);
                    BossTests.hit(fight.boss, fight.player, 10);
                    BossTests.hit(fight.boss, friend, 2);
                    helper.assertValueEqual(before - fight.boss.getHealth(), 20F, "damage of a strong blow between two weak ones");
                    BossTests.leave(friend, fight.lectern);
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1200)
    public void aWrongOrLateSongDoesNothing(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.boss.setNoAi(true);
                    fight.boss.song().begin(helper.getLevel());
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The first song ends"))
                .thenExecute(() -> {
                    fight.use(fight.boss.song().notes().get(1));
                    helper.assertTrue(fight.boss.song().notes().isEmpty(), "One wrong rod ends it");
                    helper.assertFalse(fight.isRaised(1) || fight.isRaised(2) || fight.isRaised(3) || fight.isRaised(4), "The rods go down");
                    fight.boss.song().begin(helper.getLevel());
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The next song ends"))
                .thenExecute(() -> fight.use(fight.boss.song().notes().getFirst()))
                .thenIdle(190)
                .thenExecute(() -> helper.assertTrue(fight.boss.song().isAnswering(), "10 seconds for 3 notes"))
                .thenIdle(12)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.song().notes().isEmpty(), "Not longer");
                    helper.assertFalse(fight.boss.isOpen(), "It doesn't open");
                    fight.leave();
                })
                .thenSucceed();
    }

    // The attacks

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void volleyHits(GameTestHelper helper) {
        attack(helper, LongThunder.VOLLEY, 3, 0, 3, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void volleyHitsWhoeverStepsAside(GameTestHelper helper) {
        attack(helper, LongThunder.VOLLEY, 3, 0, 6.4, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void volleyMissesWhoeverGoesForward(GameTestHelper helper) {
        attack(helper, LongThunder.VOLLEY, 3, 0, 3, -2.2, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveHits(GameTestHelper helper) {
        attack(helper, LongThunder.DIVE, 3, 0, 3, 0, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveCanBeSidestepped(GameTestHelper helper) {
        attack(helper, LongThunder.DIVE, 3, 0, 4.4, 0, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveHitsWhoeverHidesBehindTheLectern(GameTestHelper helper) {
        attack(helper, LongThunder.DIVE, -1.3, 3, -1.3, 3, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveReachesTheWall(GameTestHelper helper) {
        attack(helper, LongThunder.DIVE, 13.8, -5, 14.2, -5, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveReachesACorner(GameTestHelper helper) {
        attack(helper, LongThunder.DIVE, 14.2, -14.2, 14.2, -14.2, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void volleyReachesACorner(GameTestHelper helper) {
        attack(helper, LongThunder.VOLLEY, 14.2, 14.2, 14.2, 14.2, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void diveHitsWhoeverStandsOnTheLectern(GameTestHelper helper) {
        onTheLectern(helper, LongThunder.DIVE);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void volleyHitsWhoeverStandsOnTheLectern(GameTestHelper helper) {
        onTheLectern(helper, LongThunder.VOLLEY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void spokesHitWhoeverStandsOnTheLectern(GameTestHelper helper) {
        onTheLectern(helper, LongThunder.SPOKES);
    }

    /** Neither the lectern nor a rod, which is a little lower, is a place where an attack doesn't reach. */
    private static void onTheLectern(GameTestHelper helper, Attack attack) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(attack, 0, 0);
                    fight.player.snapTo(fight.at(0, 0).add(0, 1, 0));
                })
                .thenIdle(attack.windUp() + attack.active() + 1)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), attack.damage(), "damage of " + attack.name());
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void noShieldStopsTheVolley(GameTestHelper helper) {
        behindAShield(helper, LongThunder.VOLLEY);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void noShieldStopsTheSpokes(GameTestHelper helper) {
        behindAShield(helper, LongThunder.SPOKES);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void noShieldStopsTheBalls(GameTestHelper helper) {
        behindAShield(helper, LongThunder.BALLS);
    }

    /** Lightning comes from above, below or all around, so a shield turned to the bird is not a way out of everything. */
    private static void behindAShield(GameTestHelper helper, Attack attack) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(attack, 0, 0);
                    Vec3 lectern = fight.at(0, 0).add(0, 1, 0);
                    // Looks to the north, where the bird is.
                    fight.player.snapTo(lectern.x, lectern.y, lectern.z, 180, 0);
                    fight.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
                    fight.player.startUsingItem(InteractionHand.MAIN_HAND);
                    Fixtures.tick(fight.player, 10);
                    helper.assertTrue(fight.player.isBlocking(), "The shield is up");
                })
                .thenIdle(attack.windUp() + attack.active() + 1)
                .thenExecute(() -> {
                    helper.assertTrue(fight.lost() >= attack.damage(), attack.name() + " goes past a shield");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void galeHurtsAtTheWall(GameTestHelper helper) {
        attack(helper, LongThunder.GALE, 3, 0, 3, 14.2, true);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void galeOnlyPushesInTheMiddle(GameTestHelper helper) {
        attack(helper, LongThunder.GALE, 3, 0, 3, 0, false);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 400)
    public void laterLightningRunsAlongTheWind(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        ServerPlayer friend = BossTests.playerIn(helper, fight.lectern);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.lossFrom(10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.GALE, 3, 0))
                .thenIdle(LongThunder.GALE.windUp())
                .thenExecute(() -> {
                    List<FloorLine> lanes = fight.all(FloorLine.class);
                    helper.assertTrue(lanes.size() >= 6, "Lanes across the whole roof, not only " + lanes.size());
                    FloorLine lane = lanes.get(lanes.size() / 2);
                    Vec3 along = Vec3.directionFromRotation(0, lane.getYRot());
                    Vec3 on = lane.position().add(along.scale(lane.length() / 2));
                    fight.player.setHealth(fight.player.getMaxHealth());
                    fight.player.snapTo(on);
                    // One step to the side of it.
                    friend.snapTo(on.add(along.yRot(Mth.HALF_PI).scale(2)));
                    friend.setHealth(friend.getMaxHealth());
                })
                .thenIdle(LongThunder.GALE.active())
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), LongThunder.SPOKES.damage(), "damage in a lane");
                    helper.assertValueEqual(friend.getHealth(), friend.getMaxHealth(), "health between two lanes");
                    helper.assertTrue(fight.all(FloorLine.class).isEmpty(), "The lanes are gone");
                    Fixtures.leave(friend);
                    fight.leave();
                })
                .thenSucceed();
    }

    /** A gale that began during an answer draws no lanes, so none may strike when the answer goes wrong. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 900)
    public void noLaneStrikesWithoutAWarning(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Vec3[] onOldLine = new Vec3[1];
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.lossFrom(10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.SPOKES, 0, 6))
                .thenIdle(LongThunder.SPOKES.windUp())
                .thenExecute(() -> {
                    onOldLine[0] = fight.onSpoke(0);
                    fight.boss.song().begin(helper.getLevel());
                })
                .thenWaitUntil(() -> {
                    fight.player.setHealth(fight.player.getMaxHealth());
                    helper.assertTrue(fight.boss.song().isAnswering(), "The song ends");
                })
                .thenExecute(() -> fight.attack(LongThunder.GALE, 0, 6))
                .thenIdle(LongThunder.GALE.windUp())
                .thenExecute(() -> {
                    // Any rod but the right one.
                    fight.use(fight.boss.song().notes().getFirst() % LongThunderArena.RODS + 1);
                    helper.assertFalse(fight.boss.song().isAnswering(), "The answer went wrong");
                    fight.player.setHealth(fight.player.getMaxHealth());
                    fight.player.snapTo(onOldLine[0]);
                })
                .thenIdle(LongThunder.GALE.active())
                .thenExecute(() -> {
                    fight.assertUnhurt("No lightning without a line");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void divesIntoTheFloorAndSticks(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.DIVE, 3, 0))
                .thenIdle(LongThunder.DIVE.windUp() - 1)
                .thenExecute(() -> helper.assertTrue(fight.boss.getY() > fight.at(0, 0).y + 3, "It dives from above"))
                .thenIdle(LongThunder.DIVE.active() + 3)
                .thenExecute(() -> {
                    Vec3 stuck = fight.boss.position();
                    helper.assertTrue(stuck.distanceTo(fight.at(3, 2)) < 0.7, "It sticks behind its victim, not at " + stuck.subtract(fight.at(0, 0)));
                    helper.assertFalse(fight.boss.isFlying(), "It stands");
                })
                .thenIdle(LongThunder.DIVE.recovery() - 6)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.currentAttack() == LongThunder.DIVE, "It can be hit for a while");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void galePushesEveryoneTheSameWay(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Villager villager = EntityTypes.VILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.GALE, 3, 0))
                .thenIdle(LongThunder.GALE.windUp() - 2)
                .thenExecute(() -> {
                    fight.player.setDeltaMovement(Vec3.ZERO);
                    fight.player.snapTo(fight.at(-5, -10));
                    villager.setNoAi(true);
                    villager.snapTo(fight.at(5, 0));
                    helper.getLevel().addFreshEntity(villager);
                })
                .thenIdle(4)
                .thenExecute(() -> {
                    helper.assertValueEqual(villager.getDeltaMovement().z, 0.0, "push on a villager");
                    Vec3 push = fight.player.getDeltaMovement();
                    helper.assertTrue(push.z > 0.4 && Math.abs(push.x) < 0.1, "Pushed along the wind, also behind the bird: " + push);
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void galeCarriesWhoeverStandsStill(GameTestHelper helper) {
        inTheGale(helper, 0, 4, 9);
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void walkingHoldsAgainstTheGale(GameTestHelper helper) {
        inTheGale(helper, 1, -1.5, 1.5);
    }

    /**
     * Moves the player as a client does: by the speed it was given, and by walking.
     *
     * @param walks 1 to walk straight against the wind, 0 to stand
     * @param least how far the wind has to carry the player
     * @param most  how far it may
     */
    private static void inTheGale(GameTestHelper helper, int walks, double least, double most) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(LongThunder.GALE, 3, 0);
                    // The wind blows to the south.
                    fight.player.setYRot(180);
                })
                .thenIdle(LongThunder.GALE.windUp())
                .thenExecuteFor(LongThunder.GALE.active(), () -> {
                    Vec3 before = fight.player.position();
                    fight.player.setOnGround(true);
                    fight.player.travel(new Vec3(0, 0, walks));
                    fight.player.setKnownMovement(fight.player.position().subtract(before));
                })
                .thenExecute(() -> {
                    double carried = fight.player.position().z - fight.at(0, 0).z;
                    helper.assertTrue(carried > least && carried < most, "The wind carried the player " + carried + " blocks");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void lightningDoesNothingElse(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        // Real lightning would change each of these from 3 blocks away.
        List<Mob> near = new ArrayList<>();
        ItemEntity item = new ItemEntity(helper.getLevel(), fight.at(6.4, 0).x, fight.at(6.4, 0).y, fight.at(6.4, 0).z, new ItemStack(Items.STICK));
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    double x = 2;
                    for (EntityType<? extends Mob> type : List.of(EntityTypes.CREEPER, EntityTypes.PIG, EntityTypes.VILLAGER)) {
                        Mob mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
                        mob.setNoAi(true);
                        mob.snapTo(fight.at(x++, 2.6));
                        near.add(mob);
                        helper.getLevel().addFreshEntity(mob);
                    }
                    helper.getLevel().addFreshEntity(item);
                    fight.attack(LongThunder.VOLLEY, 3, 0);
                })
                .thenIdle(LongThunder.VOLLEY.windUp() + 5)
                .thenExecute(() -> {
                    helper.assertTrue(fight.lost() > 0, "The bolt struck");
                    for (Mob mob : near) {
                        helper.assertTrue(mob.isAlive() && mob.getHealth() == mob.getMaxHealth() && !mob.isOnFire(), "Nothing happened to " + mob);
                    }
                    helper.assertFalse(((Creeper) near.getFirst()).isPowered(), "The creeper isn't charged");
                    helper.assertTrue(item.isAlive(), "The item in the ring is still there");
                    for (int x = 1; x <= 8; x++) {
                        for (int z = -2; z <= 2; z++) {
                            BlockPos floor = BlockPos.containing(fight.at(x, z)).below();
                            helper.assertTrue(helper.getLevel().getBlockState(floor.above()).isAir(), "No fire");
                            helper.assertFalse(helper.getLevel().getBlockState(floor).isAir(), "No hole");
                        }
                    }
                    near.forEach(Mob::discard);
                    item.discard();
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void spokesHurtOnlyOnTheirLines(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.SPOKES, 0, 8))
                .thenIdle(LongThunder.SPOKES.windUp() - 2)
                .thenExecute(() -> {
                    List<FloorLine> lines = fight.all(FloorLine.class);
                    helper.assertValueEqual(lines.size(), 6, "lines");
                    helper.assertTrue(fight.boss.position().distanceTo(fight.at(0, 0)) < 3, "It stands at the middle");
                    fight.player.snapTo(fight.onSpoke(30));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    fight.assertUnhurt("Between two lines is safe");
                    fight.player.snapTo(fight.onSpoke(0));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), LongThunder.SPOKES.damage(), "damage on a line");
                    fight.player.setHealth(fight.player.getMaxHealth());
                    fight.player.damageCooldownTime = 0;
                })
                .thenIdle(5)
                .thenExecute(() -> fight.assertUnhurt("Only once"))
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(fight.all(FloorLine.class).isEmpty(), "The lines go away");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void ballsFollowAndHit(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.BALLS, 3, 0))
                .thenIdle(LongThunder.BALLS.windUp() + 2)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.all(BallLightning.class).size(), 2, "balls");
                    fight.player.snapTo(fight.at(5, 0));
                })
                .thenIdle(LongThunder.BALLS.active())
                .thenExecute(() -> {
                    helper.assertTrue(fight.lost() >= LongThunder.BALLS.damage(), "They find the player");
                    helper.assertTrue(fight.all(BallLightning.class).isEmpty(), "Nothing of them is left");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 300)
    public void aRaisedRodCatchesABall(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        // Rod 3 stands at 6, 6, on the way to the player.
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    fight.attack(LongThunder.BALLS, 7.5, 9.5);
                    fight.use(3);
                })
                .thenWaitUntil(() -> helper.assertValueEqual(fight.all(BallLightning.class).size(), 2, "balls"))
                .thenWaitUntil(() -> helper.assertValueEqual(fight.all(BallLightning.class).size(), 1, "balls after one was caught"))
                .thenExecute(() -> {
                    fight.assertUnhurt("The rod took it");
                    helper.assertFalse(fight.isRaised(3), "The rod goes down");
                    fight.use(3);
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.all(BallLightning.class).isEmpty(), "The second one is caught too"))
                .thenExecute(() -> {
                    fight.assertUnhurt("The rod took both");
                    helper.assertTrue(fight.boss.currentAttack() == null, "The attack ends with its last ball");
                    fight.leave();
                })
                .thenSucceed();
    }

    // Its flight

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1700)
    public void neverLeavesAndNeverStaysOutOfReach(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        fight.player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4));
        int[] inTheAir = {0, 0};
        // How many there were, and whether one is just being answered.
        int[] songs = {0, 0};
        Vec3[] corners = {fight.at(13, 13), fight.at(-13, -13), fight.at(13, -13), fight.at(-13, 13)};
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecuteFor(1500, () -> {
                    if (helper.getTick() % 100 == 0) {
                        // As far from it as one can get.
                        fight.player.snapTo(corners[(int) helper.getTick() / 100 % 4]);
                    }
                    Vec3 at = fight.boss.position().subtract(fight.at(0, 0));
                    helper.assertTrue(Math.abs(at.x) < 14 && Math.abs(at.z) < 14 && at.y > -0.1 && at.y < 6, "It stays in its arena, not at " + at);
                    inTheAir[0] = fight.boss.isFlying() ? inTheAir[0] + 1 : 0;
                    inTheAir[1] = Math.max(inTheAir[1], inTheAir[0]);
                    int answering = fight.boss.song().isAnswering() ? 1 : 0;
                    songs[0] += Math.max(0, answering - songs[1]);
                    songs[1] = answering;
                    // The longest is a flight, then a dive or a song.
                    helper.assertTrue(inTheAir[0] < 240, "It has been out of reach for " + inTheAir[0] + " ticks");
                })
                .thenExecute(() -> {
                    helper.assertTrue(inTheAir[1] > 20, "It does fly");
                    helper.assertTrue(songs[0] >= 2, "It sings again when nobody answers");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void nobodyStaysOnTheWall(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        // On its outer edge.
        fight.player.snapTo(fight.at(0, 15.7).add(0, 4, 0));
        helper.startSequence()
                .thenIdle(6)
                .thenExecute(() -> {
                    Vec3 push = fight.player.getDeltaMovement();
                    helper.assertTrue(push.z < -0.2 && push.y < 0, "The storm throws them back: " + push);
                    fight.leave();
                })
                .thenSucceed();
    }

    // Its phases

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 200)
    public void itsLightningEndsWithTheAttack(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(LongThunder.SPOKES, 3, 0))
                .thenIdle(LongThunder.SPOKES.windUp() + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.all(ArenaThing.class).size(), 6, "lines");
                    // The next phase interrupts it, as its death does.
                    fight.lossFrom(10000);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertTrue(fight.all(ArenaThing.class).isEmpty(), "Nothing of its lightning is left");
                    fight.leave();
                })
                .thenSucceed();
    }

    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 1500)
    public void theSongGrowsWithEveryPhase(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.lossFrom(10000))
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.boss.song().begin(helper.getLevel()))
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The song of phase 2"))
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.song().notes().size(), 4, "notes in phase 2");
                    fight.lossFrom(10000);
                })
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> {
                    helper.assertTrue(fight.boss.song().notes().isEmpty(), "The old song is over");
                    fight.boss.song().begin(helper.getLevel());
                })
                .thenWaitUntil(() -> helper.assertTrue(fight.boss.song().isAnswering(), "The song of phase 3"))
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.boss.song().notes().size(), 5, "notes in phase 3");
                    fight.leave();
                })
                .thenSucceed();
    }

    /** A command can put one anywhere. That once stopped the whole game as soon as it attacked. */
    @GameTest(structure = BossTests.STRUCTURE, maxTicks = 800)
    public void fightsWithoutAnArenaOfItsOwn(GameTestHelper helper) {
        // The room is only there to stand in. Its lectern knows nothing of this one.
        ArenaLecternBlockEntity lectern = BossTests.arena(helper, LongThunderModule.TYPE);
        ServerPlayer player = BossTests.playerIn(helper, lectern);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4));
        LongThunder boss = LongThunderModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        boss.snapTo(lectern.arena().standAt(0, 1, -5));
        helper.getLevel().addFreshEntity(boss);
        GameTestSequence fight = helper.startSequence();
        for (Attack attack : List.of(LongThunder.VOLLEY, LongThunder.DIVE, LongThunder.GALE, LongThunder.SPOKES, LongThunder.BALLS)) {
            fight.thenExecute(() -> {
                boss.setTarget(player);
                Poses.attack(boss, attack);
            }).thenIdle(attack.length() + 1);
        }
        fight.thenExecute(() -> {
            helper.assertTrue(boss.isAlive(), "It is still there");
            boss.discard();
            BossTests.leave(player, lectern);
        }).thenSucceed();
    }

    // The power

    @GameTest(environment = "spellbeasts_test:rain", maxTicks = 200, skyAccess = true)
    public void leapsIntoTheSkyInRain(GameTestHelper helper) {
        Fixtures.floor(helper);
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        BeastItems.put(chestplate, new BoundBeast(StormheronModule.TYPE.id(), BoundBeast.MAX_LEVEL, true));
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        helper.startSequence()
                // The light of the sky needs a moment to come down into a new test.
                .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().canSeeSky(player.blockPosition()), "The sky is open"))
                .thenExecute(() -> {
                    helper.setBiome(Biomes.DESERT);
                    helper.getLevel().setRainLevel(1);
                    helper.assertFalse(leaps(player, true), "Not where it never rains");
                    helper.setBiome(Biomes.PLAINS);
                    helper.getLevel().setRainLevel(0);
                    helper.assertFalse(leaps(player, true), "Not in dry weather");
                    helper.getLevel().setRainLevel(1);
                    helper.assertFalse(leaps(player, false), "Not without sneaking");
                    helper.assertTrue(leaps(player, true), "It leaps");
                    player.causeFallDamage(40, 1, player.damageSources().fall());
                    helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after landing");
                    helper.assertFalse(leaps(player, true), "Not again at once");
                    player.causeFallDamage(10, 1, player.damageSources().fall());
                    helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Only the landing after a leap is soft");
                })
                .thenIdle(SkyLeap.PAUSE + 1)
                .thenExecute(() -> {
                    helper.assertTrue(leaps(player, true), "Again after 5 seconds");
                    Fixtures.leave(player);
                })
                .thenSucceed();
    }

    /** Lets the player jump. @return whether it went much higher than a normal jump */
    private static boolean leaps(ServerPlayer player, boolean sneaking) {
        player.setDeltaMovement(Vec3.ZERO);
        player.setShiftKeyDown(sneaking);
        player.jumpFromGround();
        return player.getDeltaMovement().y > 1;
    }

    // Helpers

    /** It attacks a player at the first place, who goes to the second one when the marks no longer follow. */
    private static void attack(GameTestHelper helper, Attack attack, double x, double z, double dodgeX, double dodgeZ, boolean hits) {
        Fight fight = new Fight(helper);
        helper.startSequence()
                .thenIdle(BossTests.WAKING)
                .thenExecute(() -> fight.attack(attack, x, z))
                .thenIdle(attack.windUp() - 4)
                .thenExecute(() -> {
                    fight.assertUnhurt("Nothing hurts during the wind-up");
                    fight.player.snapTo(fight.at(dodgeX, dodgeZ));
                })
                .thenIdle(attack.active() + 5)
                .thenExecute(() -> {
                    helper.assertValueEqual(fight.lost(), hits ? attack.damage() : 0F, "damage of " + attack.name());
                    fight.leave();
                })
                .thenSucceed();
    }

    /** One player and Long Thunder, awake. */
    private static final class Fight {
        private final GameTestHelper helper;
        private final ArenaLecternBlockEntity lectern;
        private final ServerPlayer player;
        private final LongThunder boss;

        private Fight(GameTestHelper helper) {
            this.helper = helper;
            lectern = BossTests.arena(helper, LongThunderModule.TYPE);
            player = BossTests.playerIn(helper, lectern);
            boss = BossTests.wake(lectern, player);
        }

        /** A place on the floor, seen from the middle, with the door at plus z. */
        private Vec3 at(double x, double z) {
            return lectern.arena().standAt(0, 1, 0).add(x, 0, z);
        }

        /** Starts an attack on a player at this place, from the far side of the arena and past the lectern. */
        private void attack(Attack attack, double x, double z) {
            boss.snapTo(at(3, -7).x, at(3, -7).y, at(3, -7).z, 0, 0);
            boss.yBodyRot = 0;
            player.snapTo(at(x, z));
            boss.setTarget(player);
            Poses.attack(boss, attack);
        }

        /** 8 blocks from the middle, this many degrees to the side of a line. */
        private Vec3 onSpoke(float degrees) {
            FloorLine line = all(FloorLine.class).getFirst();
            return line.position().add(Vec3.directionFromRotation(0, line.getYRot() + degrees).scale(8));
        }

        private <T extends ArenaThing> List<T> all(Class<T> kind) {
            return helper.getLevel().getEntitiesOfClass(kind, AABB.of(lectern.arena().bounds()));
        }

        private void use(int rod) {
            use(player, rod);
        }

        private void use(ServerPlayer who, int rod) {
            BlockPos pos = LongThunderArena.rod(lectern.arena(), rod);
            who.gameMode.useItemOn(who, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        }

        private boolean isRaised(int rod) {
            return StormRodBlock.isRaised(helper.getLevel(), LongThunderArena.rod(lectern.arena(), rod));
        }

        /** The number of the cloud that is lit, or 0. */
        private int litCloud() {
            for (int number = 1; number <= LongThunderArena.RODS; number++) {
                if (helper.getLevel().getBlockState(LongThunderArena.cloud(lectern.arena(), number)).getOptionalValue(StormCloudBlock.LIT).orElse(false)) {
                    return number;
                }
            }
            return 0;
        }

        private float lossFrom(float damage) {
            float before = boss.getHealth();
            BossTests.hit(boss, player, damage);
            return before - boss.getHealth();
        }

        private float lost() {
            return player.getMaxHealth() - player.getHealth();
        }

        private void assertUnhurt(String message) {
            helper.assertValueEqual(lost(), 0F, message);
        }

        private void leave() {
            BossTests.leave(player, lectern);
        }
    }
}
