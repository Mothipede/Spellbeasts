package dev.spellbeasts.boss.longthunder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import java.util.function.Function;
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
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Long Thunder, the Elder of the Stormherons, with its arena. */
public final class LongThunderModule {
    static final SoundEvent CROAK = ModSounds.register("boss.long_thunder.croak");
    static final SoundEvent HURT = ModSounds.register("boss.long_thunder.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.long_thunder.death");
    static final SoundEvent ROAR = ModSounds.register("boss.long_thunder.roar");
    static final SoundEvent CALL = ModSounds.register("boss.long_thunder.call");
    static final SoundEvent FLAP = ModSounds.register("boss.long_thunder.flap");
    static final SoundEvent SCREECH = ModSounds.register("boss.long_thunder.screech");
    static final SoundEvent DIVE = ModSounds.register("boss.long_thunder.dive");
    /** Its beak goes into the floor. */
    static final SoundEvent STUCK = ModSounds.register("boss.long_thunder.stuck");
    static final SoundEvent INHALE = ModSounds.register("boss.long_thunder.inhale");
    static final SoundEvent GUST = ModSounds.register("boss.long_thunder.gust");
    static final SoundEvent CHARGE = ModSounds.register("boss.long_thunder.charge");
    /** A ball of lightning is near. */
    static final SoundEvent HUM = ModSounds.register("boss.long_thunder.hum");
    static final SoundEvent BURST = ModSounds.register("boss.long_thunder.burst");
    /** One note of the song, from a cloud or a rod. */
    static final SoundEvent NOTE = ModSounds.register("boss.long_thunder.note");
    /** The song is over, and the players may answer. */
    static final SoundEvent YOUR_TURN = ModSounds.register("boss.long_thunder.your_turn");
    static final SoundEvent WRONG = ModSounds.register("boss.long_thunder.wrong");
    /** A rod doesn't move while the clouds play. */
    static final SoundEvent ROD_STUCK = ModSounds.register("boss.long_thunder.rod_stuck");
    static final SoundEvent LEAP = ModSounds.register("power.long_thunder.leap");

    static final Block ROD = registerBlock("storm_rod", StormRodBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF_BRICKS)
            .noOcclusion().lightLevel(state -> state.getValue(StormRodBlock.RAISED) ? 10 : 0));
    static final Block CLOUD = registerBlock("storm_cloud", StormCloudBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.TUFF_BRICKS)
            .noCollision().noOcclusion().lightLevel(state -> state.getValue(StormCloudBlock.LIT) ? 15 : 0));

    public static final EntityType<StormLine> LINE = registerThing("storm_line", StormLine::new, 0.1F);
    public static final EntityType<BallLightning> BALL = registerThing("ball_lightning", BallLightning::new, 0.6F);

    public static final BossType<LongThunder> TYPE = BossType.register("long_thunder", LongThunder::new, 1.4F, 3.4F, Boss.attributes(500, 3.6),
            List.of(Boss.PHASE_CHANGE, LongThunder.VOLLEY, LongThunder.DIVE, LongThunder.GALE, LongThunder.SPOKES, LongThunder.BALLS),
            StormheronModule.TYPE, new LongThunderArena(), SoundEvents.MUSIC_DISC_CREATOR, BossEvent.BossBarColor.BLUE);

    private static Block registerBlock(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.noLootTable().setId(key)));
    }

    private static <T extends StormThing> EntityType<T> registerThing(String path, EntityType.EntityFactory<T> factory, float size) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(size, size).noSave().noSummon().noLootTable().fireImmune()
                // Every tick, so that it follows without jerks.
                .clientTrackingRange(4).updateInterval(1).build(key));
    }

    /** Loads this class, which registers the boss. */
    public static void register() {
    }

    private LongThunderModule() {
    }
}