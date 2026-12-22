package net.apertyotis.createandesiteabound.content.fluids.hyper;

public interface FlowEx {
    enum DetachResult {
        NOT_ATTACHED, STILL_SHARED, LAST_OWNER_REMOVED
    }

    void caa$attach(NetworkState state);
    DetachResult caa$detach(NetworkState state);
    boolean caa$hasValidOwner();

    boolean caa$isOrphaned();
    void caa$invalidateOwners();
}
