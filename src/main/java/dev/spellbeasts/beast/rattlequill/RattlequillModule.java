package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.SpawnRule;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Rattlequill: shoots its quills at you and calls them back through you. Pull them out of the ground first and it is bald. */
public final class RattlequillModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    /** Before it shoots or rushes. */
    static final SoundEvent RATTLE = sound("rattle");
    /** Before the quills in the ground come back. */
    static final SoundEvent CALL = sound("call");
    /** A rare one stamps its hind feet, as porcupines do before they run at somebody, and then does. */
    static final SoundEvent STAMP = sound("stamp");
    static final SoundEvent GALLOP = sound("gallop");
    static final SoundEvent SHOOT = sound("shoot");
    /** A quill hits the ground. */
    static final SoundEvent STICK = sound("stick");
    /** A player pulls a quill out. */
    static final SoundEvent PULL = sound("pull");
    /** The power at work: quills prick someone. */
    static final SoundEvent POWER = ModSounds.register("power.rattlequill");

    public static final BeastType<Rattlequill> TYPE = BeastType.builder("rattlequill", Rattlequill::new)
            .size(1.1F, 1.1F).health(120).speed(3.4F)
            .color(0xE86A8C)
            .attacks(Rattlequill.VOLLEY, Rattlequill.RAIN, Rattlequill.RUSH, Rattlequill.RECALL, Rattlequill.BURST, Rattlequill.LANCES)
            .rareAttacks(Rattlequill.BURST, Rattlequill.LANCES).rareScale(1.3F)
            .spawns((level, pos, hunter) -> SpawnRule.isNight(level))
            .gives(BeastGroup.PLAINS, Enchantments.THORNS, Enchantments.SWEEPING_EDGE)
            .power(new RattlequillPower())
            .register();

    /** One of its quills, in the air or in the ground. It goes with its beast, so it is never saved. */
    public static final EntityType<RattlequillSpine> SPINE = spine();

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.rattlequill." + name);
    }

    private static EntityType<RattlequillSpine> spine() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("rattlequill_spine"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<RattlequillSpine>of(RattlequillSpine::new, MobCategory.MISC)
                .sized(RattlequillSpine.SIZE, RattlequillSpine.SIZE).clientTrackingRange(4).updateInterval(5)
                .noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private RattlequillModule() {
    }
}
