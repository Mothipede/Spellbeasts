package dev.spellbeasts.beast;

import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.anvilback.AnvilbackPower;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfPower;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.goldwing.GoldwingPower;
import dev.spellbeasts.beast.gravemare.GravemareModule;
import dev.spellbeasts.beast.gravemare.GravemarePower;
import dev.spellbeasts.beast.hushmoth.Forgetting;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.hushmoth.HushmothPower;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import dev.spellbeasts.beast.kitefox.KitefoxPower;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.leadtoad.LeadtoadPower;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.mendingstag.MendingStagPower;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyPower;
import dev.spellbeasts.beast.newt.NewtModule;
import dev.spellbeasts.beast.quarrymole.MinedStone;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import dev.spellbeasts.beast.quarrymole.QuarrymolePower;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.rattlequill.RattlequillPower;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.razorback.RazorbackPower;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.rimehare.RimeharePower;
import dev.spellbeasts.beast.riptail.RiptailModule;
import dev.spellbeasts.beast.riptail.RiptailPower;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.beast.stormheron.StormheronPower;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.util.Daytime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;

/** The {@link BeastTraits} of the beasts of Spellbeasts. The night hunters have theirs in their own modules. */
public final class WildBeasts {
    /** The Quarrymole comes no higher than this. */
    private static final int MOLE_HIGHEST = 45;

    public static void register() {
        BeastEntity.STRONG_LANDS.add(BookwildModule.DIMENSION);
        EmberwolfPower.register();
        RimeharePower.registerEvents();
        MockmonkeyPower.register();
        GoldwingPower.register();
        Forgetting.register();
        MinedStone.register();
        BeastTraits.add(EmberwolfModule.TYPE, wolf -> wolf.power(new EmberwolfPower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level) && !level.isRaining())
                .bait(Items.MUTTON).sleepsAtSunrise());
        BeastTraits.add(HushmothModule.TYPE, moth -> moth.power(new HushmothPower())
                .underground().spawns((level, pos, hunter) -> !isDeepInTheDark(level, pos))
                .bait(Items.SUGAR));
        BeastTraits.add(RazorbackModule.TYPE, boar -> boar.power(new RazorbackPower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.APPLE).sleepsAtSunrise());
        BeastTraits.add(QuarrymoleModule.TYPE, mole -> mole.power(new QuarrymolePower())
                .underground().spawns((level, pos, hunter) -> pos.getY() < MOLE_HIGHEST && (hunter == null || MinedStone.hasMinedEnough(hunter)))
                .bait(Items.POTATO));
        BeastTraits.add(StormheronModule.TYPE, heron -> heron.power(new StormheronPower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.isRaining())
                .bait(Items.COD).sleepsAtSunrise());
        BeastTraits.add(AnvilbackModule.TYPE, tortoise -> tortoise.power(new AnvilbackPower()).noticesWithin(5)
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.CACTUS).sleepsAtSunrise());
        BeastTraits.add(MendingStagModule.TYPE, stag -> stag.power(new MendingStagPower())
                // Dusk to noon.
                .spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.SWEET_BERRIES).sleepsAtSunrise());
        BeastTraits.add(GoldwingModule.TYPE, magpie -> magpie.power(new GoldwingPower())
                .spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.GOLD_NUGGET).sleepsAtSunrise());
        BeastTraits.add(RimehareModule.TYPE, hare -> hare.power(new RimeharePower())
                // In a cave of ice it makes no difference what time it is.
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level) || level.getBiome(pos).is(Biomes.ICE_CAVES))
                .bait(Items.CARROT).sleepsAtSunrise());
        BeastTraits.add(RiptailModule.TYPE, otter -> otter.power(new RiptailPower())
                .swims().spawns((level, pos, hunter) -> Daytime.isBetween(level, 12000, 6000))
                .bait(Items.SALMON));
        BeastTraits.add(LeadtoadModule.TYPE, toad -> toad.power(new LeadtoadPower()).noticesWithin(10)
                // The Nether has neither night nor weather, so the biome is all that counts.
                .spawns((level, pos, hunter) -> true)
                .bait(Items.MAGMA_CREAM));
        BeastTraits.add(GravemareModule.TYPE, mare -> mare.power(new GravemarePower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
                .bait(Items.WHEAT));
        BeastTraits.add(RattlequillModule.TYPE, porcupine -> porcupine.power(new RattlequillPower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level)));
        BeastTraits.add(MockmonkeyModule.TYPE, monkey -> monkey.power(new MockmonkeyPower())
                .spawns((level, pos, hunter) -> MockmonkeyPower.isRoomForTroop(level, pos))
                .bait(Items.MELON_SLICE));
        BeastTraits.add(KitefoxModule.TYPE, fox -> fox.power(new KitefoxPower())
                .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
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
