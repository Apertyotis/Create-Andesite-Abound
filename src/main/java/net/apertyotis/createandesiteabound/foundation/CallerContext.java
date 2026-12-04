package net.apertyotis.createandesiteabound.foundation;

import java.util.function.Supplier;

public class CallerContext {
    public static final ThreadLocal<Object> CONTEXT = new ThreadLocal<>();

    public static void withContext(Object context, Runnable action) {
        Object previous = CONTEXT.get();
        CONTEXT.set(context);
        try {
            action.run();
        } finally {
            if (previous == null)
                CONTEXT.remove();
            else
                CONTEXT.set(previous);
        }
    }

    public static <T> T getWithContext(Object context, Supplier<T> action) {
        Object previous = CONTEXT.get();
        CONTEXT.set(context);
        try {
            return action.get();
        } finally {
            if (previous == null)
                CONTEXT.remove();
            else
                CONTEXT.set(previous);
        }
    }
}
