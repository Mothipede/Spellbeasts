package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** What Extended adds to {@link RattlequillTests}. */
public final class RattlequillExtendedTests {
    @GameTest(structure = RattlequillTests.ARENA, maxTicks = 200)
    public void asAHelperItShootsYourTargetAndLeavesNoQuills(GameTestHelper helper) {
        ServerPlayer player = RattlequillTests.arena(helper, RattlequillTests.CENTRE);
        Zombie husk = helper.spawn(EntityTypes.HUSK, RattlequillTests.CENTRE.add(0, 0, 7));
        husk.setTarget(player);
        Rattlequill beast = RattlequillModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        beast.snapTo(player.position().add(1, 0, 0));
        ExtendedBeast.of(beast).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(beast);
        player.setLastHurtByMob(husk);
        helper.onEachTick(() -> helper.assertTrue(RattlequillTests.quills(helper).stream().noneMatch(RattlequillSpine::isStanding), "A helper's quill stands"));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't hit yet");
            helper.assertValueEqual(beast.rows(), Rattlequill.ROWS, "rows of quills");
            beast.discard();
            Fixtures.leave(player);
        });
    }

    /** The test world stands still in the morning, so by day is all it can ask here. */
    @GameTest
    public void livesInDryLandsAndThinJunglesButNotByDay(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.SAVANNA, Biomes.WOODED_BADLANDS, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE)) {
            helper.assertTrue(livesIn(helper, key), "Missing in " + key.identifier());
        }
        helper.assertFalse(livesIn(helper, Biomes.PLAINS), "In the plains");
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        helper.setBiome(Biomes.SAVANNA);
        helper.assertFalse(BeastTraits.of(RattlequillModule.TYPE).spawns().fits(helper.getLevel(), player.blockPosition(), player), "By day");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static boolean livesIn(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).is(RattlequillModule.TYPE.biomes());
    }
}
