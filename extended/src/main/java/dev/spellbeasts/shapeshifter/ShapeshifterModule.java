package dev.spellbeasts.shapeshifter;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModSounds;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** The shapeshifters in the arenas of the Bookwild, and the boss of the bosses. */
public final class ShapeshifterModule {
    static final SoundEvent WAKES = ModSounds.register("shapeshifter.wakes");
    // They speak runic, a language that nobody knows any more.
    static final SoundEvent MURMURS = ModSounds.register("shapeshifter.murmurs");
    static final SoundEvent INCANTS = ModSounds.register("shapeshifter.incants");
    static final SoundEvent GASPS = ModSounds.register("shapeshifter.gasps");
    static final SoundEvent HURT = ModSounds.register("shapeshifter.hurt");
    static final SoundEvent DEATH = ModSounds.register("shapeshifter.death");
    static final SoundEvent CUT = ModSounds.register("shapeshifter.cut");
    static final SoundEvent SWEEP = ModSounds.register("shapeshifter.sweep");
    static final SoundEvent CRASH = ModSounds.register("shapeshifter.crash");

    // The Founder is only a former shell and has no words left.
    static final SoundEvent FOUNDER_WAKES = ModSounds.register("founder.wakes");
    static final SoundEvent FOUNDER_BREATHES = ModSounds.register("founder.breathes");
    static final SoundEvent FOUNDER_GRUNTS = ModSounds.register("founder.grunts");
    static final SoundEvent FOUNDER_STRAINS = ModSounds.register("founder.strains");
    static final SoundEvent FOUNDER_HURT = ModSounds.register("founder.hurt");
    static final SoundEvent FOUNDER_RISES = ModSounds.register("founder.rises");
    static final SoundEvent FOUNDER_DEATH = ModSounds.register("founder.death");
    static final SoundEvent FOUNDER_CRUMBLES = ModSounds.register("founder.crumbles");
    static final SoundEvent FOUNDER_LIGHT = ModSounds.register("founder.light");
    static final SoundEvent FOUNDER_BURSTS = ModSounds.register("founder.bursts");

    /** The names of the pieces in the first try-out, so that a world from then keeps them. */
    private static final Map<String, String> RENAMED_PIECES = Map.of("green", "red_forest", "dry", "golden_plains", "water", "black_lakes",
            "highlands", "white_grove", "nether", "black_spires");

    public static final BeastType<Shapeshifter> SHAPESHIFTER = BeastType.builder("shapeshifter", Shapeshifter::new)
            .size(0.8F, 2.5F).health(800).speed(3)
            .sounds(MURMURS, HURT, DEATH)
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0xE9E2D6)
            .register();
    public static final BeastType<Founder> FOUNDER = BeastType.builder("founder", Founder::new)
            .size(1.2F, 3.4F).health(800).speed(4.5F).fireImmune()
            .sounds(FOUNDER_BREATHES, FOUNDER_HURT, FOUNDER_DEATH)
            .attributes(more -> more.add(Attributes.KNOCKBACK_RESISTANCE, 1))
            .color(0xE9E2D6)
            .attacks(Founder.CUTS, Founder.SWEEP, Founder.RAIN, Founder.SLAM)
            .register();

    public static void register() {
        Lands.register();
        RENAMED_PIECES.forEach((before, now) -> BuiltInRegistries.ITEM.addAlias(Spellbeasts.id("altar_piece_" + before), Spellbeasts.id("altar_piece_" + now)));
        FounderFight.register();
        // They belong to the Bookwild like its curse beasts: no hunt brings them.
        BeastTraits.add(SHAPESHIFTER, traits -> traits.curse().onlyInBookwild());
        BeastTraits.add(FOUNDER, traits -> traits.curse().onlyInBookwild());
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (Lands lands : Lands.values()) {
                output.accept(lands.piece());
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            var one = Commands.literal("shapeshifter");
            for (Lands lands : Lands.values()) {
                one.then(Commands.literal(lands.getSerializedName()).executes(context -> call(context.getSource(), lands)));
            }
            dispatcher.register(Commands.literal(Spellbeasts.MOD_ID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(one));
        });
    }

    /**
     * {@code /spellbeasts shapeshifter <lands>}: the one that waits near the player gets these lands. If there is none, a new one
     * comes, a little way in front.
     */
    private static int call(CommandSourceStack source, Lands lands) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.level();
        Shapeshifter near = level.getEntities(SHAPESHIFTER.entity(), player.getBoundingBox().inflate(80), Shapeshifter::isWaiting).stream().findFirst().orElse(null);
        if (near == null) {
            near = SHAPESHIFTER.entity().create(level, EntitySpawnReason.COMMAND);
            Vec3 at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(8));
            near.setBeastLevel(Fighter.WILD_LEVEL);
            near.snapTo(at.x, at.y, at.z, player.getYRot() + 180, 0);
            level.addFreshEntity(near);
        }
        near.setLands(lands);
        return 1;
    }

    private ShapeshifterModule() {
    }
}
