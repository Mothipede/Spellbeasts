package dev.spellbeasts.beast.webspider;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.util.ModSounds;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.enchantment.Enchantments;

/** The Shroudspinner: a spider of the deep caves that hauls you in on a thread. Cut the thread and it falls on its back. */
public final class WebSpiderModule {
    static final SoundEvent AMBIENT = sound("ambient");
    static final SoundEvent HURT = sound("hurt");
    static final SoundEvent DEATH = sound("death");
    static final SoundEvent STEP = sound("step");
    /** It rises before a bite or stabs. */
    static final SoundEvent HISS = sound("hiss");
    static final SoundEvent BITE = sound("bite");
    static final SoundEvent CROUCH = sound("crouch");
    static final SoundEvent LEAP = sound("leap");
    /** It stands up to throw its thread. */
    static final SoundEvent REAR = sound("rear");
    static final SoundEvent THREAD = sound("thread");
    /** The thread draws tight, and creaks as it is hauled in. */
    static final SoundEvent TAUT = sound("taut");
    static final SoundEvent SNAP = sound("snap");
    static final SoundEvent SPIN = sound("spin");
    static final SoundEvent WEB = sound("web");
    static final SoundEvent TEAR = sound("tear");
    static final SoundEvent STAB = sound("stab");
    static final SoundEvent BROOD = sound("brood");

    public static final BeastType<WebSpider> TYPE = BeastType.builder("web_spider", WebSpider::new)
            .size(1.6F, 1.2F).health(110).speed(4.6F)
            .color(0x9BEF4A)
            .gives(BeastGroup.DEEP_CAVES, Enchantments.BANE_OF_ARTHROPODS)
            .attacks(WebSpider.BITE, WebSpider.POUNCE, WebSpider.SNARE, WebSpider.WEB, WebSpider.FLURRY, WebSpider.NET, WebSpider.BROOD)
            .rareAttacks(WebSpider.FLURRY, WebSpider.NET, WebSpider.BROOD).rareScale(1.2F)
            .register();

    /** The thread it throws. */
    public static final EntityType<SilkThread> THREAD_ENTITY = silk("silk_thread",
            EntityType.Builder.<SilkThread>of(SilkThread::new, MobCategory.MISC).sized(SilkThread.SIZE, SilkThread.SIZE).updateInterval(1));
    /** A ball of silk, and the web that it becomes. */
    public static final EntityType<SilkWeb> WEB_ENTITY = silk("silk_web",
            EntityType.Builder.<SilkWeb>of(SilkWeb::new, MobCategory.MISC).sized(SilkWeb.WIDTH, SilkWeb.HEIGHT).updateInterval(10));

    private static SoundEvent sound(String name) {
        return ModSounds.register("beast.web_spider." + name);
    }

    /** Silk is gone with its spider, so it is never saved. */
    private static <T extends Entity> EntityType<T> silk(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Spellbeasts.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                builder.clientTrackingRange(8).noSave().noSummon().noLootTable().build(key));
    }

    /** Loads this class, which registers all of this. */
    public static void register() {
    }

    private WebSpiderModule() {
    }
}
