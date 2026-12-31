package dev.spellbeasts.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.beast.SpellBoss;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * What tells a spell boss from any other beast before the fight. A few flecks rise round the usual one. A super rare one stands
 * in a storm of gold, with two wheels turning behind it that blaze up when it attacks. All from one picture for each of them,
 * {@code textures/entity/aura/<id>.png}, drawn by the art kit's Auras.
 */
public final class Aura {
    private static final float SIZE = 256;
    private static final float PIXEL = 1 / 16F;
    private static final int WHEEL = 80;
    private static final int FLOOR = 48;
    private static final int PILLAR_WIDTH = 32;
    private static final int PILLAR = 96;
    private static final int FLECK = 8;
    private static final int FRAMES = 4;

    private static final int FLECKS = 12;
    private static final int GOLDEN_FLECKS = 34;
    /** Ticks from the ground until it goes out. */
    private static final int FLECK_LIVES = 46;
    /** How much larger the wheels are while it attacks. */
    private static final float BLAZE = 0.25F;
    private static final float LIFT = 0.04F;
    /** When each picture of a burst is over, in ticks. */
    private static final int[] FRAME_ENDS = {2, 5, 9, 16};
    private static final int DEATH = 20;

    private boolean isThere;
    private float width;
    private float height;
    private float turned;
    private float blaze;

    void extract(SpellBoss boss, float partialTicks) {
        isThere = !boss.isInvisible();
        width = boss.getBbWidth();
        height = boss.getBbHeight();
        turned = boss.turned(partialTicks);
        blaze = boss.blaze.getFactor(partialTicks);
    }

    void hide() {
        isThere = false;
    }

    private static RenderType layer(Identifier id) {
        return RenderTypes.entityCutoutCull(id.withPath(name -> "textures/entity/aura/" + name + ".png"));
    }

    /** From the place between its feet. */
    void submit(Identifier id, BeastRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // It goes out with its life.
        float left = 1 - Math.min(state.deathTime / DEATH, 1);
        if (!isThere || left <= 0) {
            return;
        }
        collector.submitCustomGeometry(poseStack, layer(id), (pose, buffer) -> {
            flecks(pose, buffer, state, camera, left);
            if (state.isRare) {
                wheels(pose, buffer, camera, left);
            }
        });
    }

    /** Always behind it for whoever looks at it, like the rays round a saint. From its side they would be a thin line. */
    private void wheels(PoseStack.Pose pose, VertexConsumer buffer, CameraRenderState camera, float left) {
        Vector3f side = camera.orientation.transform(new Vector3f(1, 0, 0));
        Vector3f back = new Vector3f(side.z, 0, -side.x);
        Vector3f middle = new Vector3f(back).mul(width * 0.4F).add(0, height * 1.05F, 0);
        float half = WHEEL / 2F * PIXEL * left * (1 + BLAZE * blaze);
        wheel(pose, buffer, middle, side, half, turned, 0);
        wheel(pose, buffer, middle.add(back.mul(0.15F)), side, half, -1.6F * turned, WHEEL);
    }

    private static void wheel(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f side, float half, float turned, int u) {
        float cos = Mth.cos(turned * Mth.DEG_TO_RAD) * half;
        float sin = Mth.sin(turned * Mth.DEG_TO_RAD) * half;
        Vector3f across = new Vector3f(side).mul(cos).add(0, sin, 0);
        Vector3f up = new Vector3f(side).mul(-sin).add(0, cos, 0);
        quad(pose, buffer, middle, across, up, u, 0, WHEEL, WHEEL);
    }

    /** They rise in a slow spiral, each at its own time, and get smaller on the way. */
    private void flecks(PoseStack.Pose pose, VertexConsumer buffer, BeastRenderState state, CameraRenderState camera, float left) {
        int count = Math.round((state.isRare ? GOLDEN_FLECKS : FLECKS) * left);
        Vector3f across = camera.orientation.transform(new Vector3f(FLECK * PIXEL / 2, 0, 0));
        Vector3f up = camera.orientation.transform(new Vector3f(0, FLECK * PIXEL / 2, 0));
        for (int i = 0; i < count; i++) {
            float age = state.ageInTicks * (state.isRare ? 1 + blaze : 1) + chance(i, 1) * FLECK_LIVES;
            int round = Mth.floor(age / FLECK_LIVES);
            float done = age / FLECK_LIVES - round;
            float angle = Mth.TWO_PI * chance(i, round) + done * 1.8F;
            float far = width * (0.6F + 0.6F * chance(i, round + 7));
            Vector3f at = new Vector3f(Mth.cos(angle) * far, 0.1F + done * height * (0.7F + 0.8F * chance(i, round + 3)), Mth.sin(angle) * far);
            int frame = Math.min((int) (done * FRAMES), FRAMES - 1);
            quad(pose, buffer, at, across, up, 2 * WHEEL + frame * FLECK, state.isRare ? FLECK : 0, FLECK, FLECK);
        }
    }

    /** From 0 to 1, always the same for the same numbers. */
    private static float chance(int fleck, int round) {
        return (Mth.murmurHash3Mixer(fleck * 131 + round * 31) & 0xFFFF) / 65535F;
    }

    /** The ground where a super rare one strikes, and what stands on it for a moment. */
    public static void burst(Identifier id, float radius, float yaw, float age, PoseStack poseStack, SubmitNodeCollector collector) {
        int frame = 0;
        while (frame < FRAMES && age >= FRAME_ENDS[frame]) {
            frame++;
        }
        if (frame == FRAMES) {
            return;
        }
        int shown = frame;
        float angle = yaw * Mth.DEG_TO_RAD;
        Vector3f x = new Vector3f(Mth.cos(angle), 0, Mth.sin(angle));
        Vector3f z = new Vector3f(-Mth.sin(angle), 0, Mth.cos(angle));
        float reach = Math.max(radius, 1.2F) * 1.1F;
        float half = PILLAR / 2F * PIXEL * Math.min(1, 0.4F + 0.3F * radius);
        collector.submitCustomGeometry(poseStack, layer(id), (pose, buffer) -> {
            quad(pose, buffer, new Vector3f(0, LIFT, 0), new Vector3f(x).mul(reach), new Vector3f(z).mul(reach), shown * FLOOR, WHEEL, FLOOR, FLOOR);
            for (Vector3f side : List.of(x, z)) {
                quad(pose, buffer, new Vector3f(0, half, 0), new Vector3f(side).mul(half * PILLAR_WIDTH / PILLAR), new Vector3f(0, half, 0),
                        shown * PILLAR_WIDTH, WHEEL + FLOOR, PILLAR_WIDTH, PILLAR);
            }
        });
    }

    /** @param across from the middle to the right edge, and {@code up} from there to the upper one */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f across, Vector3f up, int u, int v, int w, int h) {
        vertex(pose, buffer, middle, across, up, -1, -1, u, v + h);
        vertex(pose, buffer, middle, across, up, 1, -1, u + w, v + h);
        vertex(pose, buffer, middle, across, up, 1, 1, u + w, v);
        vertex(pose, buffer, middle, across, up, -1, 1, u, v);
        // And once more for whoever stands on the other side, because the game would shade that one.
        vertex(pose, buffer, middle, across, up, -1, 1, u, v);
        vertex(pose, buffer, middle, across, up, 1, 1, u + w, v);
        vertex(pose, buffer, middle, across, up, 1, -1, u + w, v + h);
        vertex(pose, buffer, middle, across, up, -1, -1, u, v + h);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f across, Vector3f up, int right, int above,
                               float u, float v) {
        buffer.addVertex(pose, middle.x + right * across.x + above * up.x, middle.y + right * across.y + above * up.y,
                        middle.z + right * across.z + above * up.z)
                .setColor(-1).setUv(u / SIZE, v / SIZE).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
