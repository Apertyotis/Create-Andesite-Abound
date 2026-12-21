package net.apertyotis.createandesiteabound.content.fluids;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/** Identity of a single traversal. Flows can retain it without retaining the network or world. */
public final class NetworkState {
    final LongSet involvedChunks = new LongOpenHashSet(2);
    private boolean valid = true;

    public boolean isValid() {
        return valid;
    }

    public void invalidate() {
        valid = false;
    }
}
