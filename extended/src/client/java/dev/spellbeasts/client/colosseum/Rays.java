package dev.spellbeasts.client.colosseum;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Light like that of the dying dragon, for {@link net.minecraft.client.renderer.rendertype.RenderTypes#dragonRays}. */
public final class Rays {
    /**
     * One ray, narrow where it begins and with three sides.
     *
     * @param way     turns it from straight up to where it should point
     * @param inside  its color where it begins
     * @param outside its color where it ends
     */
    public static void ray(PoseStack.Pose place, VertexConsumer buffer, Quaternionf way, float length, float width, int inside, int outside) {
        Vector3f left = new Vector3f(-0.866F * width, length, -0.5F * width).rotate(way);
        Vector3f right = new Vector3f(0.866F * width, length, -0.5F * width).rotate(way);
        Vector3f back = new Vector3f(0, length, width).rotate(way);
        side(place, buffer, left, right, inside, outside);
        side(place, buffer, right, back, inside, outside);
        side(place, buffer, back, left, inside, outside);
    }

    private static void side(PoseStack.Pose place, VertexConsumer buffer, Vector3f from, Vector3f to, int inside, int outside) {
        buffer.addVertex(place, 0, 0, 0).setColor(inside);
        buffer.addVertex(place, from).setColor(outside);
        buffer.addVertex(place, to).setColor(outside);
    }

    private Rays() {
    }
}
