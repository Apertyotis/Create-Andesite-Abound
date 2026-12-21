package net.apertyotis.createandesiteabound.content.fluids;

public interface FlowEx {
    enum DetachResult {
        NOT_ATTACHED, STILL_SHARED, LAST_OWNER_REMOVED
    }

    void caa$attach(NetworkState state);
    DetachResult caa$detach(NetworkState state);
    boolean caa$hasValidOwner();

    // New and deserialized flows have never been claimed and are not orphans.
    boolean caa$isOrphaned();
    void caa$invalidateOwners();
}
