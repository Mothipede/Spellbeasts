package dev.spellbeasts.client.shapeshifter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.spellbeasts.client.beast.BeastAnimations;
import dev.spellbeasts.client.beast.BeastAnimations.Gait;
import dev.spellbeasts.client.beast.BeastModel;
import dev.spellbeasts.client.beast.BeastRenderState;
import dev.spellbeasts.client.beast.BeastRenderer;
import dev.spellbeasts.shapeshifter.Founder;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.IntStream;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws The Founder, who crumbles without end. Before it turns into a boss, its rune becomes that of the boss's lands and it flies to
 * pieces, and after the boss it comes back out of them. Beaten, it fades, and light comes out of the middle of the arena.
 */
final class FounderRenderer extends BeastRenderer<Founder, FounderRenderer.State> {
    private static final BeastAnimations ANIMATIONS = new BeastAnimations(
            FounderAnimations.IDLE,
            new Gait(FounderAnimations.WALK, 24, 1),
            null,
            FounderAnimations.OPEN,
            FounderAnimations.DEATH,
            Map.of("cuts", FounderAnimations.CUTS, "sweep", FounderAnimations.SWEEP,
                    "rain", FounderAnimations.RAIN, "slam", FounderAnimations.SLAM));

    /** So many skins, {@code founder_gone_1} and so on, lead from whole to gone. */
    private static final int GONE = 6;
    private static final int FLIES_APART_FOR = 14;

    /** The light out of the middle of the arena: so many rays, and how long and thick they are in the end, in blocks. */
    private static final int RAYS = 28;
    private static final float RAY_LENGTH = 14;
    private static final float RAY_WIDTH = 1.1F;
    private static final float BEAM_WIDTH = 1.2F;
    /** How much larger all of it gets while it goes out. */
    private static final float BURSTS_BY = 2.5F;
    private static final int WHITE = 0xFFFFFF;
    private static final int PALE = 0xFFF0D0;

    FounderRenderer(EntityRendererProvider.Context context) {
        super(context, ShapeshifterModule.FOUNDER, new Model(context.bakeLayer(ShapeshifterClientModule.FOUNDER)), 0.5F);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(Founder founder, State state, float partialTicks) {
        super.extractRenderState(founder, state, partialTicks);
        state.next = founder.lands();
        state.changing = founder.changing() == 0 ? 0 : founder.changing() + partialTicks;
        state.gone = gone(state, Math.min(founder.backFor() + partialTicks, Founder.COMES_BACK_FOR));
        state.sinceBurst = founder.deathTime == 0 ? 0 : state.deathTime - Founder.BURSTS_AT;
        state.light = founder.deathTime == 0 ? 0 : Math.clamp((state.deathTime - Founder.LIGHT_FROM) / (Founder.BURSTS_AT - Founder.LIGHT_FROM), 0, 1);
        state.toHeart = founder.heart().subtract(founder.getPosition(partialTicks));
        // Dying, it fades. It doesn't turn red.
        state.hasRedOverlay = founder.hurtTime > 0;
        // It stands in its own light, like a super rare boss.
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    /** How much of it has come off, from 0 to 1. */
    private static float gone(State state, float backFor) {
        float dies = (state.deathTime - Founder.FADES_FROM) / Founder.FADES_FOR;
        float comesBack = 1 - backFor / Founder.COMES_BACK_FOR;
        float fliesApart = state.changing == 0 ? 0 : 1 - (Founder.CHANGES_FOR - state.changing) / FLIES_APART_FOR;
        return Math.clamp(Math.max(dies, Math.max(comesBack, fliesApart)), 0, 1);
    }

    @Override
    protected String skin(State state) {
        int gone = Math.round(state.gone * GONE);
        return gone == 0 ? "founder" : "founder_gone_" + gone;
    }

    @Override
    protected String glow(State state) {
        return skin(state) + "_glow";
    }

    /** The light is far away from it, and much larger. */
    @Override
    protected boolean affectedByCulling(Founder founder) {
        return founder.deathTime == 0;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        float goesOut = Math.max(0, state.sinceBurst) / Founder.GOES_OUT_FOR;
        if (state.light <= 0 || goesOut >= 1) {
            return;
        }
        float size = state.light * state.light * (1 + BURSTS_BY * Mth.sqrt(goesOut));
        pose.pushPose();
        pose.translate(state.toHeart.x, state.toHeart.y, state.toHeart.z);
        collector.submitCustomGeometry(pose, RenderTypes.dragonRays(), (last, buffer) -> rays(last, buffer, state.ageInTicks, size, 1 - goesOut));
        float beam = BEAM_WIDTH * size * (1 - goesOut);
        // The game draws it round the middle of a block.
        pose.translate(-0.5F, 0, -0.5F);
        BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1, state.ageInTicks, 0, BeaconRenderer.MAX_RENDER_Y, WHITE, beam * 0.6F, beam);
        pose.popPose();
    }

    /** As those out of the dying Ender Dragon, but only upwards. */
    private static void rays(PoseStack.Pose pose, VertexConsumer buffer, float age, float size, float bright) {
        RandomSource random = RandomSource.createThreadLocalInstance(RAYS);
        for (int i = 0; i < RAYS; i++) {
            float yaw = random.nextFloat() * 360 + age * (random.nextFloat() - 0.5F) * 2;
            Vec3 way = Vec3.directionFromRotation(-8 - random.nextFloat() * 75, yaw);
            Vec3 across = Vec3.directionFromRotation(0, yaw + 90);
            Vec3 up = across.cross(way);
            Vec3 end = way.scale(RAY_LENGTH * size * (0.5 + random.nextFloat()));
            float width = RAY_WIDTH * size * (0.5F + random.nextFloat());
            Vector3f[] corners = new Vector3f[3];
            for (int corner = 0; corner < 3; corner++) {
                float angle = corner * Mth.TWO_PI / 3;
                corners[corner] = end.add(across.scale(width * Mth.cos(angle))).add(up.scale(width * Mth.sin(angle))).toVector3f();
            }
            int inside = ARGB.color((int) (200 * bright), WHITE);
            int outside = ARGB.color(0, PALE);
            for (int side = 0; side < 3; side++) {
                buffer.addVertex(pose, 0, 0, 0).setColor(inside);
                buffer.addVertex(pose, corners[side]).setColor(outside);
                buffer.addVertex(pose, corners[(side + 1) % 3]).setColor(outside);
            }
        }
    }

    /** What to draw in one frame. */
    static final class State extends BeastRenderState {
        /** For how many ticks it has been changing into the boss of these lands, or 0. */
        private float changing;
        private Lands next;
        private float gone;
        /** Ticks since the light has burst, or less than 0 before that. */
        private float sinceBurst;
        /** How much light there is, from 0 to 1. */
        private float light;
        /** Where that comes from, seen from its feet. */
        private Vec3 toHeart;
    }

    private static final class Model extends BeastModel<State> {
        private static final int SCRAPS = 40;
        /** Ticks until a scrap is gone and the next one breaks off in its place. */
        private static final float SCRAP_LIVES = 50;
        /** Spreads them evenly over that time, however many there are, so that they never come all at once. */
        private static final float GOLDEN_RATIO = 0.618034F;
        /** When the rune begins to change, and when it is that of the next boss. */
        private static final int RUNE_TURNS = 4;
        private static final int RUNE_STOPS = 28;
        private static final float RUNE_SLOWS = 90;

        private final KeyframeAnimation change;
        private final ModelPart ownRune;
        /** In the order of {@link Lands}. */
        private final List<ModelPart> runes;
        private final List<ModelPart> scraps;

        private Model(ModelPart root) {
            super(root, ANIMATIONS, "head");
            change = FounderAnimations.CHANGE.bake(root);
            Function<String, ModelPart> parts = root.createPartLookup();
            ownRune = parts.apply("rune_own");
            runes = IntStream.rangeClosed(1, Lands.values().length).mapToObj(i -> parts.apply("rune_" + i)).toList();
            scraps = IntStream.rangeClosed(1, SCRAPS).mapToObj(i -> parts.apply("scrap_" + i)).toList();
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            root().visible = state.gone < 1 || state.deathTime == 0;
            if (state.changing > 0) {
                resetPose();
                change.apply((long) (state.changing * 50), 1);
            }
            int shown = rune(state);
            ownRune.visible = shown < 0;
            for (int i = 0; i < runes.size(); i++) {
                runes.get(i).visible = i == shown;
            }
            for (int i = 0; i < SCRAPS; i++) {
                float age = state.ageInTicks / SCRAP_LIVES + i * GOLDEN_RATIO;
                breakOff(scraps.get(i), age - Mth.floor(age), i, state);
            }
        }

        /** Runs through the runes, slower and slower, up to that of the next boss. -1 stands for its own. */
        private int rune(State state) {
            if (state.changing < RUNE_TURNS) {
                return -1;
            }
            float left = Math.max(0, RUNE_STOPS - state.changing);
            return Math.floorMod(state.next.ordinal() - (int) (left * left / RUNE_SLOWS), runes.size());
        }

        /** Up and away from its broken side, and behind it when it moves. @param done from 0, still on the robe, to 1, gone */
        private static void breakOff(ModelPart scrap, float done, int number, State state) {
            float far = done * (1 + 2 * state.gone);
            scrap.x -= far * (4 + number % 5 * 2);
            scrap.y -= far * (8 + number % 4 * 3);
            scrap.z += far * ((number % 3 - 1) * 4 + 16 * state.walkAnimationSpeed);
            scrap.xRot += done * 2;
            scrap.zRot += done * 3;
            scrap.xScale = scrap.yScale = Math.min(1, Math.min(done * 10, (1 - done) * 3)) * (1 + 0.5F * state.gone);
        }
    }
}
