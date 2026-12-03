package net.apertyotis.createandesiteabound.foundation;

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
}
