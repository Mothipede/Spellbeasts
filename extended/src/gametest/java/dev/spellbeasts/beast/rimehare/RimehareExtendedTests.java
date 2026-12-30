package dev.spellbeasts.beast.rimehare;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.test.Fixtures;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** What Extended adds to {@link RimehareTests}. */
public final class RimehareExtendedTests {
    @GameTest(structure = RimehareTests.ARENA, maxTicks = 100)
    public void asAHelperItSlowsYourTarget(GameTestHelper helper) {
        ServerPlayer player = RimehareTests.arena(helper);
        Zombie husk = helper.spawn(EntityTypes.HUSK, RimehareTests.CENTRE.add(0, 0, 4));
        husk.setTarget(player);
        Rimehare hare = RimehareModule.TYPE.entity().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        hare.snapTo(player.position().add(1, 0, 0));
        ExtendedBeast.of(hare).startHelping(player, 3, 400);
        helper.getLevel().addFreshEntity(hare);
        player.setLastHurtByMob(husk);
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.hasEffect(MobEffects.SLOWNESS), "The husk isn't slow yet");
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "It hasn't kicked yet");
            helper.assertTrue(RimehareTests.plates(helper).isEmpty(), "A helper lays no ice");
            hare.discard();
            Fixtures.leave(player);
        });
    }

    /** The test world stands still in the morning, so by day is what it can ask here. */
    @GameTest
    public void livesOnSnowAndByDayOnlyInIceCaves(GameTestHelper helper) {
        for (ResourceKey<Biome> key : List.of(Biomes.SNOWY_PLAINS, Biomes.FROZEN_RIVER, Biomes.DEEP_FROZEN_OCEAN, Biomes.ICE_CAVES)) {
            helper.assertTrue(biome(helper, key).is(RimehareModule.TYPE.biomes()), "Missing in " + key.identifier());
        }
        helper.assertFalse(biome(helper, Biomes.PLAINS).is(RimehareModule.TYPE.biomes()), "In the plains");
        ServerPlayer player = Fixtures.player(helper, Fixtures.MIDDLE);
        BlockPos pos = player.blockPosition();
        helper.setBiome(Biomes.SNOWY_PLAINS);
        helper.assertFalse(BeastTraits.of(RimehareModule.TYPE).spawns().fits(helper.getLevel(), pos, player), "By day on the surface");
        helper.setBiome(Biomes.ICE_CAVES);
        helper.assertTrue(BeastTraits.of(RimehareModule.TYPE).spawns().fits(helper.getLevel(), pos, player), "By day in an ice cave");
        Fixtures.leave(player);
        helper.succeed();
    }

    private static Holder<Biome> biome(GameTestHelper helper, ResourceKey<Biome> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key);
    }
}
