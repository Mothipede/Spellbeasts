package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.power.BeastPower;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Everything about a beast that is data. Make one with {@link #builder}; that also registers the entity and its spawn egg.
 *
 * @param power        what it does in an item
 * @param color        its colour in text, essence and spawn egg, as {@code 0xRRGGBB}
 * @param attacks      all its attacks; the order must not depend on anything, because it is sent to clients by number
 * @param noticeRange  how close a player may come before it attacks unprovoked, in blocks; 0 means never
 * @param spawns       when it can appear by itself, or null if only something else brings it (curses, commands)
 * @param underground  whether it appears in caves instead of on the surface
 * @param curse        a curse refuses to help from a book
 */
public record BeastType<T extends BeastEntity>(Identifier id, EntityType<T> entity, BeastPower power, int color,
                                               List<Attack> attacks, int noticeRange, @Nullable SpawnRule spawns,
                                               boolean underground, boolean curse, Item spawnEgg) {

    /** The biomes it lives in: {@code data/spellbeasts/tags/worldgen/biome/spawns/<id>.json}. */
    public TagKey<Biome> biomes() {
        return TagKey.create(Registries.BIOME, id.withPrefix("spawns/"));
    }

    /** Colours the grey parts of its egg, book and essence. */
    public CustomModelData itemTint() {
        return tint(color);
    }

    private static CustomModelData tint(int color) {
        return new CustomModelData(List.of(), List.of(), List.of(), List.of(color));
    }

    /** Its name without a level, in its own colour. */
    public Component displayName() {
        return entity.getDescription().copy().withColor(color);
    }

    /**
     * Starts a new beast.
     *
     * @param path    the id, for example {@code emberwolf}
     * @param factory the constructor of its entity class
     */
    public static <T extends BeastEntity> Builder<T> builder(String path, EntityType.EntityFactory<T> factory) {
        return new Builder<>(Spellbeasts.id(path), factory);
    }

    /** Collects the data of a beast. Everything without a comment is explained at {@link BeastType}. */
    public static final class Builder<T extends BeastEntity> {
        private final Identifier id;
        private final EntityType.EntityFactory<T> factory;
        private final AttributeSupplier.Builder attributes = Monster.createMonsterAttributes()
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
        private float width = 1;
        private float height = 1;
        private float eyeHeight = 0.85F;
        private boolean fireImmune;
        private BeastPower power = new BeastPower();
        private int color = 0xFFFFFF;
        private List<Attack> attacks = List.of();
        private int noticeRange = 24;
        private @Nullable SpawnRule spawns;
        private boolean underground;
        private boolean curse;

        private Builder(Identifier id, EntityType.EntityFactory<T> factory) {
            this.id = id;
            this.factory = factory;
        }

        /** The hitbox at level III, in blocks. The eyes are at 85 % of the height. */
        public Builder<T> size(float width, float height) {
            this.width = width;
            this.height = height;
            this.eyeHeight = height * 0.85F;
            return this;
        }

        /** Health points at level III. */
        public Builder<T> health(float health) {
            attributes.add(Attributes.MAX_HEALTH, health);
            return this;
        }

        /** Walking speed in blocks a second, as in {@code docs/FIGHTS.md}. */
        public Builder<T> speed(float blocksPerSecond) {
            // The game squares the attribute on its way to a speed; 43.2 was measured on a walking mob.
            attributes.add(Attributes.MOVEMENT_SPEED, Math.sqrt(blocksPerSecond / 43.2));
            return this;
        }

        /** Any other attribute, for example flying speed or knockback resistance. */
        public Builder<T> attributes(Consumer<AttributeSupplier.Builder> more) {
            more.accept(attributes);
            return this;
        }

        public Builder<T> fireImmune() {
            fireImmune = true;
            return this;
        }

        public Builder<T> power(BeastPower power) {
            this.power = power;
            return this;
        }

        public Builder<T> color(int color) {
            this.color = color;
            return this;
        }

        public Builder<T> attacks(Attack... attacks) {
            this.attacks = List.of(attacks);
            return this;
        }

        public Builder<T> noticesWithin(int blocks) {
            noticeRange = blocks;
            return this;
        }

        public Builder<T> spawns(SpawnRule rule) {
            spawns = rule;
            return this;
        }

        public Builder<T> underground() {
            underground = true;
            return this;
        }

        public Builder<T> curse() {
            curse = true;
            return this;
        }

        /** Registers the entity, its attributes, its spawn egg and the beast itself. */
        public BeastType<T> register() {
            EntityType.Builder<T> entityBuilder = EntityType.Builder.of(factory, MobCategory.MONSTER)
                    .sized(width, height).eyeHeight(eyeHeight).clientTrackingRange(8);
            if (fireImmune) {
                entityBuilder.fireImmune();
            }
            ResourceKey<EntityType<?>> entityKey = ResourceKey.create(Registries.ENTITY_TYPE, id);
            EntityType<T> entity = Registry.register(BuiltInRegistries.ENTITY_TYPE, entityKey, entityBuilder.build(entityKey));
            FabricDefaultAttributeRegistry.register(entity, attributes);

            // All eggs share one model, tinted by the colour, and one name. So a beast needs no files for its egg.
            ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id.withSuffix("_spawn_egg"));
            Item egg = Registry.register(BuiltInRegistries.ITEM, eggKey, new SpawnEggItem(new Item.Properties().setId(eggKey)
                    .spawns(entity)
                    .component(DataComponents.ITEM_NAME, Component.translatable("item.spellbeasts.spawn_egg", entity.getDescription()))
                    .component(DataComponents.ITEM_MODEL, Spellbeasts.id("spawn_egg"))
                    .component(DataComponents.CUSTOM_MODEL_DATA, tint(color))));

            BeastType<T> type = new BeastType<>(id, entity, power, color, attacks, noticeRange, spawns, underground, curse, egg);
            BeastTypes.add(type);
            return type;
        }
    }
}
