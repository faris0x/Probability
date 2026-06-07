package net.faris.probability;

public class VelocityTracker {
    private double pendingMotionX;
    private double pendingMotionY;
    private double pendingMotionZ;
    private long pendingNanos;
    private boolean hasPending;

    public void applyVelocity(double x, double y, double z, long nowNanos) {
        pendingMotionX = x;
        pendingMotionY = y;
        pendingMotionZ = z;
        pendingNanos = nowNanos;
        hasPending = true;
    }

    public boolean checkMotion(double deltaX, double deltaY, double deltaZ, long nowNanos) {
        if (!hasPending) return false;
        if (nowNanos - pendingNanos > 200_000_000) return false;

        double expectedX = pendingMotionX;
        double expectedY = pendingMotionY;
        double expectedZ = pendingMotionZ;

        double dx = Math.abs(deltaX - expectedX);
        double dy = Math.abs(deltaY - expectedY);
        double dz = Math.abs(deltaZ - expectedZ);

        hasPending = false;
        return dx > 0.001 && dy > 0.001 && dz > 0.001;
    }

    public boolean hasPendingVelocity() {
        return hasPending;
    }

    public double getPendingMotionY() {
        return pendingMotionY;
    }

    public double getPendingMotionX() {
        return pendingMotionX;
    }

    public double getPendingMotionZ() {
        return pendingMotionZ;
    }
}
