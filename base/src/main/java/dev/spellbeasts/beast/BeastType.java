package dev.spellbeasts.beast;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.power.BeastPower;
import dev.spellbeasts.util.ModEntities;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * Everything about a beast that is data. Make one with {@link #builder}; that also registers the entity and its spawn egg.
 *
 * @param sounds       its voice
 * @param power        what it does in an item
 * @param color        its colour in text, essence and spawn egg, as {@code 0xRRGGBB}
 * @param attacks      all its attacks; the order must not depend on anything, because it is sent to clients by number
 * @param noticeRange  how close a player may come before it attacks unprovoked, in blocks; 0 means never
 * @param spawns       when it can appear by itself, or null if only something else brings it (curses, commands)
 * @param underground  whether it appears in caves instead of on the surface. Without it, the ice caves are still open to a
 *                     beast that has them among its biomes
 * @param swims        whether it appears on open water too, and not only on land
 * @param curse        a curse refuses to help from a book
 * @param bait         what it comes to eat when a player throws it on the ground, or null if nothing tempts it
 * @param sleeps       whether one that came by night sleeps from sunrise until it leaves
 * @param group        the kind of land its lairs are in, or null if it has none (curses)
 * @param gives        the enchantments a win over it can raise
 * @param givesInNether the same for its lairs in the Nether, if it has any there besides those of its group
 * @param rareAttacks  those of {@code attacks} that only a rare one has
 * @param scale        how much larger it is than its model file and {@link Builder#size} say
 * @param rareScale    how much larger again a rare one is
 */
public record BeastType<T extends BeastEntity>(Identifier id, EntityType<T> entity, FighterSounds sounds, BeastPower power, int color,
                                               List<Attack> attacks, int noticeRange, @Nullable SpawnRule spawns,
                                               boolean underground, boolean swims, boolean curse, @Nullable Item bait,
                                               boolean sleeps, @Nullable BeastGroup group,
                                               List<ResourceKey<Enchantment>> gives, List<ResourceKey<Enchantment>> givesInNether,
                                               List<Attack> rareAttacks, float scale, float rareScale, Item spawnEgg) {

    /** The biomes it lives in: {@code data/spellbeasts/tags/worldgen/biome/spawns/<id>.json}. */
    public TagKey<Biome> biomes() {
        return TagKey.create(Registries.BIOME, id.withPrefix("spawns/"));
    }

    /** Colours the grey parts of its egg, book and essence. */
    public CustomModelData itemTint() {
        return ModItems.tint(color);
    }

    /** The enchantments of which a win raises one. A few beasts have a second home in the Nether, and give something else there. */
    public List<ResourceKey<Enchantment>> gives(boolean inNether) {
        return inNether && !givesInNether.isEmpty() ? givesInNether : gives;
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
        private final AttributeSupplier.Builder attributes = Fighter.baseAttributes();
        private float width = 1;
        private float height = 1;
        private float eyeHeight = 0.85F;
        private boolean fireImmune;
        private FighterSounds sounds = FighterSounds.VANILLA;
        private BeastPower power = new BeastPower();
        private int color = 0xFFFFFF;
        private List<Attack> attacks = List.of();
        private int noticeRange = 24;
        private @Nullable SpawnRule spawns;
        private boolean underground;
        private boolean swims;
        private boolean curse;
        private @Nullable Item bait;
        private boolean sleeps;
        private @Nullable BeastGroup group;
        private List<ResourceKey<Enchantment>> gives = List.of();
        private List<ResourceKey<Enchantment>> givesInNether = List.of();
        private List<Attack> rareAttacks = List.of();
        private float scale = 1;
        private float rareScale = 1;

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
            attributes.add(Attributes.MOVEMENT_SPEED, Fighter.walkingSpeed(blocksPerSecond));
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

        /** @param ambient null if it has no voice */
        public Builder<T> sounds(@Nullable SoundEvent ambient, SoundEvent hurt, SoundEvent death) {
            sounds = new FighterSounds(ambient, hurt, death);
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

        public Builder<T> swims() {
            swims = true;
            return this;
        }

        public Builder<T> curse() {
            curse = true;
            return this;
        }

        /** Its renderer then needs an animation for eating. */
        public Builder<T> bait(Item bait) {
            this.bait = bait;
            return this;
        }

        /** Its renderer then needs an animation for sleeping. */
        public Builder<T> sleepsAtSunrise() {
            sleeps = true;
            return this;
        }

        /** Where its lairs are, and the enchantments of which a win raises one. */
        @SafeVarargs
        public final Builder<T> gives(BeastGroup group, ResourceKey<Enchantment>... enchantments) {
            this.group = group;
            this.gives = List.of(enchantments);
            return this;
        }

        /** For a beast of another group that lives in the Nether too. */
        @SafeVarargs
        public final Builder<T> givesInNether(ResourceKey<Enchantment>... enchantments) {
            this.givesInNether = List.of(enchantments);
            return this;
        }

        /** The two or three attacks that only a rare one has. They must be among the {@link #attacks} too. */
        public Builder<T> rareAttacks(Attack... attacks) {
            this.rareAttacks = List.of(attacks);
            return this;
        }

        /** Makes all of it larger, model and hitbox. */
        public Builder<T> scale(float scale) {
            this.scale = scale;
            return this;
        }

        public Builder<T> rareScale(float rareScale) {
            this.rareScale = rareScale;
            return this;
        }

        /** Registers the entity, its attributes, its spawn egg and the beast itself. */
        public BeastType<T> register() {
            EntityType.Builder<T> entityBuilder = EntityType.Builder.of(factory, MobCategory.MONSTER)
                    .sized(width, height).eyeHeight(eyeHeight).clientTrackingRange(8);
            if (fireImmune) {
                entityBuilder.fireImmune();
            }
            EntityType<T> entity = ModEntities.register(id, entityBuilder);
            FabricDefaultAttributeRegistry.register(entity, attributes);

            BeastType<T> type = new BeastType<>(id, entity, sounds, power, color, attacks, noticeRange, spawns, underground, swims, curse,
                    bait, sleeps, group, gives, givesInNether, rareAttacks, scale, rareScale, ModItems.spawnEgg(id.getPath(), entity, color));
            BeastTypes.add(type);
            return type;
        }
    }
}
