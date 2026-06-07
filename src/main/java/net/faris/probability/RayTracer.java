package net.faris.probability;

public class RayTracer {
    public static double distanceToAABB(Vec3D eye, AxisAlignedBB bb) {
        double closestX = clamp(eye.getX(), bb.getMinX(), bb.getMaxX());
        double closestY = clamp(eye.getY(), bb.getMinY(), bb.getMaxY());
        double closestZ = clamp(eye.getZ(), bb.getMinZ(), bb.getMaxZ());

        double dx = eye.getX() - closestX;
        double dy = eye.getY() - closestY;
        double dz = eye.getZ() - closestZ;

        return Math.sqrt(dx*dx + dy*dy + dz*dz);
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
