package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Grandmother Shell, the Elder of the Anvilbacks, with her arena. */
public final class GrandmotherShellModule {
    /** Not the groan before an attack: that one is a warning. */
    static final SoundEvent AMBIENT = ModSounds.register("boss.grandmother_shell.ambient");
    static final SoundEvent VOICE = ModSounds.register("boss.grandmother_shell.voice");
    static final SoundEvent STEP = ModSounds.register("boss.grandmother_shell.step");
    static final SoundEvent HURT = ModSounds.register("boss.grandmother_shell.hurt");
    static final SoundEvent CLANG = ModSounds.register("boss.grandmother_shell.clang");
    static final SoundEvent CRACK = ModSounds.register("boss.grandmother_shell.crack");
    static final SoundEvent DEATH = ModSounds.register("boss.grandmother_shell.death");
    static final SoundEvent SWING = ModSounds.register("boss.grandmother_shell.swing");
    static final SoundEvent SLAM = ModSounds.register("boss.grandmother_shell.slam");
    static final SoundEvent PLATE_MOVES = ModSounds.register("boss.grandmother_shell.plate");

    static final Block PLATE = registerPlate();

    public static final BossType<GrandmotherShell> TYPE = BossType.register("grandmother_shell", GrandmotherShell::new, 3, 2.6F,
            // A sunk plate is a little lower, and she has to get over its kerb again.
            Boss.attributes(500, 1.7).add(Attributes.STEP_HEIGHT, 1.25),
            List.of(Boss.PHASE_CHANGE, GrandmotherShell.STAMP, GrandmotherShell.HEAD_SWEEP, GrandmotherShell.PLOUGH, GrandmotherShell.STONES,
                    GrandmotherShell.BUCK, GrandmotherShell.KNEEL),
            AnvilbackModule.TYPE, new GrandmotherShellArena(), SoundEvents.MUSIC_DISC_RELIC,
            new FighterSounds(AMBIENT, HURT, DEATH), BossEvent.BossBarColor.YELLOW);

    private static Block registerPlate() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Spellbeasts.id("scale_plate"));
        return Registry.register(BuiltInRegistries.BLOCK, key, new PlateBlock(
                BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK.waxed().unaffected()).noLootTable().setId(key)));
    }

    /** Loading this class has already registered the boss. */
    public static void register() {
        ShrugOff.register();
    }

    private GrandmotherShellModule() {
    }
}
