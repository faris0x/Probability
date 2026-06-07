package net.faris.probability;

public class PendingAttack {
    private final int entityId;
    private final long nanos;

    public PendingAttack(int entityId, long nanos) {
        this.entityId = entityId;
        this.nanos = nanos;
    }

    public int getEntityId() { return entityId; }
    public long getNanos() { return nanos; }
}
