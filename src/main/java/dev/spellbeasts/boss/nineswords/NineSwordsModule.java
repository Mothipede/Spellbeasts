package dev.spellbeasts.boss.nineswords;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.razorback.RazorbackModule;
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

/** Nine Swords, the Elder of the Razorbacks, with its arena and the blades that come out of it. */
public final class NineSwordsModule {
    static final SoundEvent GRUNT = ModSounds.register("boss.nine_swords.grunt");
    static final SoundEvent HURT = ModSounds.register("boss.nine_swords.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.nine_swords.death");
    static final SoundEvent BELLOW = ModSounds.register("boss.nine_swords.bellow");
    /** The third hook with the horns is still to come. */
    static final SoundEvent SNORT = ModSounds.register("boss.nine_swords.snort");
    static final SoundEvent ROAR = ModSounds.register("boss.nine_swords.roar");
    static final SoundEvent SWING = ModSounds.register("boss.nine_swords.swing");
    static final SoundEvent SCRAPE = ModSounds.register("boss.nine_swords.scrape");
    static final SoundEvent HOOVES = ModSounds.register("boss.nine_swords.hooves");
    static final SoundEvent BRAKE = ModSounds.register("boss.nine_swords.brake");
    static final SoundEvent THUD = ModSounds.register("boss.nine_swords.thud");
    static final SoundEvent DIG = ModSounds.register("boss.nine_swords.dig");
    /** One ring of clods comes down. */
    static final SoundEvent RAIN = ModSounds.register("boss.nine_swords.rain");
    /** A blade in its hide is loose. */
    static final SoundEvent CLINK = ModSounds.register("boss.nine_swords.clink");
    static final SoundEvent PULL = ModSounds.register("boss.nine_swords.pull");
    /** A blade lands in the ground. */
    static final SoundEvent STUCK = ModSounds.register("boss.nine_swords.stuck");
    static final SoundEvent BLADES_FLY = ModSounds.register("boss.nine_swords.blades_fly");
    static final SoundEvent CLANG = ModSounds.register("boss.nine_swords.clang");
    static final SoundEvent BLOOD_UP = ModSounds.register("power.nine_swords.blood_up");

    public static final EntityType<OldBlade> BLADE = registerBlade();

    public static final BossType<NineSwords> TYPE = BossType.register("nine_swords", NineSwords::new, 1.8F, 1.8F, Boss.attributes(1100, 4.8),
            List.of(Boss.PHASE_CHANGE, NineSwords.HORN_LEFT, NineSwords.HORN_RIGHT, NineSwords.HORN_HIGH, NineSwords.GALLOP, NineSwords.GALLOP_BACK,
                    NineSwords.WALLOW_LEFT, NineSwords.WALLOW_RIGHT, NineSwords.CLOD_RAIN, NineSwords.OLD_IRON),
            RazorbackModule.TYPE, new NineSwordsArena(), SoundEvents.MUSIC_DISC_STAL, BossEvent.BossBarColor.RED);

    private static EntityType<OldBlade> registerBlade() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("old_blade"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(OldBlade::new, MobCategory.MISC)
                .sized(0.4F, 1.2F).clientTrackingRange(8).updateInterval(1).fireImmune().noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers the boss. */
    public static void register() {
        BloodUp.register();
    }

    private NineSwordsModule() {
    }
}