package dev.spellbeasts.test.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/**
 * Lets a test plan something for later from within something planned, such as a {@code runAfterDelay} in an {@code onEachTick}. The
 * game adds it to the list that it is going through, which now and then crashes the whole run.
 */
@Mixin(GameTestInfo.class)
abstract class GameTestInfoMixin {
    @Shadow
    @Final
    private Object2LongMap<Runnable> runAtTickTimeMap;
    @Unique
    private boolean goingThroughThem;
    @Unique
    private final Map<Runnable, Long> plannedMeanwhile = new LinkedHashMap<>();

    @WrapMethod(method = "tickInternal")
    private void addWhatWasPlannedMeanwhile(Operation<Void> original) {
        goingThroughThem = true;
        try {
            original.call();
        } finally {
            goingThroughThem = false;
            plannedMeanwhile.forEach((task, time) -> runAtTickTimeMap.put(task, time.longValue()));
            plannedMeanwhile.clear();
        }
    }

    @WrapMethod(method = "setRunAtTickTime")
    private void planLater(long time, Runnable task, Operation<Void> original) {
        if (goingThroughThem) {
            plannedMeanwhile.put(task, time);
        } else {
            original.call(time, task);
        }
    }
}
