package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The Quiet One, the Elder of the Hushmoths, with its arena, its bells and its false moths. */
public final class TheQuietOneModule {
    static final SoundEvent HURT = ModSounds.register("boss.the_quiet_one.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.the_quiet_one.death");
    static final SoundEvent FLUTTER = ModSounds.register("boss.the_quiet_one.flutter");
    static final SoundEvent SWOOP = ModSounds.register("boss.the_quiet_one.swoop");
    static final SoundEvent HEARTBEAT = ModSounds.register("boss.the_quiet_one.heartbeat");
    static final SoundEvent CAUGHT = ModSounds.register("boss.the_quiet_one.caught");
    static final SoundEvent SNUFFED = ModSounds.register("boss.the_quiet_one.snuffed");
    static final SoundEvent LIT = ModSounds.register("boss.the_quiet_one.lit");
    static final SoundEvent BURST = ModSounds.register("boss.the_quiet_one.burst");
    static final SoundEvent BELL = ModSounds.register("boss.the_quiet_one.bell");
    static final SoundEvent DULL = ModSounds.register("boss.the_quiet_one.dull");
    static final SoundEvent FED = ModSounds.register("boss.the_quiet_one.fed");
    static final SoundEvent HUM = ModSounds.register("boss.the_quiet_one.hum");
    static final SoundEvent WRAP = ModSounds.register("boss.the_quiet_one.wrap");
    static final SoundEvent TEAR = ModSounds.register("boss.the_quiet_one.tear");

    static final Block BELL_BLOCK = registerBell();

    public static final EntityType<FalseMoth> FALSE_MOTH = registerFalseMoth();

    public static final BossType<TheQuietOne> TYPE = BossType.register("the_quiet_one", TheQuietOne::new, 1.6F, 1.4F, Boss.attributes(540, 5.5),
            List.of(Boss.PHASE_CHANGE, TheQuietOne.DUST_LINE, TheQuietOne.KISS, TheQuietOne.SNUFF, TheQuietOne.SILK, TheQuietOne.FALSE_MOTHS),
            HushmothModule.TYPE, new TheQuietOneArena(), SoundEvents.MUSIC_DISC_WARD, BossEvent.BossBarColor.WHITE);

    private static Block registerBell() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Spellbeasts.id("quiet_bell"));
        Block bell = Registry.register(BuiltInRegistries.BLOCK, key,
                new QuietBellBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BELL).noLootTable().setId(key)));
        BlockEntityTypes.BELL.addValidBlock(bell);
        return bell;
    }

    private static EntityType<FalseMoth> registerFalseMoth() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("false_moth"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(FalseMoth::new, MobCategory.MISC)
                .sized(1.6F, 1.4F).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers the boss. */
    public static void register() {
    }

    private TheQuietOneModule() {
    }
}
