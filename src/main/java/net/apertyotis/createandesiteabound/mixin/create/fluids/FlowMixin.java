package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.simibubi.create.content.fluids.PipeConnection;
import net.apertyotis.createandesiteabound.content.fluids.FlowEx;
import net.apertyotis.createandesiteabound.content.fluids.NetworkState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = PipeConnection.Flow.class, remap = false)
public abstract class FlowMixin implements FlowEx {
    @Unique
    private NetworkState caa$owner;
    @Unique
    private List<NetworkState> caa$otherOwners;

    @Override
    public void caa$attach(NetworkState state) {
        if (!state.isValid() || caa$owner == state)
            return;
        if (caa$otherOwners != null) {
            for (int i = caa$otherOwners.size() - 1; i >= 0; i--) {
                NetworkState other = caa$otherOwners.get(i);
                if (other == state)
                    return;
                if (!other.isValid())
                    caa$otherOwners.remove(i);
            }
        }
        if (caa$owner == null || !caa$owner.isValid()) {
            caa$owner = state;
            return;
        }
        if (caa$otherOwners == null)
            caa$otherOwners = new ArrayList<>(2);
        caa$otherOwners.add(state);
    }

    @Override
    public DetachResult caa$detach(NetworkState state) {
        if (caa$owner == state) {
            caa$owner = null;
        } else if (caa$otherOwners == null || !caa$otherOwners.remove(state)) {
            return DetachResult.NOT_ATTACHED;
        }

        if (caa$otherOwners != null) {
            if (caa$owner == null && !caa$otherOwners.isEmpty())
                caa$owner = caa$otherOwners.remove(caa$otherOwners.size() - 1);
            if (caa$otherOwners.isEmpty())
                caa$otherOwners = null;
        }
        return caa$hasValidOwner() ? DetachResult.STILL_SHARED : DetachResult.LAST_OWNER_REMOVED;
    }

    @Override
    public boolean caa$hasValidOwner() {
        if (caa$owner != null && caa$owner.isValid())
            return true;
        if (caa$otherOwners != null)
            for (NetworkState state : caa$otherOwners)
                if (state.isValid())
                    return true;
        return false;
    }

    @Override
    public boolean caa$isOrphaned() {
        return caa$owner != null && !caa$hasValidOwner();
    }

    @Override
    public void caa$invalidateOwners() {
        if (caa$owner != null)
            caa$owner.invalidate();
        if (caa$otherOwners != null)
            for (NetworkState state : caa$otherOwners)
                state.invalidate();
    }
}
