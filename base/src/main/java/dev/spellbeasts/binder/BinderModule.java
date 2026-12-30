package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.Maker;
import dev.spellbeasts.util.ModEntities;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** The Binders: people in iron masks who want every beast in a book. */
public final class BinderModule {
    public static final Maker<Catcher> CATCHERS = new Maker<>(Catcher::new);
    public static final Maker<Keymaster> KEYMASTERS = new Maker<>(Keymaster::new);

    public static final EntityType<Catcher> CATCHER = binder("binder_catcher", CATCHERS, 0.6F, 1.95F, 45, 5, 0x8A2F2F);
    public static final EntityType<Guard> GUARD = binder("binder_warden", Guard::new, 0.7F, 1.95F, 66, 3, 0x9BA1A5);
    public static final EntityType<Scribe> SCRIBE = binder("binder_scribe", Scribe::new, 0.6F, 1.9F, 36, 3.9, 0xE8E0CC);
    public static final EntityType<Keymaster> KEYMASTER = binder("keymaster", KEYMASTERS, 0.8F, 2.4F, 140, 3.6, 0xB08D3C);
    public static final EntityType<InkShot> INK_SHOT = shot("ink_shot", InkShot::new);
    public static final EntityType<ChainHook> CHAIN_HOOK = shot("chain_hook", ChainHook::new);
    public static final EntityType<KeyShot> KEY_SHOT = shot("key_shot", KeyShot::new);

    public static final EntityType<KeyTrap> KEY_TRAP = ModEntities.fleeting("key_trap", KeyTrap::new, 0.5F, 0.5F, 4, 3);
    public static final Item CAGE_KEY = ModItems.register("cage_key", CageKey::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant());

    static final StructureType<BinderStructure> SITE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, Spellbeasts.id("binder_site"),
            () -> BinderStructure.CODEC);
    static final StructurePieceType CAMP_PIECE = piece("binder_camp", CampPiece::new);
    static final StructurePieceType HOLD_PIECE = piece("keymaster_hold", HoldPiece::new);

    /** @param health and speed in blocks a second, as in {@code docs/FIGHTS.md}, at level III */
    private static <T extends Binder> EntityType<T> binder(String path, EntityType.EntityFactory<T> factory, float width, float height,
                                                           double health, double speed, int eggColor) {
        EntityType<T> type = ModEntities.register(Spellbeasts.id(path), EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).eyeHeight(height * 0.88F).clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(type, Fighter.baseAttributes()
                .add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, Fighter.walkingSpeed(speed)));
        Item egg = ModItems.spawnEgg(path, type, eggColor);
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> output.accept(egg));
        return type;
    }

    private static <T extends BinderShot> EntityType<T> shot(String path, EntityType.EntityFactory<T> factory) {
        return ModEntities.fleeting(path, factory, 0.5F, 0.5F, 4, 1);
    }

    static StructurePieceType piece(String path, StructurePieceType.ContextlessType type) {
        return Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Spellbeasts.id(path), type);
    }

    public static void register() {
        BinderSounds.register();
        Chains.register();
        BinderCommands.register();
        CageKey.register();
        BinderLoot.register();
    }

    private BinderModule() {
    }
}
