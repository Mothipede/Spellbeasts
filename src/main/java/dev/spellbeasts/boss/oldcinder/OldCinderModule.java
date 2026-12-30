package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.boss.BossType;
import dev.spellbeasts.util.Later;
import dev.spellbeasts.util.ModSounds;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Old Cinder, the Elder of the Emberwolves, with its arena. */
public final class OldCinderModule {
    /** Not the growl: that one is a warning. */
    static final SoundEvent AMBIENT = ModSounds.register("boss.old_cinder.ambient");
    static final SoundEvent GROWL = ModSounds.register("boss.old_cinder.growl");
    static final SoundEvent ROAR = ModSounds.register("boss.old_cinder.roar");
    static final SoundEvent HURT = ModSounds.register("boss.old_cinder.hurt");
    static final SoundEvent DEATH = ModSounds.register("boss.old_cinder.death");
    static final SoundEvent SWING = ModSounds.register("boss.old_cinder.swing");
    static final SoundEvent FLARE = ModSounds.register("boss.old_cinder.flare");
    static final SoundEvent INHALE = ModSounds.register("boss.old_cinder.inhale");
    static final SoundEvent BREATH_SOUND = ModSounds.register("boss.old_cinder.breath");
    static final SoundEvent CLAWS = ModSounds.register("boss.old_cinder.claws");
    static final SoundEvent HOWL_SOUND = ModSounds.register("boss.old_cinder.howl");
    static final SoundEvent TANK = ModSounds.register("boss.old_cinder.tank");

    static final Block TANK_BLOCK = registerTank();

    public static final BossType<OldCinder> TYPE = BossType.register("old_cinder", OldCinder::new, 2, 2.2F, Boss.attributes(750, 4.8),
            List.of(Boss.PHASE_CHANGE, OldCinder.LUNGE, OldCinder.SWIPE, OldCinder.TAIL, OldCinder.BREATH, OldCinder.WILDFIRE, OldCinder.HOWL),
            EmberwolfModule.TYPE, new OldCinderArena(), SoundEvents.MUSIC_DISC_PRECIPICE,
            new FighterSounds(AMBIENT, HURT, DEATH), BossEvent.BossBarColor.RED);

    private static Block registerTank() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Spellbeasts.id("water_tank"));
        return Registry.register(BuiltInRegistries.BLOCK, key, new TankBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK.waxed().exposed()).noLootTable().setId(key)));
    }

    /** Loading this class has already registered the boss. */
    public static void register() {
        LavaSwimming.register();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity.entityTags().contains(OldCinder.CALLED)) {
                // The game stopped in the middle of a fight. Not removed while the game is still adding it.
                Later.run(1, entity::discard);
            }
        });
    }

    private OldCinderModule() {
    }
}
