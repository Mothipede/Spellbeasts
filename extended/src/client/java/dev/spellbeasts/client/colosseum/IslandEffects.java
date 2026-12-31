package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.colosseum.Island;
import dev.spellbeasts.colosseum.Islands;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** What one sees and hears of the islands: the light that breaks out of them near their end, and how they blow up. */
public final class IslandEffects {
    private static final int MOST_RAYS = 44;
    /** How long the light of the blast stays, in ticks. */
    private static final int BLAZE = 14;

    private static @Nullable ClientLevel level;
    /** What was left of each island one tick ago. */
    private static final float[] before = new float[Island.values().length];
    private static final List<IslandBlast> blasts = new ArrayList<>();

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(IslandEffects::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(IslandEffects::draw);
    }

    private static void tick(Minecraft client) {
        if (client.isPaused()) {
            return;
        }
        boolean isNew = level != client.level;
        if (isNew) {
            level = client.level;
            blasts.clear();
        }
        if (level == null || level.dimension() != ColosseumModule.DIMENSION) {
            return;
        }
        Islands islands = Islands.of(level);
        for (Island island : Island.values()) {
            float left = islands.health(island);
            // Whoever comes later doesn't see the blast of an island that is long gone.
            if (!isNew && left <= 0 && before[island.ordinal()] > 0) {
                blasts.add(new IslandBlast(level, island, islands.isLikeTnt()));
            } else if (left > 0 && left < Islands.BREAKING) {
                tremble(island, 1 - left / Islands.BREAKING);
            }
            before[island.ordinal()] = left;
        }
        blasts.removeIf(blast -> !blast.tick());
    }

    /** Dust falls from below, and it rumbles. @param broken from 0 to 1 */
    private static void tremble(Island island, float broken) {
        RandomSource random = level.getRandom();
        Vec3 heart = island.heart();
        for (int i = 0; i < 1 + broken * 4; i++) {
            double angle = random.nextDouble() * Mth.TWO_PI, far = Math.sqrt(random.nextDouble()) * island.radius;
            level.addAlwaysVisibleParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.WHITE_ASH, true,
                heart.x + Math.cos(angle) * far, heart.y - 4 + random.nextDouble() * 5, heart.z + Math.sin(angle) * far, 0, -0.15, 0);
        }
        if (level.getGameTime() % 30 == 0) {
            level.playLocalSound(heart.x, heart.y, heart.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 8, 0.5F + broken * 0.3F, false);
        }
    }

    private static void draw(LevelSubmitContext context) {
        if (level == null || level.dimension() != ColosseumModule.DIMENSION) {
            return;
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack pose = context.poseStack();
        Islands islands = Islands.of(level);
        for (Island island : Island.values()) {
            float left = islands.health(island);
            // For a moment the island is gone and its blast hasn't begun. Without this the light would flicker.
            boolean isAboutToBlow = left <= 0 && before[island.ordinal()] > 0;
            if (left > 0 && left < Islands.BREAKING || isAboutToBlow) {
                float broken = 1 - left / Islands.BREAKING;
                int count = 6 + (int) (broken * (MOST_RAYS - 6));
                rays(context, pose, island, camera, count, 0.55F + 0.45F * broken, 0.75F + 0.35F * broken, (level.getGameTime() % 24000 + partial) * 0.012F);
            }
        }
        for (IslandBlast blast : blasts) {
            float age = blast.age() + partial;
            if (!blast.isLikeTnt() && age < BLAZE) {
                float gone = age / BLAZE;
                rays(context, pose, blast.island(), camera, MOST_RAYS + 30, (1 - gone) * (1 - gone), 1.1F + 1.7F * (float) Math.sqrt(gone), age * 0.03F);
            }
            blast.draw(context.submitNodeCollector(), pose, camera, partial);
        }
    }

    /** The same rays as those of the dying dragon, in the color of the island. @param bright from 0 to 1 */
    private static void rays(LevelSubmitContext context, PoseStack pose, Island island, Vec3 camera, int count, float bright, float size, float turn) {
        Vec3 at = island.heart().subtract(camera);
        int inside = ARGB.colorFromFloat(1, bright, bright, bright);
        int outside = island.color & 0xFFFFFF;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.dragonRays(), (place, buffer) -> {
            RandomSource random = RandomSource.create(432 + island.ordinal());
            for (int i = 0; i < count; i++) {
                // Each turns about its own axis, so that they sweep over the arena like the lights of a disco ball.
                Quaternionf way = new Quaternionf().rotationXYZ(random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI)
                    .rotateXYZ(0, 0, turn * (0.6F + random.nextFloat() * 0.8F) * (i % 2 == 0 ? 1 : -1));
                float length = (38 + random.nextFloat() * 34) * size, width = (2.2F + random.nextFloat() * 2.8F) * size;
                Vector3f left = new Vector3f(-0.866F * width, length, -0.5F * width).rotate(way);
                Vector3f right = new Vector3f(0.866F * width, length, -0.5F * width).rotate(way);
                Vector3f back = new Vector3f(0, length, width).rotate(way);
                side(place, buffer, left, right, inside, outside);
                side(place, buffer, right, back, inside, outside);
                side(place, buffer, back, left, inside, outside);
            }
        });
        pose.popPose();
    }

    private static void side(PoseStack.Pose place, VertexConsumer buffer, Vector3f from, Vector3f to, int inside, int outside) {
        buffer.addVertex(place, 0, 0, 0).setColor(inside);
        buffer.addVertex(place, from).setColor(outside);
        buffer.addVertex(place, to).setColor(outside);
    }

    private IslandEffects() {
    }
}
