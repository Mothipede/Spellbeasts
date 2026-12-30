package dev.spellbeasts.beast.goldwing;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModSounds;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The Goldwing: a magpie that steals, with its nest and its feathers. */
public final class GoldwingModule {
    static final int GOLD = 0xF5C63C;

    static final SoundEvent RATTLE = ModSounds.register("beast.goldwing.rattle");
    static final SoundEvent WINGS = ModSounds.register("beast.goldwing.wings");
    static final SoundEvent GLINT = ModSounds.register("beast.goldwing.glint");
    static final SoundEvent STEAL = ModSounds.register("beast.goldwing.steal");
    static final SoundEvent FEATHERS = ModSounds.register("beast.goldwing.feathers");
    /** Of a rare one, when it spins. */
    static final SoundEvent BLADES = ModSounds.register("beast.goldwing.blades");
    static final SoundEvent NEST = ModSounds.register("beast.goldwing.nest");
    static final SoundEvent HURT = ModSounds.register("beast.goldwing.hurt");
    static final SoundEvent DEATH = ModSounds.register("beast.goldwing.death");
    static final SoundEvent LUCK = ModSounds.register("power.goldwing");

    public static final BeastType<Goldwing> TYPE = BeastType.builder("goldwing", Goldwing::new)
            .size(1.1F, 1.5F).health(95).speed(3)
            .gives(BeastGroup.MOUNTAIN, Enchantments.FORTUNE, Enchantments.LOOTING)
            .power(new GoldwingPower())
            .color(GOLD)
            .attacks(Goldwing.SWOOP, Goldwing.FEATHERS, Goldwing.PECK, Goldwing.REAP, Goldwing.STORM, Goldwing.WHIRL)
            .rareAttacks(Goldwing.REAP, Goldwing.STORM, Goldwing.WHIRL).rareScale(1.5F)
            .spawns((level, pos, hunter) -> SpawnRule.isBetween(level, 12000, 6000))
            .bait(Items.GOLD_NUGGET).sleepsAtSunrise()
            .register();

    private static final ResourceKey<EntityType<?>> FEATHER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("gold_feather"));
    public static final EntityType<GoldFeather> FEATHER = Registry.register(BuiltInRegistries.ENTITY_TYPE, FEATHER_KEY,
            EntityType.Builder.<GoldFeather>of(GoldFeather::new, MobCategory.MISC).sized(0.3F, 0.3F).noSave().noSummon().noLootTable()
                    .clientTrackingRange(4).updateInterval(10).build(FEATHER_KEY));

    private static final ResourceKey<Block> NEST_KEY = ResourceKey.create(Registries.BLOCK, Spellbeasts.id("goldwing_nest"));
    public static final Block NEST_BLOCK = Registry.register(BuiltInRegistries.BLOCK, NEST_KEY, new GoldwingNest(BlockBehaviour.Properties.of()
            .setId(NEST_KEY).mapColor(MapColor.WOOD).strength(0.4F).sound(BlockSoundSets.AZALEA_LEAVES).noOcclusion().ignitedByLava()
            .pushReaction(PushReaction.IMMOVEABLE)));
    static final BlockEntityType<GoldwingNestEntity> NEST_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Spellbeasts.id("goldwing_nest"), new BlockEntityType<>(GoldwingNestEntity::new, Set.of(NEST_BLOCK)));
    private static final Item NEST_ITEM = ModItems.register("goldwing_nest", properties -> new BlockItem(NEST_BLOCK, properties),
            new Item.Properties().useBlockDescriptionPrefix());

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            if (SpellbeastsConfig.isExtended()) {
                output.accept(NEST_ITEM);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> Fetch.reserveDrops(dead));
    }

    private GoldwingModule() {
    }
}
