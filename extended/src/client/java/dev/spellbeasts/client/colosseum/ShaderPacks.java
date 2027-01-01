package dev.spellbeasts.client.colosseum;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Tells whether the player uses a shader pack. Iris, which loads them, isn't needed to play, so it is only used by name here. */
public final class ShaderPacks {
    private static @Nullable Object iris;
    private static @Nullable Method inUse;

    static {
        if (FabricLoader.getInstance().isModLoaded("iris")) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                inUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("This version of Iris is not like the ones we know", e);
            }
        }
    }

    public static boolean inUse() {
        try {
            return inUse != null && (boolean) inUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private ShaderPacks() {
    }
}
