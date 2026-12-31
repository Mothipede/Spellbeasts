package dev.spellbeasts.client.beast;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Plays the animations of any {@link dev.spellbeasts.beast.Fighter}. The model's parts come from the art kit and must include
 * one named {@code whole}. Parts named {@code rare_1}, {@code rare_2} and so on are only there on a rare beast.
 */
public class BeastModel<S extends BeastRenderState> extends EntityModel<S> {
    /** The walk speeds, as the game measures them, between which walking turns into running. */
    private static final float RUN_FROM = 0.6F;
    private static final float RUN_FULLY = 0.8F;
    private static final int MOST_RARE_PARTS = 24;

    private final KeyframeAnimation idle;
    private final Cycle walk;
    private final @Nullable Cycle run;
    private final KeyframeAnimation open;
    private final KeyframeAnimation death;
    /** For those that walk and fly: played in the air when it does nothing else. Null if it has no such movement. */
    private final @Nullable KeyframeAnimation fly;
    private final Map<String, KeyframeAnimation> attacks;
    private final @Nullable KeyframeAnimation eat;
    private final @Nullable KeyframeAnimation sleep;
    private final ModelPart whole;
    private final @Nullable ModelPart lookPart;
    private final List<ModelPart> rareParts;
    /** The halo of a super rare spell boss. It turns. Null for all others. */
    private final @Nullable ModelPart halo;

    /** @param lookPart the part that turns to look at things, usually {@code neck} or {@code head}; null for none */
    public BeastModel(ModelPart root, BeastAnimations animations, @Nullable String lookPart) {
        super(root);
        idle = animations.idle().bake(root);
        walk = new Cycle(root, animations.walk());
        run = animations.run() == null ? null : new Cycle(root, animations.run());
        open = animations.open().bake(root);
        death = animations.death().bake(root);
        fly = animations.attacks().containsKey("fly") ? animations.attacks().get("fly").bake(root) : null;
        attacks = animations.attacks().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().bake(root)));
        eat = animations.eat() == null ? null : animations.eat().bake(root);
        sleep = animations.sleep() == null ? null : animations.sleep().bake(root);
        whole = root.getChild("whole");
        rareParts = IntStream.rangeClosed(1, MOST_RARE_PARTS).mapToObj(i -> root.createPartLookup().apply("rare_" + i))
                .filter(Objects::nonNull).toList();
        halo = root.createPartLookup().apply("halo");
        this.lookPart = lookPart == null ? null : root.createPartLookup().apply(lookPart);
    }

    boolean hasAnimationFor(String attack) {
        return attacks.containsKey(attack);
    }

    /** Not every beast can, because by themselves none does. */
    public boolean canEat() {
        return eat != null;
    }

    public boolean canSleep() {
        return sleep != null;
    }

    /** Eats or sleeps, as far as it has settled down to it. */
    protected final void applyCalm(S state) {
        if (eat != null && state.eating > 0) {
            eat.apply((long) (state.ageInTicks * 50), state.eating);
        }
        if (sleep != null && state.sleeping > 0) {
            sleep.apply((long) (state.ageInTicks * 50), state.sleeping);
        }
    }

    @Override
    public void setupAnim(S state) {
        super.setupAnim(state);
        rareParts.forEach(part -> part.visible = state.isRare);
        if (halo != null) {
            state.aura.turn(halo);
        }
        if (state.deathTime > 0) {
            death.apply((long) (state.deathTime * 50), 1);
        } else if (state.isOpen) {
            open.apply(state.action, state.ageInTicks);
        } else if (state.attack != null) {
            attacks.get(state.attack).apply(state.action, state.ageInTicks);
            if (lookPart != null) {
                // Most attacks keep the head straight.
                lookPart.yRot += state.yRot * Mth.DEG_TO_RAD;
            }
        } else {
            move(state);
            if (fly != null && state.flight > 0) {
                fly.apply((long) (state.ageInTicks * 50), state.flight);
            }
        }
    }

    private void move(S state) {
        float moving = Math.min(state.walkAnimationSpeed * 4, 1);
        float running = run == null ? 0
                : Math.clamp((state.walkAnimationSpeed - RUN_FROM) / (RUN_FULLY - RUN_FROM), 0, 1);
        // It lies down and gets up again smoothly: one movement fades out while the other comes in.
        float upright = state.upright();
        idle.apply((long) (state.ageInTicks * 50), (1 - moving) * upright);
        applyCalm(state);
        walk.play(state.walkAnimationPos, moving * (1 - running));
        if (run != null) {
            run.play(state.walkAnimationPos, moving * running);
        }
        if (state.isWeak) {
            // A limp: it sinks to one side with every other step.
            whole.zRot += Math.max(0, Mth.sin(state.walkAnimationPos * 0.8F)) * 0.12F * moving;
        }
        if (lookPart != null) {
            lookPart.yRot += Math.clamp(state.yRot, -50, 50) * upright * Mth.DEG_TO_RAD;
            lookPart.xRot += Math.clamp(state.xRot, -40, 40) * upright * Mth.DEG_TO_RAD;
        }
    }

    /** A walking cycle, played so fast that the feet don't slide. */
    private static final class Cycle {
        private final KeyframeAnimation animation;
        private final float millisPerStep;

        private Cycle(ModelPart root, BeastAnimations.Gait gait) {
            animation = gait.cycle().bake(root);
            // The game's walk position goes up by 4 for each block.
            millisPerStep = gait.cycle().lengthInSeconds() * 1000 / gait.blocks() / 4;
        }

        private void play(float walkPosition, float strength) {
            animation.apply((long) (walkPosition * millisPerStep), strength);
        }
    }
}
