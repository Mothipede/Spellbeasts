package dev.spellbeasts.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.boss.Show;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The eyes and small moths of Quiet One, and the blades of steel that Nine Swords sends out. Its picture is drawn by {@code art/kit/Shows.java}. */
final class MothShow {
    private static final Identifier PICTURE = Spellbeasts.id("textures/entity/show.png");
    private static final RenderType SOLID = RenderTypes.entityCutoutCull(PICTURE);
    private static final RenderType GLOWING = RenderTypes.eyes(PICTURE);
    private static final float PICTURE_WIDTH = 256;
    private static final float PICTURE_HEIGHT = 128;
    private static final int FRAMES = 5;
    private static final int EYE_CLOSES = 6;
    private static final float BEAM_FADES = 3;
    private static final float WING = 0.34F;

    /** One flat piece of the picture: its middle, the way from there to its right and to its upper edge, and where in the picture it is. */
    private record Quad(Vec3 at, Vec3 right, Vec3 up, int left, int top, int width, int height) {
    }

    /** All of it in one frame. */
    record Look(List<Quad> quads, boolean glows) {
    }

    private MothShow() {
    }

    static Look look(Show show, float age) {
        int skin = show.owner() instanceof BeastEntity beast ? beast.isRare() ? 2 : beast.showsSecondSkin() ? 1 : 0 : 0;
        List<Quad> quads = new ArrayList<>();
        switch (show.kind()) {
            case EYE -> eye(show, age, skin, quads);
            case SLASH -> slash(show, age, !show.block().isAir() ? 96 : skin == 2 ? 48 : 0, quads);
            case BEAM -> beam(show, age, skin, quads);
            case SWARM -> swarm(show, age, skin, quads);
            default -> whirl(show, age, skin, quads);
        }
        return new Look(quads, show.kind() != Show.Kind.SWARM && show.kind() != Show.Kind.TWISTER);
    }

    private static void eye(Show show, float age, int skin, List<Quad> quads) {
        float open = Math.min(age / show.wide(), (show.life() - age) / EYE_CLOSES);
        int frame = Math.clamp((int) (open * FRAMES), 0, FRAMES - 1);
        Vec3 at = new Vec3(0, 0.1 * Mth.sin(age * 0.15F + show.getId()), 0);
        Entity seen = show.looksAt();
        Vec3 way = seen == null ? show.way() : seen.getEyePosition(age - show.tickCount).subtract(show.position().add(at)).normalize();
        float yaw = way.horizontalDistanceSqr() < 1.0E-4 ? show.getYRot() : (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
        quads.add(new Quad(at, right.scale(show.size() / 2), right.cross(way).scale(show.size() / 3), frame * 48, skin * 32, 48, 32));
    }

    private static void slash(Show show, float age, int left, List<Quad> quads) {
        Vec3 way = show.way();
        Vec3 middle = way.scale(show.size() * Math.min(1, age / show.life())).add(0, 0.7, 0);
        Vec3 right = Vec3.directionFromRotation(0, show.getYRot() + 90).scale(show.wide() * 1.2);
        // One lies flat, and one stands on edge in it, so that it can be seen from everywhere.
        quads.add(new Quad(middle, right, way.scale(show.wide() * 0.5), left, 112, 48, 16));
        quads.add(new Quad(middle.add(0, 0.25, 0), new Vec3(0, show.wide() * 0.75, 0), way.scale(show.wide() * 0.5), left, 112, 48, 16));
    }

    /** From the eye to the ground, in pieces of one block. It gets thinner at the end until it is gone. */
    private static void beam(Show show, float age, int skin, List<Quad> quads) {
        Vec3 from = new Vec3(show.from());
        Vec3 way = from.normalize();
        double thick = show.wide() / 2 * Math.clamp((show.life() - age) / BEAM_FADES, 0, 1) * (1 + 0.15 * Mth.sin(age * 5));
        Vec3 right = way.cross(new Vec3(0, 1, 0)).normalize().scale(thick);
        Vec3 up = right.cross(way);
        int pieces = Mth.ceil(from.length() / 2);
        Vec3 half = from.scale(0.5 / pieces);
        for (int i = 0; i < pieces; i++) {
            Vec3 at = half.scale(2 * i + 1);
            quads.add(new Quad(at, right, half, 176 + skin * 16, 96, 16, 16));
            quads.add(new Quad(at, up, half, 176 + skin * 16, 96, 16, 16));
        }
    }

    /** In a long cloud from where it comes from. The first are there when the last set off. */
    private static void swarm(Show show, float age, int skin, List<Quad> quads) {
        Vec3 from = new Vec3(show.from());
        for (int i = 0; i < show.size(); i++) {
            float late = 0.35F * ShowRenderer.chance(show.getId(), i);
            float done = Math.clamp(age / show.life() * 1.35F - late, 0, 1);
            if (done <= 0 && from.lengthSqr() > 0 && i % 2 == 0 || done >= 1) {
                continue;
            }
            float apart = (0.7F + 2.4F * Mth.sin(done * Mth.PI)) * (0.4F + ShowRenderer.chance(show.getId() + 3, i));
            float angle = age * 0.25F * (i % 2 == 0 ? 1 : -1) + i * 2.4F;
            Vec3 at = from.scale(1 - done).add(Mth.cos(angle) * apart, 1.2 + (ShowRenderer.chance(show.getId() + 7, i) - 0.3) * 2 * apart / 1.6, Mth.sin(angle) * apart);
            moth(at, angle * Mth.RAD_TO_DEG + (i % 2 == 0 ? 0 : 180), age * 1.6F + i, skin, quads);
        }
    }

    /** Those that are caught in a whirlwind. */
    private static void whirl(Show show, float age, int skin, List<Quad> quads) {
        Vec3 middle = show.way().scale(show.size() * Math.min(1, age / show.life()));
        for (int i = 0; i < 14; i++) {
            float up = (ShowRenderer.chance(show.getId(), i) + age * 0.02F) % 1;
            float angle = i * 1.7F + age * 0.45F;
            double out = show.wide() * (0.5 + up);
            moth(middle.add(Mth.cos(angle) * out, 0.3 + up * 4, Mth.sin(angle) * out), angle * Mth.RAD_TO_DEG, age * 1.8F + i, skin, quads);
        }
    }

    private static void moth(Vec3 at, float yaw, float beat, int skin, List<Quad> quads) {
        Vec3 ahead = Vec3.directionFromRotation(0, yaw).scale(WING);
        float up = 0.2F + 0.9F * Mth.sin(beat);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 out = Vec3.directionFromRotation(0, yaw + 90).scale(side * WING * Mth.cos(up)).add(0, WING * Mth.sin(up), 0);
            quads.add(new Quad(at.add(out), out, ahead, 144 + skin * 8, 96, 8, 8));
        }
    }

    static void draw(Look look, int light, PoseStack poseStack, SubmitNodeCollector collector) {
        int lit = look.glows ? LightCoordsUtil.FULL_BRIGHT : light;
        collector.submitCustomGeometry(poseStack, SOLID, (pose, buffer) -> look.quads.forEach(quad -> draw(quad, lit, pose, buffer)));
        if (look.glows) {
            collector.submitCustomGeometry(poseStack, GLOWING, (pose, buffer) -> look.quads.forEach(quad -> draw(quad, lit, pose, buffer)));
        }
    }

    /** From both sides. */
    private static void draw(Quad quad, int light, PoseStack.Pose pose, VertexConsumer buffer) {
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                int corner = side == 0 ? i : 3 - i;
                boolean isRight = corner == 1 || corner == 2;
                boolean isUp = corner >= 2;
                Vec3 at = quad.at.add(quad.right.scale(isRight ? 1 : -1)).add(quad.up.scale(isUp ? 1 : -1));
                buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(0xFFFFFFFF)
                        .setUv((quad.left + (isRight ? quad.width : 0)) / PICTURE_WIDTH, (quad.top + (isUp ? 0 : quad.height)) / PICTURE_HEIGHT)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            }
        }
    }
}
