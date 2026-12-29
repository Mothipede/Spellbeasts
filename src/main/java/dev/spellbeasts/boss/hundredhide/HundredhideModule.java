package dev.spellbeasts.boss.hundredhide;

import dev.spellbeasts.Spellbeasts;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;

/** Hundredhide, the first beast, with its arena on the Blank Page and the stands for the four keys that wake it. */
public final class HundredhideModule {
    static final SoundEvent RUSTLE = ModSounds.register("boss.hundredhide.rustle");
    static final SoundEvent HURT = ModSounds.register("boss.hundredhide.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.hundredhide.death");
    /** It folds into another shape. */
    static final SoundEvent FOLD = ModSounds.register("boss.hundredhide.fold");
    static final SoundEvent CROUCH = ModSounds.register("boss.hundredhide.crouch");
    static final SoundEvent LEAP = ModSounds.register("boss.hundredhide.leap");
    static final SoundEvent LAND = ModSounds.register("boss.hundredhide.land");
    static final SoundEvent SWIPE = ModSounds.register("boss.hundredhide.swipe");
    /** The tortoise rises for a stamp or opens its shell. */
    static final SoundEvent REAR = ModSounds.register("boss.hundredhide.rear");
    static final SoundEvent STAMP = ModSounds.register("boss.hundredhide.stamp");
    static final SoundEvent SLAM = ModSounds.register("boss.hundredhide.slam");
    static final SoundEvent RATTLE = ModSounds.register("boss.hundredhide.rattle");
    static final SoundEvent THROW = ModSounds.register("boss.hundredhide.throw");
    /** A quill goes into the floor. */
    static final SoundEvent STICK = ModSounds.register("boss.hundredhide.stick");
    /** Strips of the floor fill with ink. */
    static final SoundEvent DRAW = ModSounds.register("boss.hundredhide.draw");
    /** They snap shut. */
    static final SoundEvent SNAP = ModSounds.register("boss.hundredhide.snap");
    /** Its paper gets wet. */
    static final SoundEvent SOAK = ModSounds.register("boss.hundredhide.soak");
    static final SoundEvent KEY_IN = ModSounds.register("boss.hundredhide.key_in");
    /** The weapon that kills it can hold every beast from now on. */
    static final SoundEvent EVERY_HIDE = ModSounds.register("power.hundredhide.every_hide");

    static final Block INK_POOL = registerBlock("ink_pool", InkPoolBlock::new,
            // Wading through it is the price for luring the wolf in.
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(BlockSoundSets.SLIME_BLOCK).speedFactor(0.6F));
    static final Block KEY_STAND = registerBlock("key_stand", KeyStandBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).sound(BlockSoundSets.WOOD).noOcclusion()
                    .lightLevel(state -> state.getValue(KeyStandBlock.KEY) > 0 ? 9 : 0));

    public static final EntityType<InkMark> MARK = registerThing("ink_mark", InkMark::new, 0.1F);
    public static final EntityType<Quill> QUILL = registerThing("quill", Quill::new, 0.4F);

    public static final BossType<Hundredhide> TYPE = BossType.register("hundredhide", Hundredhide::new,
            Hundredhide.Shape.WOLF.width, Hundredhide.Shape.WOLF.height, Boss.attributes(1000, Hundredhide.Shape.WOLF.speed),
            Hundredhide.ATTACKS, null, new HundredhideArena(), SoundEvents.MUSIC_DISC_OTHERSIDE, BossEvent.BossBarColor.PURPLE);

    static final StructureType<HundredhideStructure> STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
            Spellbeasts.id("hundredhide_arena"), () -> HundredhideStructure.CODEC);
    static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
            Spellbeasts.id("hundredhide_arena"), (StructurePieceType.ContextlessType) HundredhidePiece::new);

    /** Nobody can break them, because a stand holds something that took four bosses to earn. */
    private static Block registerBlock(String path, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.strength(-1, 3600000).noLootTable().setId(key)));
    }

    private static <T extends Entity> EntityType<T> registerThing(String path, EntityType.EntityFactory<T> factory, float size) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(path));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(size, size).noSave().noSummon().noLootTable().fireImmune()
                // Every tick, so that they move without jerks.
                .clientTrackingRange(4).updateInterval(1).build(key));
    }

    /** Loads this class, which registers everything above. */
    public static void register() {
    }

    private HundredhideModule() {
    }
}
