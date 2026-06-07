package net.faris.probability;

import java.util.Deque;

public class ReachCheck {
    private static final double MAX_REACH = 3.0;
    private static final double PING_COMPENSATION_PER_MS = 0.005;

    private boolean flagged;
    private String debugInfo;

    public boolean check(PlayerData data, PositionEntry currentPos,
                         double victimMinX, double victimMinY, double victimMinZ,
                         double victimMaxX, double victimMaxY, double victimMaxZ,
                         int entityId, long pingMs) {
        flagged = false;
        double threshold = MAX_REACH + (pingMs * PING_COMPENSATION_PER_MS);

        Vec3D eye = new Vec3D(currentPos.getX(),
                currentPos.getY() + 1.62,
                currentPos.getZ());

        AxisAlignedBB victimBB = new AxisAlignedBB(
                victimMinX, victimMinY, victimMinZ,
                victimMaxX, victimMaxY, victimMaxZ);

        double dist = RayTracer.distanceToAABB(eye, victimBB);
        if (dist > threshold) {
            flagged = true;
            debugInfo = String.format(
                    "distance=%.3f threshold=%.3f ping=%dms eye=(%.2f,%.2f,%.2f) victimBB=(%.1f,%.1f,%.1f)-(%.1f,%.1f,%.1f)",
                    dist, threshold, pingMs,
                    eye.getX(), eye.getY(), eye.getZ(),
                    victimMinX, victimMinY, victimMinZ,
                    victimMaxX, victimMaxY, victimMaxZ);
            return true;
        }

        flagged = false;
        return false;
    }

    public boolean isFlagged() {
        return flagged;
    }

    public String getDebugInfo() {
        return debugInfo;
    }
}
