package dev.spellbeasts.vanillaboss;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.RuneItems;
import dev.spellbeasts.rune.Runes;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Ender Dragon and the Wither with their new attacks and prizes. Both reach far, so each test has a floor of its own
 * thousands of blocks from the other tests, or their players would be hit and rewarded too.
 */
public final class VanillaBossTests {
    private static final int Y = 200;
    private static final int HALF_FLOOR = 24;

    /** Makes a new floor and begins there once everything on it moves. That takes real time, which tests don't wait for by themselves. */
    private static void onFloor(GameTestHelper helper, int number, Consumer<Vec3> test) {
        Vec3 middle = floor(helper.getLevel(), number);
        helper.startSequence()
                .thenWaitUntil(() -> Fixtures.assertInTime(helper, isReady(helper.getLevel(), middle), "No land yet"))
                .thenExecute(() -> test.accept(middle));
    }

    /** Whether all of the floor's land is there. Bosses don't see a player who stands where it isn't yet. */
    private static boolean isReady(ServerLevel level, Vec3 middle) {
        BlockPos pos = BlockPos.containing(middle);
        return BlockPos.betweenClosedStream(-2, 0, -2, 2, 0, 2).allMatch(chunk ->
                level.isPositionEntityTicking(pos.offset(chunk.getX() * 16, 0, chunk.getZ() * 16)));
    }

    /** The middle of the floor, which stands high up with its land loaded. */
    private static Vec3 floor(ServerLevel level, int number) {
        int x = 20000 + number * 1000;
        for (int chunkX = -2; chunkX <= 2; chunkX++) {
            for (int chunkZ = -2; chunkZ <= 2; chunkZ++) {
                level.setChunkForced((x >> 4) + chunkX, chunkZ, true);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(x - HALF_FLOOR, Y - 1, -HALF_FLOOR, x + HALF_FLOOR, Y - 1, HALF_FLOOR)) {
            level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 2);
        }
        return new Vec3(x + 0.5, Y, 0.5);
    }

    private static ServerPlayer player(ServerLevel level, Vec3 at) {
        ServerPlayer player = Fixtures.player(level, at, new GameProfile(UUID.randomUUID(), "tester"));
        player.setOnGround(true);
        return player;
    }

    /** One that only does what it is told. */
    private static EnderDragon dragon(ServerLevel level, Vec3 at) {
        EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, level);
        dragon.setNoAi(true);
        dragon.snapTo(at);
        level.addFreshEntity(dragon);
        return dragon;
    }

    private static WitherBoss wither(ServerLevel level, Vec3 at) {
        WitherBoss wither = new WitherBoss(EntityTypes.WITHER, level);
        wither.removeFreeWill();
        wither.snapTo(at);
        level.addFreshEntity(wither);
        return wither;
    }

    /** Its two small heads shoot by themselves now and then, which would hurt whoever a test wants to see unhurt. */
    private static void withoutSkulls(GameTestHelper helper, WitherBoss wither) {
        helper.onEachTick(() -> skulls(wither).forEach(Entity::discard));
    }

    private static List<WitherSkull> skulls(WitherBoss wither) {
        return wither.level().getEntitiesOfClass(WitherSkull.class, wither.getBoundingBox().inflate(30));
    }

    private static void end(GameTestHelper helper, Entity boss, ServerPlayer... players) {
        ServerLevel level = helper.getLevel();
        level.getEntitiesOfClass(Entity.class, new AABB(boss.blockPosition()).inflate(80), entity -> entity instanceof Mob).forEach(Entity::discard);
        boss.discard();
        for (ServerPlayer player : players) {
            Fixtures.leave(player);
        }
        helper.succeed();
    }

    private static ItemStack runedSword(ServerPlayer player) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        var sharpness = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
        sword.enchant(sharpness, 1);
        Runes.apply(sword);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return sword;
    }

    private static int sharpness(ServerPlayer player, ItemStack sword) {
        return EnchantmentHelper.getEnchantmentsForCrafting(sword)
                .getLevel(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS));
    }

    private static void check(GameTestHelper helper, boolean isTrue, String otherwise) {
        helper.assertTrue(isTrue, otherwise);
    }

    @GameTest(maxTicks = 600)
    public void theyHaveMoreHealth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 0, middle -> {
            EnderDragon dragon = dragon(level, middle.add(0, 20, 0));
            WitherBoss wither = new WitherBoss(EntityTypes.WITHER, level);
            wither.removeFreeWill();
            wither.snapTo(middle);
            // As when it is built out of soul sand.
            wither.makeInvulnerable();
            level.addFreshEntity(wither);
            check(helper, dragon.getMaxHealth() == 400 && dragon.getHealth() == 400, "The dragon has " + dragon.getHealth());
            check(helper, wither.getMaxHealth() == 450 && Math.abs(wither.getHealth() - 150) < 1, "The Wither starts with " + wither.getHealth());
            helper.runAfterDelay(240, () -> {
                check(helper, wither.getHealth() == 450, "After growing the Wither has " + wither.getHealth());
                dragon.discard();
                end(helper, wither);
            });
        });
    }

    @GameTest(environment = "spellbeasts_test:normal", maxTicks = 600)
    public void theirOrdinaryBlowsHurtMore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 1, middle -> {
            EnderDragon dragon = dragon(level, middle.add(0, 30, 0));
            ServerPlayer player = player(level, middle);
            player.hurtServer(level, level.damageSources().mobAttack(dragon), 8);
            check(helper, player.getHealth() == 10, "A blow of 8 should do 10, health is " + player.getHealth());
            end(helper, dragon, player);
        });
    }

    /** One stands still, one steps out of the ring. */
    @GameTest(maxTicks = 600)
    public void theRainHitsOnlyWhoStaysInTheRing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 2, middle -> {
            EnderDragon dragon = dragon(level, middle.add(0, 30, 0));
            ServerPlayer stays = player(level, middle);
            ServerPlayer leaves = player(level, middle.add(10, 0, 0));
            VanillaBossModule.attacks(dragon).start(DragonAttacks.Kind.RAIN);
            // The last wave has been aimed by tick 26, and the first falls at 28.
            helper.runAfterDelay(27, () -> {
                check(helper, stays.getHealth() == 20, "It must not fall this early");
                leaves.snapTo(middle.add(10, 0, 4));
            });
            helper.runAfterDelay(90, () -> {
                check(helper, stays.getHealth() < 20, "Whoever stays should be hurt");
                check(helper, leaves.getHealth() == 20, "Whoever left should not be hurt, health is " + leaves.getHealth());
                check(helper, VanillaBossModule.attacks(dragon).current() == null, "It should be over");
                end(helper, dragon, stays, leaves);
            });
        });
    }

    /** One stands on the ground, one is in the air when it comes. */
    @GameTest(maxTicks = 600)
    public void theGustPassesUnderWhoJumps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 3, middle -> {
            EnderDragon dragon = dragon(level, middle);
            ServerPlayer stands = player(level, middle.add(0, 0, 14));
            ServerPlayer jumps = player(level, middle.add(0, 0, -14));
            jumps.setOnGround(false);
            VanillaBossModule.attacks(dragon).start(DragonAttacks.Kind.GUST);
            helper.runAfterDelay(24, () -> check(helper, stands.getHealth() == 20, "It must not come this early"));
            helper.runAfterDelay(80, () -> {
                check(helper, stands.getHealth() < 20, "Whoever stands should be hurt");
                check(helper, jumps.getHealth() == 20, "Whoever jumps should not be hurt");
                check(helper, stands.getDeltaMovement().horizontalDistance() > 0.3, "Whoever stands should be thrown");
                end(helper, dragon, stands, jumps);
            });
        });
    }

    /** Armour doesn't help against the fall, Feather Falling does. */
    @GameTest(maxTicks = 600)
    public void theFallAfterTheGustHurts(GameTestHelper helper) {
        fallAfterTheGust(helper, 11, 15, 12);
    }

    @GameTest(environment = "spellbeasts_test:normal", maxTicks = 600)
    public void theFallAfterTheGustHurtsLessOnNormal(GameTestHelper helper) {
        fallAfterTheGust(helper, 13, 12.5, 9);
    }

    private static void fallAfterTheGust(GameTestHelper helper, int number, double height, float damage) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, number, middle -> {
            EnderDragon dragon = dragon(level, middle);
            ServerPlayer plain = player(level, middle.add(0, 0, 12));
            ServerPlayer feather = player(level, middle.add(0, 0, -12));
            ItemStack boots = new ItemStack(Items.NETHERITE_BOOTS);
            plain.setItemSlot(EquipmentSlot.FEET, boots.copy());
            boots.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FEATHER_FALLING), 4);
            feather.setItemSlot(EquipmentSlot.FEET, boots);
            double[] top = {0};
            float[] fall = {0, 0};
            List<ServerPlayer> both = List.of(plain, feather);
            List<Legs> legs = both.stream().map(Legs::new).toList();
            both.forEach(player -> {
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                player.setHealth(100);
            });
            VanillaBossModule.attacks(dragon).start(DragonAttacks.Kind.GUST);
            helper.onEachTick(() -> {
                for (int i = 0; i < 2; i++) {
                    ServerPlayer player = both.get(i);
                    player.doTick();
                    legs.get(i).drift();
                    float before = player.getHealth();
                    legs.get(i).walkTo(player.position(), 0, false);
                    fall[i] += before - player.getHealth();
                    top[0] = Math.max(top[0], player.getY() - middle.y);
                }
            });
            helper.runAfterDelay(120, () -> {
                check(helper, Math.abs(top[0] - height) < 1, "It should throw them about " + height + " blocks up, not " + top[0]);
                check(helper, Math.abs(fall[0] - damage) <= 1, "The fall should take about " + damage + ", not " + fall[0]);
                check(helper, fall[1] > 0 && fall[1] < damage * 0.6, "With Feather Falling it should take about half, not " + fall[1]);
                end(helper, dragon, plain, feather);
            });
        });
    }

    @GameTest(maxTicks = 600)
    public void theDashGoesThroughWhoStaysInLine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 4, middle -> {
            WitherBoss wither = wither(level, middle);
            ServerPlayer target = player(level, middle.add(0, 0, 10));
            ServerPlayer beside = player(level, middle.add(6, 0, 10));
            BlockPos wall = BlockPos.containing(middle.add(0, 1, 6));
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
            wither.setTarget(target);
            withoutSkulls(helper, wither);
            VanillaBossModule.attacks(wither).start(WitherAttacks.Kind.DASH);
            helper.runAfterDelay(25, () -> {
                check(helper, target.getHealth() == 20, "It must not come this early");
                check(helper, wither.position().distanceTo(middle) < 1.5, "It should hold still while it winds up");
            });
            helper.runAfterDelay(50, () -> {
                check(helper, target.getHealth() < 10, "The dash should hurt, health is " + target.getHealth());
                check(helper, beside.getHealth() == 20, "Whoever stands beside its way should not be hurt");
                check(helper, wither.getZ() > 12, "It should have gone through, but is at " + wither.position().subtract(middle));
                check(helper, level.getBlockState(wall).isAir(), "The wall should be broken");
                end(helper, wither, target, beside);
            });
        });
    }

    @GameTest(maxTicks = 600)
    public void aFanHasFiveSkulls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 5, middle -> {
            WitherBoss wither = wither(level, middle);
            ServerPlayer target = player(level, middle.add(0, 0, 20));
            wither.setTarget(target);
            VanillaBossModule.attacks(wither).start(WitherAttacks.Kind.FAN);
            helper.runAfterDelay(18, () -> skulls(wither).forEach(Entity::discard));
            helper.runAfterDelay(22, () -> {
                int skulls = skulls(wither).size();
                // Its two small heads may have shot as well.
                check(helper, skulls >= 5 && skulls <= 7, "Skulls: " + skulls);
                skulls(wither).forEach(Entity::discard);
                end(helper, wither, target);
            });
        });
    }

    /** At half health it calls its skeletons. */
    @GameTest(maxTicks = 600)
    public void gravesWitherAndSkeletonsCome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 6, middle -> {
            WitherBoss wither = wither(level, middle);
            ServerPlayer target = player(level, middle.add(0, 0, 16));
            ServerPlayer leaves = player(level, middle.add(12, 0, 12));
            wither.setTarget(target);
            wither.setHealth(190);
            withoutSkulls(helper, wither);
            VanillaBossModule.attacks(wither).start(WitherAttacks.Kind.GRAVES);
            AABB around = new AABB(BlockPos.containing(middle)).inflate(20);
            helper.runAfterDelay(21, () -> {
                var skeletons = level.getEntitiesOfClass(Mob.class, around, mob -> mob.is(EntityTypes.WITHER_SKELETON));
                check(helper, skeletons.size() == 3, "Skeletons: " + skeletons.size());
                skeletons.forEach(Entity::discard);
            });
            helper.runAfterDelay(20, () -> {
                check(helper, target.getHealth() == 20, "It must not come this early");
                leaves.snapTo(middle.add(12, 0, 19));
            });
            // The ones that follow the player there open later than this.
            helper.runAfterDelay(36, () -> {
                check(helper, target.hasEffect(MobEffects.WITHER), "Whoever stays should wither");
                check(helper, leaves.getHealth() == 20, "Whoever left should not be hurt");
                check(helper, level.getEntitiesOfClass(Mob.class, around, mob -> mob.is(EntityTypes.WITHER_SKELETON)).isEmpty(),
                        "No new ones should come this early");
                end(helper, wither, target, leaves);
            });
        });
    }

    /** One of the three is left out of its reach, which counts like one that is dead. */
    @GameTest(maxTicks = 1600)
    public void newSkeletonsComeHalfAMinuteAfterTheLast(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 12, middle -> {
            WitherBoss wither = wither(level, middle);
            ServerPlayer target = player(level, middle.add(0, 0, 10));
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            wither.setTarget(target);
            withoutSkulls(helper, wither);
            helper.onEachTick(() -> {
                // It heals by itself, and above half health it calls nobody.
                wither.setHealth(200);
                target.setHealth(1000);
                wither.snapTo(middle);
            });
            int alive = 800;
            helper.runAfterDelay(alive, () -> {
                List<WitherSkeleton> skeletons = skeletons(wither);
                check(helper, skeletons.size() == 3, "None should come while the first three are there, but there are " + skeletons.size());
                skeletons.getFirst().setNoAi(true);
                skeletons.getFirst().setNoGravity(true);
                skeletons.getFirst().snapTo(middle.add(-44, 0, 0));
                skeletons.stream().skip(1).forEach(skeleton -> skeleton.kill(level));
            });
            helper.runAfterDelay(alive + 580, () -> check(helper, skeletons(wither).isEmpty(), "No new ones should come before half a minute has passed"));
            helper.runAfterDelay(alive + 660, () -> {
                check(helper, skeletons(wither).size() == 3, "Three new ones should have come, not " + skeletons(wither).size());
                end(helper, wither, target);
            });
        });
    }

    private static List<WitherSkeleton> skeletons(WitherBoss wither) {
        return wither.level().getEntitiesOfClass(WitherSkeleton.class, wither.getBoundingBox().inflate(35), Entity::isAlive);
    }

    @GameTest(maxTicks = 600)
    public void theDragonRaisesTwoLevelsThenOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 7, middle -> {
            ServerPlayer player = player(level, middle);
            // A win without anything to raise doesn't use up the first time.
            dragon(level, middle.add(0, 20, 0)).setHealth(0);
            ItemStack[] sword = new ItemStack[1];
            helper.runAfterDelay(5, () -> {
                sword[0] = runedSword(player);
                dragon(level, middle.add(0, 20, 0)).setHealth(0);
            });
            helper.runAfterDelay(10, () -> {
                check(helper, sharpness(player, sword[0]) == 3, "The first win should make it III, it is " + sharpness(player, sword[0]));
                dragon(level, middle.add(0, 20, 0)).setHealth(0);
            });
            helper.runAfterDelay(15, () -> {
                check(helper, sharpness(player, sword[0]) == 4, "The next win should make it IV, it is " + sharpness(player, sword[0]));
                end(helper, dragon(level, middle), player);
            });
        });
    }

    @GameTest(maxTicks = 600)
    public void theWitherRaisesOnceThenGivesRunes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 8, middle -> {
            ServerPlayer player = player(level, middle);
            ItemStack sword = runedSword(player);
            WitherBoss first = wither(level, middle.add(5, 0, 0));
            first.hurtServer(level, level.damageSources().playerAttack(player), 10000);
            check(helper, sharpness(player, sword) == 2, "The first win should make it II, it is " + sharpness(player, sword));
            check(helper, player.getInventory().countItem(RuneItems.RUNE) == 0, "No runes the first time");
            WitherBoss second = wither(level, middle.add(5, 0, 0));
            second.hurtServer(level, level.damageSources().playerAttack(player), 10000);
            check(helper, sharpness(player, sword) == 2, "The second win should raise nothing");
            check(helper, player.getInventory().countItem(RuneItems.RUNE) == 3, "The second win should give 3 runes");
            first.discard();
            end(helper, second, player);
        });
    }

    @GameTest(environment = "spellbeasts_test:normal", maxTicks = 600)
    public void theSettingLeavesThemAsTheyWere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        onFloor(helper, 9, middle -> {
            // Nothing else runs between these two lines, so no other test notices.
            SpellbeastsConfig.get().strongerWither = false;
            WitherBoss wither = wither(level, middle);
            ServerPlayer player = player(level, middle.add(0, 0, 5));
            player.hurtServer(level, level.damageSources().mobAttack(wither), 8);
            SpellbeastsConfig.get().strongerWither = true;
            check(helper, wither.getMaxHealth() == 300, "It should have 300, not " + wither.getMaxHealth());
            check(helper, player.getHealth() == 12, "A blow of 8 should do 8");
            end(helper, wither, player);
        });
    }

    /**
     * A real fight on the End island, from the dragon's first breath. The player can't die, stands near the portal and does
     * nothing. Every new attack has to come by itself, and the dive has to arrive.
     */
    @GameTest(maxTicks = 30000)
    public void aRealFightHasAllOfThem(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        ServerPlayer player = player(end, new Vec3(12.5, 100, 0.5));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        Set<DragonAttacks.Kind> seen = EnumSet.noneOf(DragonAttacks.Kind.class);
        double[] nearest = {1000};
        helper.onEachTick(() -> {
            var dragons = end.getDragons();
            if (dragons.isEmpty()) {
                return;
            }
            EnderDragon dragon = dragons.getFirst();
            Vec3 ground = Vec3.atBottomCenterOf(end.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(12, 0, 0)));
            player.snapTo(ground);
            player.setOnGround(true);
            player.setHealth(1000);
            player.damageCooldownTime = 0;
            DragonAttacks.Kind kind = VanillaBossModule.attacks(dragon).current();
            if (kind != null) {
                seen.add(kind);
                if (dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.CHARGING_PLAYER) {
                    nearest[0] = Math.min(nearest[0], dragon.head.position().distanceTo(player.position()));
                }
            }
        });
        helper.succeedWhen(() -> {
            if (end.getDragons().isEmpty()) {
                // The island is made in the background, in real time.
                Fixtures.assertInTime(helper, false, "No dragon yet");
            }
            check(helper, seen.size() == 3 && nearest[0] < 4, "Seen " + seen + ", nearest dive " + nearest[0]);
            Fixtures.leave(player);
        });
    }
}
