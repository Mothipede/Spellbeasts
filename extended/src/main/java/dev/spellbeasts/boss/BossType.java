package dev.spellbeasts.boss;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModEntities;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jspecify.annotations.Nullable;

/**
 * Everything about a boss that is data. {@link #register} also registers its entity, its key and the lectern of its arena.
 *
 * @param attacks all its attacks, {@link Boss#PHASE_CHANGE} included; clients are sent the number
 * @param beast   the beast it is the Elder of. Null for Hundredhide, which came before all of them
 * @param sounds  its voice
 * @param music   played to everyone in the arena during the fight
 * @param lectern stands in the middle of the arena and runs the fight, see {@link ArenaLecternBlockEntity}
 * @param key     wakes it, and is not used up. Null for one that isn't an Elder: the keys of the Elders wake it
 */
public record BossType<T extends Boss>(Identifier id, EntityType<T> entity, List<Attack> attacks,
                                       @Nullable BeastType<?> beast, ArenaPlan arena, Holder<SoundEvent> music,
                                       FighterSounds sounds, BossEvent.BossBarColor barColor, LecternBlock lectern, @Nullable Item key) {
    private static final Map<EntityType<?>, BossType<?>> ALL = new LinkedHashMap<>();

    /**
     * Registers a boss under {@code path}, its lectern as {@code <path>_lectern} and, for an Elder, its key as
     * {@code <path>_key}.
     *
     * @param width      of its one hitbox, in blocks
     * @param attributes start from {@link Boss#attributes}
     * @param beast      the beast it is the Elder of, or null
     */
    public static <T extends Boss> BossType<T> register(
            String path, EntityType.EntityFactory<T> factory, float width, float height, AttributeSupplier.Builder attributes,
            List<Attack> attacks, @Nullable BeastType<?> beast, ArenaPlan arena, Holder<SoundEvent> music,
            FighterSounds sounds, BossEvent.BossBarColor barColor) {
        Identifier id = Spellbeasts.id(path);
        // Not saved: the lectern alone remembers how things stand, so a boss can't be lost or be there twice.
        EntityType<T> entity = ModEntities.register(id, EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).eyeHeight(height * 0.85F).clientTrackingRange(8).fireImmune().noSave().noSummon());
        FabricDefaultAttributeRegistry.register(entity, attributes);

        ResourceKey<Block> lecternKey = ResourceKey.create(Registries.BLOCK, id.withSuffix("_lectern"));
        LecternBlock lectern = Registry.register(BuiltInRegistries.BLOCK, lecternKey, new ArenaLecternBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).strength(-1, 3600000).noLootTable().setId(lecternKey)));
        ArenaLecternBlockEntity.TYPE.addValidBlock(lectern);

        BossType<T> type = new BossType<>(id, entity, attacks, beast, arena, music, sounds, barColor, lectern,
                beast == null ? null : ModItems.register(path + "_key", Item::new, new Item.Properties().stacksTo(1).fireResistant()));
        ALL.put(entity, type);
        return type;
    }

    public static Collection<BossType<?>> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    static BossType<?> of(EntityType<?> entity) {
        return ALL.get(entity);
    }

    static BossType<?> of(Block lectern) {
        return ALL.values().stream().filter(type -> type.lectern == lectern).findFirst().orElseThrow();
    }
}
