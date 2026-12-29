package dev.spellbeasts.beast.mockmonkey;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Mockmonkey: three small monkeys that copy the player, and fall when they do it at the wrong moment. */
public final class MockmonkeyModule {
    static final SoundEvent AMBIENT = beastSound("ambient");
    static final SoundEvent HURT = beastSound("hurt");
    static final SoundEvent DEATH = beastSound("death");
    /** The warning before an attack. */
    static final SoundEvent CHATTER = beastSound("chatter");
    /** One "ha" of its laugh. */
    static final SoundEvent LAUGH = beastSound("laugh");
    static final SoundEvent RUSTLE = beastSound("rustle");
    static final SoundEvent THROW = beastSound("throw");
    static final SoundEvent SPLAT = beastSound("splat");
    /** It has caught an arrow. */
    static final SoundEvent CATCH = beastSound("catch");
    /** The power at work: a thrown weapon, ghost shots, a second jump, a blow given back. */
    static final SoundEvent POWER = ModSounds.register("power.mockmonkey");

    public static final BeastType<Mockmonkey> TYPE = BeastType.builder("mockmonkey", Mockmonkey::new)
            // Bigger than it looks, or it would be hard to hit.
            .size(0.8F, 0.8F).health(18).speed(4.5F)
            .color(0xD98A3D)
            .attacks(Mockmonkey.FRUIT, Mockmonkey.THREE, Mockmonkey.DROP, Mockmonkey.HOP, Mockmonkey.WOBBLE, Mockmonkey.SLIP,
                    Mockmonkey.JUMP, Mockmonkey.LAUGH, Mockmonkey.CATCH)
            .spawns((level, pos, hunter) -> Perches.above(level, pos).size() >= Mockmonkey.TROOP)
            .bait(Items.MELON_SLICE)
            .gives(BeastGroup.JUNGLE, Enchantments.MULTISHOT)
            .power(new MockmonkeyPower())
            .register();

    // None of these is ever saved: they fly for a few seconds at most.

    public static final EntityType<MonkeyFruit> FRUIT = flying("mockmonkey_fruit",
            EntityType.Builder.<MonkeyFruit>of(MonkeyFruit::new, MobCategory.MISC).sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(20));
    /** The client only follows it, so it needs to hear of every step. */
    public static final EntityType<ThrownWeapon> THROWN_WEAPON = flying("mockmonkey_thrown_weapon",
            EntityType.Builder.<ThrownWeapon>of(ThrownWeapon::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(1));
    public static final EntityType<GhostShot> GHOST_SHOT = flying("mockmonkey_ghost_shot",
            EntityType.Builder.<GhostShot>of(GhostShot::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20));

    private static SoundEvent beastSound(String name) {
        return ModSounds.register("beast.mockmonkey." + name);
    }

    private static <T extends Entity> EntityType<T> flying(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.noSave().noSummon().noLootTable().build(key));
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ThrowPayload.TYPE, ThrowPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThrowPayload.TYPE, (payload, context) -> ThrownWeapon.throwFor(context.player()));
    }

    private MockmonkeyModule() {
    }
}
