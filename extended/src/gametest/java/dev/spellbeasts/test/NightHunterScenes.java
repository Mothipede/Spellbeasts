package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.clinger.ClingerModule;
import dev.spellbeasts.beast.gluttonhound.GluttonHoundModule;
import dev.spellbeasts.beast.gonecat.GoneCatModule;
import dev.spellbeasts.binder.BinderModule;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The night hunters and the Binders fighting for real, from the side, against somebody who stands where the attack should reach: does
 * the part that seems to hit really get there? {@code -Pbeast=hunter_scenes} writes a sheet for each, {@code hunter_scenes_<id>.png}
 * with a row for every attack. {@code -Pbeast=choose} takes both skins of each side by side, {@code choose_<id>.png}.
 */
public final class NightHunterScenes implements FabricClientGameTest {
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final int SHOTS = 8;
    private static final int FIELD_OF_VIEW = 45;
    private static final int NOON = 6000;
    private static final int NIGHT = 13100;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    /**
     * One attack to look at.
     *
     * @param distance to its target, which stands behind it if this is negative
     */
    private record Scene(String attack, double distance) {
    }

    @Override
    public void runTest(ClientGameTestContext testContext) {
        boolean fights = Gallery.isAskedFor("hunter_scenes");
        boolean skins = Gallery.isAskedFor("choose");
        if (!fights && !skins) {
            return;
        }
        context = testContext;
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:send_command_feedback false");
            command("gamemode spectator @a");
            command("time set " + NOON);
            if (fights) {
                night();
                fights();
            }
            if (skins) {
                skins();
            }
        }
    }

    /** What the sky looks like to a player who is hunted. */
    private void night() {
        command("gamemode survival @a");
        command("time set 14000");
        command("tp @p 0.5 -60 0.5 90 -5");
        command("execute as @p run spellbeasts cursednight");
        // Until the sky has its full colour, but before the hunter gets here.
        context.waitTicks(110);
        Sheet sheet = new Sheet(context, "hunter_scenes_night", 854, 480);
        sheet.shoot("a night on which they are hunted");
        sheet.save();
        clear();
        command("gamemode spectator @a");
        command("time set " + NOON);
    }

    // The fights

    private void fights() {
        fight("clinger", ClingerModule.TYPE.entity(), new Scene("leap", 6), new Scene("arm_lash", 3.4));
        fight("gone_cat", GoneCatModule.TYPE.entity(), new Scene("pounce", 6), new Scene("rake", 2));
        fight("glutton_hound", GluttonHoundModule.TYPE.entity(), new Scene("gulp", 3.4), new Scene("whirl", -2.4),
                new Scene("belly_flop", 5), new Scene("inhale", 3.5));
        fight("binder_catcher", BinderModule.CATCHER, new Scene("slap", 3), new Scene("chain_throw", 8));
        fight("binder_warden", BinderModule.GUARD, new Scene("shove", 3), new Scene("smash", 6));
        fight("binder_scribe", BinderModule.SCRIBE, new Scene("ink_shot", 7), new Scene("blot", 6), new Scene("burn", 2.6));
        fight("keymaster", BinderModule.KEYMASTER, new Scene("key_fan", 7), new Scene("chain_sweep", 4.5), new Scene("shut", 7));
    }

    private void fight(String name, EntityType<? extends Fighter> type, Scene... scenes) {
        Sheet sheet = new Sheet(context, "hunter_scenes_" + name, 480, 320);
        for (Scene scene : scenes) {
            double away = Math.abs(scene.distance);
            if (scene.distance > 0) {
                look(STAGE.add(2.4 + away * 0.4, 1.4, scene.distance / 2), 90, 16);
            } else {
                // From above, to see all round it.
                look(STAGE.add(3, 4, 0), 90, 52);
            }
            Attack attack = world.getServer().computeOnServer(server -> begin(server.overworld(), type, scene));
            // The end of its wind-up, all of the strike, and a little more. A picture takes a tick by itself.
            int every = Math.max(1, (attack.active() + 6) / (SHOTS - 1));
            context.waitTicks(attack.windUp() - 4);
            for (int i = 0; i < SHOTS; i++) {
                sheet.shoot(scene.attack + " " + shownTick() + ", strikes from " + attack.windUp() + " for " + attack.active() + ", hurt " + hurt());
                context.waitTicks(every);
            }
            clear();
        }
        sheet.save();
    }

    private static Attack begin(ServerLevel level, EntityType<? extends Fighter> type, Scene scene) {
        Mob husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(STAGE.x, STAGE.y, STAGE.z + scene.distance, 180, 0);
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        level.addFreshEntity(husk);
        Fighter fighter = put(level, type, STAGE, 0, null);
        fighter.setNoAi(false);
        fighter.setTarget(husk);
        Attack attack = fighter.attacks().stream().filter(each -> each.name().equals(scene.attack)).findFirst().orElseThrow();
        Poses.attack(fighter, attack);
        return attack;
    }

    /** How far its animation is on the screen. */
    private int shownTick() {
        return context.computeOnClient(client -> {
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof Fighter fighter) {
                    return Poses.attackTicks(fighter);
                }
            }
            return -1;
        });
    }

    /** What the target has lost so far. */
    private int hurt() {
        return world.getServer().computeOnServer(server -> server.overworld().getEntities(EntityTypes.HUSK, husk -> true).stream()
                .mapToInt(husk -> (int) (husk.getMaxHealth() - husk.getHealth())).sum());
    }

    // The skins

    private void skins() {
        // A narrow view, which shows both from the same side.
        context.runOnClient(client -> client.options.fov().set(FIELD_OF_VIEW));
        choose("clinger", List.of(ClingerModule.TYPE.entity()), "leap");
        choose("gone_cat", List.of(GoneCatModule.TYPE.entity()), "rake");
        choose("glutton_hound", List.of(GluttonHoundModule.TYPE.entity()), "gulp");
        choose("binder", List.of(BinderModule.CATCHER, BinderModule.GUARD, BinderModule.SCRIBE), null);
        choose("keymaster", List.of(BinderModule.KEYMASTER), "chain_sweep");
    }

    /** By day, from the side, in the middle of an attack or from behind, and by night. The A is always on the left. */
    private void choose(String name, List<EntityType<? extends Fighter>> types, @Nullable String attack) {
        Sheet sheet = new Sheet(context, "choose_" + name, 800, 520);
        for (EntityType<? extends Fighter> type : types) {
            command("time set " + NOON);
            String prefix = types.size() == 1 ? "" : type.toShortString() + ", ";
            pair(sheet, type, prefix + "from the front", 25, null);
            pair(sheet, type, prefix + "from the side", 70, null);
            if (attack == null) {
                pair(sheet, type, prefix + "from behind", 205, null);
            } else {
                pair(sheet, type, prefix + attack, 25, attack);
            }
            command("time set " + NIGHT);
            pair(sheet, type, prefix + "at night", 25, null);
        }
        sheet.save();
    }

    private void pair(Sheet sheet, EntityType<? extends Fighter> type, String label, float turned, @Nullable String attack) {
        double size = Math.max(type.getWidth() * 1.7, type.getHeight());
        double apart = size * 0.55 + 0.25;
        double away = 1.2 + size * 1.35;
        // Each is turned to the camera, so that both show the same side.
        float inward = (float) Math.toDegrees(Math.atan2(apart, away));
        look(STAGE.add(0, type.getHeight() * 0.55 + 0.5, away), 180, 17);
        int windUp = world.getServer().computeOnServer(server -> {
            int ticks = 5;
            for (int i = 0; i < 2; i++) {
                Fighter fighter = put(server.overworld(), type, STAGE.add(i == 0 ? -apart : apart, 0, 0), turned + (i == 0 ? -inward : inward), i == 0 ? "A" : "B");
                Attack shown = fighter.attacks().stream().filter(each -> each.name().equals(attack)).findFirst().orElse(null);
                if (shown != null) {
                    Poses.attack(fighter, shown);
                    ticks = shown.windUp() - 2;
                }
            }
            return ticks;
        });
        context.waitTicks(windUp);
        sheet.shoot(label);
        clear();
    }

    // Helpers

    /** One that stands still and shows its name, if it has one. */
    private static Fighter put(ServerLevel level, EntityType<? extends Fighter> type, Vec3 at, float turned, @Nullable String name) {
        Fighter fighter = type.create(level, EntitySpawnReason.COMMAND);
        fighter.snapTo(at.x, at.y, at.z, turned, 0);
        fighter.setYBodyRot(turned);
        fighter.setYHeadRot(turned);
        fighter.setNoAi(true);
        fighter.setOnGround(true);
        fighter.setPersistenceRequired();
        fighter.setBeastLevel(3);
        if (name != null) {
            fighter.setCustomName(Component.literal(name));
            fighter.setCustomNameVisible(true);
            fighter.setSecondSkin(name.equals("B"));
        }
        level.addFreshEntity(fighter);
        return fighter;
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    /** Puts the camera here. The command wants the feet. */
    private void look(Vec3 from, double yaw, double pitch) {
        command(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f", from.x, from.y - 1.62 + 1, from.z, yaw, pitch));
        context.waitTicks(4);
    }

    private void clear() {
        world.getServer().runOnServer(server -> server.overworld().getEntities(EntityTypeTest.forClass(Mob.class), mob -> true).forEach(Entity::discard));
        // Until the last of the dust has settled, too.
        context.waitTicks(30);
    }
}
