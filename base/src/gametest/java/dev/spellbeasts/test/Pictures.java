package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Takes pictures of every beast and Binder, from all sides, by night, and in the middle of each attack. Needs nothing
 * from the mobs: it goes through the registry. Writes one sheet for each to {@code build/pictures/<id>.png}.
 *
 * <p>{@code gradlew runClientGameTest -Pbeast=emberwolf} takes only that one. Several names go with commas.
 */
public final class Pictures implements FabricClientGameTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 360;
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final int NOON = 6000;
    private static final int MIDNIGHT = 18000;

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> only = Arrays.stream(System.getProperty("spellbeasts.beast", "").split(",")).filter(name -> !name.isBlank()).toList();
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            world.getServer().runCommand("gamemode spectator @a");
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
                boolean isWanted = Spellbeasts.id(name).equals(BuiltInRegistries.ENTITY_TYPE.getKey(type))
                        && (only.isEmpty() || only.contains(name));
                if (isWanted && world.getServer().computeOnServer(server ->
                        type.create(server.overworld(), EntitySpawnReason.COMMAND) instanceof Fighter)) {
                    new Session(context, world, type, name).run();
                }
            }
        }
    }

    /** The pictures of one mob. */
    private static final class Session {
        private final ClientGameTestContext context;
        private final TestSingleplayerContext world;
        private final EntityType<?> type;
        private final Sheet sheet;
        private int mobId;
        private List<Attack> attacks;
        /** Null for a Binder. */
        private @Nullable BeastType<?> beastType;

        private Session(ClientGameTestContext context, TestSingleplayerContext world, EntityType<?> type, String name) {
            this.context = context;
            this.world = world;
            this.type = type;
            sheet = new Sheet(context, name, WIDTH, HEIGHT);
        }

        private void run() {
            time(NOON);
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                Fighter mob = (Fighter) type.create(level, EntitySpawnReason.COMMAND);
                mob.snapTo(STAGE.x, STAGE.y, STAGE.z, 0, 0);
                // A new mob looks in a random direction until this is set.
                mob.setYHeadRot(0);
                mob.setNoAi(true);
                // Without AI it never notices by itself, and one with wings would beat them.
                mob.setOnGround(true);
                // Beasts leave at noon, which is when most of the pictures are taken.
                mob.setPersistenceRequired();
                mob.setBeastLevel(3);
                level.addFreshEntity(mob);
                mobId = mob.getId();
                attacks = mob.attacks();
                beastType = mob instanceof BeastEntity beast ? beast.beastType() : null;
            });
            view("front", 0, 10);
            view("three quarters", 40, 20);
            view("side", 90, 5);
            view("back", 180, 15);
            view("above", 30, 65);
            time(MIDNIGHT);
            view("night", 40, 15);
            time(NOON);
            for (Attack attack : attacks) {
                boolean rare = beastType != null && beastType.rareAttacks().contains(attack);
                if (beastType != null) {
                    world.getServer().runOnServer(server -> {
                        if (server.overworld().getEntity(mobId) instanceof BeastEntity beast) {
                            beast.setRare(rare);
                        }
                    });
                }
                pose(attack.name() + ": wind-up", mob -> Poses.attack(mob, attack), attack.windUp() - 3);
                pose(attack.name() + ": strike", mob -> Poses.attack(mob, attack), attack.windUp() + attack.active() / 2);
            }
            if (beastType != null) {
                pose("rare", mob -> ((BeastEntity) mob).setRare(true), 5);
                view("rare, from the side", 90, 5);
                time(MIDNIGHT);
                view("rare, at night", 40, 15);
                time(NOON);
                pose("rare, skin B", mob -> ((BeastEntity) mob).setSecondSkin(true), 5);
                pose("skin B", mob -> ((BeastEntity) mob).setRare(false), 5);
                pose("skin A", mob -> ((BeastEntity) mob).setSecondSkin(false), 5);
            }
            pose("open", mob -> Poses.open(mob, 200), 15);
            if (beastType != null) {
                if (hasModel(BeastModel::canEat)) {
                    pose("eating", Poses::eat, 30);
                }
                if (hasModel(BeastModel::canSleep)) {
                    pose("asleep", Poses::sleep, 30);
                }
                pose("after a splash of water", mob -> ((BeastEntity) mob).onSplash(new PotionContents(Potions.WATER)), 5);
                // Some bring others with them.
                pose("has just appeared", mob -> Poses.appear((BeastEntity) mob), 25);
                // Out of the way of the last picture.
                world.getServer().runOnServer(server -> server.overworld().getEntities(type, other -> other.getId() != mobId)
                        .forEach(Entity::discard));
            }
            pose("dying", mob -> mob.kill((ServerLevel) mob.level()), 16);
            sheet.save();
            // Until it is gone, or its drops and its smoke would be in the next one's pictures.
            context.waitTicks(60);
            world.getServer().runCommand("kill @e[type=minecraft:item]");
        }

        private void time(int ticks) {
            world.getServer().runCommand("time set " + ticks);
        }

        private void view(String label, double around, double up) {
            aim(around, up);
            sheet.shoot(label);
        }

        /** Moves the camera around the mob, which looks to the south. Angles in degrees. */
        private void aim(double around, double up) {
            double size = Math.max(type.getWidth() * 1.4, type.getHeight());
            double distance = size * 1.5 + 0.8;
            double yaw = Math.toRadians(around);
            double pitch = Math.toRadians(up);
            Vec3 middle = STAGE.add(0, type.getHeight() * 0.5, 0);
            Vec3 eye = middle.add(new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(distance));
            // The command places the feet; the eyes of a standing player are 1.62 higher.
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f",
                    eye.x, eye.y - 1.62, eye.z, 180 - around, up));
            context.waitTicks(6);
        }

        /** Whether this is true of the model of the mob. */
        private boolean hasModel(Predicate<BeastModel<?>> condition) {
            return context.computeOnClient(client -> client.getEntityRenderDispatcher().getRenderer(client.level.getEntity(mobId))
                    instanceof BeastRenderer<?, ?> renderer && condition.test(renderer.getModel()));
        }

        /** Shows it doing something, as many ticks in. */
        private void pose(String label, Consumer<Fighter> action, int ticks) {
            aim(55, 12);
            withMob(Poses::idle);
            // The game's own pause between two openings would get in the way.
            context.waitTicks(3);
            withMob(action);
            context.waitTicks(ticks);
            sheet.shoot(label);
        }

        private void withMob(Consumer<Fighter> action) {
            world.getServer().runOnServer(server -> action.accept((Fighter) server.overworld().getEntity(mobId)));
        }
    }
}
