package dev.spellbeasts.util;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Runs something on the server a few ticks from now. For effects only: what is still waiting is lost when the server stops. */
public final class Later {
    private static final List<Task> TASKS = new ArrayList<>();

    /** @param ticks how long to wait, at least 1 */
    public static void run(int ticks, Runnable action) {
        TASKS.add(new Task(Math.max(1, ticks), action));
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        // In singleplayer the next world must not run what the last one left behind.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
    }

    private static void tick() {
        List<Runnable> due = new ArrayList<>();
        TASKS.removeIf(task -> {
            boolean isDue = --task.ticksLeft <= 0;
            if (isDue) {
                due.add(task.action);
            }
            return isDue;
        });
        // Run after the loop, because an action may add new tasks.
        due.forEach(Runnable::run);
    }

    /** One waiting action. */
    private static final class Task {
        private int ticksLeft;
        private final Runnable action;

        private Task(int ticksLeft, Runnable action) {
            this.ticksLeft = ticksLeft;
            this.action = action;
        }
    }

    private Later() {
    }
}
