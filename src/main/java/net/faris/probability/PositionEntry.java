package net.faris.probability;

public class PositionEntry {
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;
    private final boolean onGround;
    private final long nanos;

    public PositionEntry(double x, double y, double z, float yaw, float pitch, boolean onGround, long nanos) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.onGround = onGround;
        this.nanos = nanos;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public boolean isOnGround() { return onGround; }
    public long getNanos() { return nanos; }

    @Override
    public String toString() {
        return String.format("(%.2f, %.2f, %.2f) ground=%b", x, y, z, onGround);
    }
}
