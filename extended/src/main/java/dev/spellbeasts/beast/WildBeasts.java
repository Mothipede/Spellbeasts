package dev.spellbeasts.beast;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.mockmonkey.TroopTrees;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.quarrymole.MinedStone;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.util.Daytime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;

/** The {@link BeastTraits} of the beasts of Spellbeasts. The night hunters and the curse beasts have theirs in their own modules. */
public final class WildBeasts {
    /** The Quarrymole comes no higher than this. */
    private static final int MOLE_HIGHEST = 45;

    public static void register() {
        MinedStone.register();
        BeastTraits.add(EmberwolfModule.TYPE, wolf -> wolf.spawns((level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining())
                .bait(Items.MUTTON).sleepsAtSunrise());
        BeastTraits.add(HushmothModule.TYPE, moth -> moth.underground().spawns((level, pos, hunter) -> !isDeepInTheDark(level, pos))
                .bait(Items.SUGAR));
        BeastTraits.add(RazorbackModule.TYPE, boar -> boar.spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.APPLE).sleepsAtSunrise());
        BeastTraits.add(QuarrymoleModule.TYPE, mole -> mole.underground().spawns((level, pos, hunter) -> pos.getY() < MOLE_HIGHEST && (hunter == null || MinedStone.hasMinedEnough(hunter)))
                .bait(Items.POTATO));
        BeastTraits.add(StormheronModule.TYPE, heron -> heron.spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.isRaining())
                .bait(Items.COD).sleepsAtSunrise());
        BeastTraits.add(AnvilbackModule.TYPE, tortoise -> tortoise.noticesWithin(5)
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.CACTUS).sleepsAtSunrise());
        BeastTraits.add(MendingStagModule.TYPE, stag -> stag
                // Dusk to noon.
                .spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.SWEET_BERRIES).sleepsAtSunrise());
        BeastTraits.add(GoldwingModule.TYPE, magpie -> magpie.spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.GOLD_NUGGET).sleepsAtSunrise());
        BeastTraits.add(RimehareModule.TYPE, hare -> hare
                // In a cave of ice it makes no difference what time it is.
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.getBiome(pos).is(Biomes.ICE_CAVES))
                .bait(Items.CARROT).sleepsAtSunrise());
        BeastTraits.add(RiptailModule.TYPE, otter -> otter.swims().spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.SALMON));
        BeastTraits.add(LeadtoadModule.TYPE, toad -> toad.noticesWithin(10)
                // The Nether has neither night nor weather, so the biome is all that counts.
                .spawns((level, pos, hunter) -> true)
                .bait(Items.MAGMA_CREAM));
        BeastTraits.add(GravemareModule.TYPE, mare -> mare.spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.WHEAT));
        BeastTraits.add(RattlequillModule.TYPE, porcupine -> porcupine.spawns((level, pos, hunter) -> SpawnRule.isNight(level)));
        BeastTraits.add(MockmonkeyModule.TYPE, monkey -> monkey.spawns((level, pos, hunter) -> TroopTrees.standAround(level, pos))
                .bait(Items.MELON_SLICE));
        BeastTraits.add(KitefoxModule.TYPE, fox -> fox.spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.RABBIT));
        BeastTraits.add(NewtModule.TYPE, newt -> newt.noticesWithin(16));
    }

    /** Whether there is only deep dark around. The Hushmoth lives at the edges: a fight in the middle would always wake a Warden. */
    private static boolean isDeepInTheDark(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).is(Biomes.DEEP_DARK) && Direction.Plane.HORIZONTAL.stream()
                .allMatch(side -> level.getBiome(pos.relative(side, 24)).is(Biomes.DEEP_DARK));
    }

    private WildBeasts() {
    }
}
