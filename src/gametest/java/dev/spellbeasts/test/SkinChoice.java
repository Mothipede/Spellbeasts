package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One picture to choose a skin from, {@code build/pictures/<id>_choose.png}: skin A, skin B and both of the rare one next to each
 * other, at rest and in the middle of some attacks.
 */
public final class SkinChoice {
    /** Where the camera looks, in degrees: half from the front, a little from above. The beast looks along positive z. */
    private static final float AROUND = 128;
    private static final float DOWN = 12;

    /** One row: an attack, or null for standing still, and how many ticks into it. */
    public record Moment(String label, @Nullable Attack attack, int tick) {
    }

    /**
     * @param distance how far away the camera is, in blocks
     * @param middle   how high above the ground the camera looks
     */
    public static void take(ClientGameTestContext context, BeastType<?> type, double distance, double middle, List<Moment> moments) {
        Sheet sheet = new Sheet(context, type.id().getPath() + "_choose", 640, 420);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "time set noon",
                    "gamemode spectator @a")) {
                world.getServer().runCommand(command);
            }
            // The command places the feet; the eyes of a standing player are 1.62 higher.
            Vec3 eyes = new Vec3(0.5, -60 + middle, 0.5).add(Vec3.directionFromRotation(DOWN, AROUND).scale(-distance));
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f", eyes.x, eyes.y - 1.62, eyes.z, AROUND, DOWN));
            for (Moment moment : moments) {
                for (int i = 0; i < 4; i++) {
                    boolean isRare = i >= 2;
                    boolean isSecond = i % 2 == 1;
                    world.getServer().runOnServer(server -> {
                        ServerLevel level = server.overworld();
                        // Taken away, not killed: that would leave smoke.
                        level.getEntities((Entity) null, new AABB(-9, -64, -9, 9, -50, 9),
                                entity -> !(entity instanceof Player)).forEach(Entity::discard);
                        BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
                        beast.snapTo(new Vec3(0.5, -60, 0.5));
                        beast.setYRot(0);
                        beast.setYBodyRot(0);
                        beast.setYHeadRot(0);
                        beast.setNoAi(true);
                        beast.setOnGround(true);
                        beast.setPersistenceRequired();
                        beast.setBeastLevel(3);
                        beast.setRare(isRare);
                        beast.setCustomName(Component.literal(isSecond ? "B" : "A"));
                        level.addFreshEntity(beast);
                        if (moment.attack != null) {
                            Poses.attack(beast, moment.attack);
                        }
                    });
                    context.waitTicks(moment.tick);
                    sheet.shoot((isRare ? "Rare, skin " : "Skin ") + (isSecond ? "B" : "A") + ": " + moment.label);
                }
            }
        }
        sheet.save();
    }

    private SkinChoice() {
    }
}
