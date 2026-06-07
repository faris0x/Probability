package net.faris.probability;

public class FlightCheck {
    private static final double GRAVITY = 0.08;
    private static final double MAX_VERTICAL_UP = 0.45;
    private static final double MAX_VERTICAL_DOWN = 6.0;
    private static final double HOVER_TOLERANCE = 0.005;
    private static final double GROUND_SPOOF_TOLERANCE = 0.001;
    private static final int HOVER_TICKS = 5;
    private static final double KB_TOLERANCE = 0.05;

    private final double maxHorizontalSpeed;
    private final VelocityTracker velocityTracker;
    private final Object lock = new Object();

    private double prevY;
    private double prevX;
    private double prevZ;
    private boolean hasPrev;
    private long prevNanos;
    private int consecutiveFlags;
    private boolean wasOnGround;
    private int airTicks;
    private long airStartNanos;

    public FlightCheck(double maxHorizontalSpeed, VelocityTracker velocityTracker) {
        this.maxHorizontalSpeed = maxHorizontalSpeed;
        this.velocityTracker = velocityTracker;
    }

    public boolean check(double x, double y, double z, boolean onGround, long nowNanos) {
        synchronized (lock) {
            if (!hasPrev) {
                prevX = x; prevY = y; prevZ = z;
                prevNanos = nowNanos;
                wasOnGround = onGround;
                hasPrev = true;
                return false;
            }

            double deltaX = x - prevX;
            double deltaY = y - prevY;
            double deltaZ = z - prevZ;
            long deltaNanos = nowNanos - prevNanos;
            double deltaTicks = deltaNanos / 50_000_000.0;
            if (deltaTicks < 0.5 || deltaTicks > 5.0) return false;

            double perTickDeltaY = deltaY / deltaTicks;
            double horizSpeed = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) / deltaTicks;

            // Track air time
            if (!onGround && !wasOnGround) {
                airTicks++;
                if (airStartNanos == 0) airStartNanos = nowNanos;
            } else if (!onGround && wasOnGround) {
                airTicks = 1;
                airStartNanos = nowNanos;
            } else {
                airTicks = 0;
                airStartNanos = 0;
            }

            boolean flagged = false;

            // 1. Anti-knockback check
            if (velocityTracker.hasPendingVelocity()) {
                double kbX = velocityTracker.getPendingMotionX();
                double kbY = velocityTracker.getPendingMotionY();
                double kbZ = velocityTracker.getPendingMotionZ();
                double expDeltaY = (kbY * deltaTicks) - (GRAVITY * deltaTicks * deltaTicks / 2);
                boolean matchX = Math.abs((deltaX / deltaTicks) - kbX) <= KB_TOLERANCE;
                boolean matchZ = Math.abs((deltaZ / deltaTicks) - kbZ) <= KB_TOLERANCE;
                boolean matchY = Math.abs(perTickDeltaY - expDeltaY / deltaTicks) <= KB_TOLERANCE * 2;
                if (!matchX || !matchZ || !matchY) {
                    flagged = true;
                }
            }

            // 2. Hover check: airborne for > N ticks with almost no vertical movement
            if (!onGround && airTicks >= HOVER_TICKS && Math.abs(perTickDeltaY) < HOVER_TOLERANCE) {
                flagged = true;
            }

            // 3. Horizontal speed while airborne
            if (!onGround && horizSpeed > maxHorizontalSpeed && airTicks >= 2) {
                flagged = true;
            }

            // 4. Ground spoof: says on ground but has significant vertical velocity
            if (onGround && !wasOnGround && Math.abs(deltaY) > GROUND_SPOOF_TOLERANCE) {
                flagged = true;
            }
            // 5. Vertical speed limits
            if (perTickDeltaY > MAX_VERTICAL_UP) {
                flagged = true;
            }
            if (perTickDeltaY < -MAX_VERTICAL_DOWN) {
                flagged = true;
            }

            if (flagged) {
                consecutiveFlags++;
            } else {
                if (consecutiveFlags > 0) consecutiveFlags--;
            }

            prevX = x; prevY = y; prevZ = z;
            prevNanos = nowNanos;
            wasOnGround = onGround;

            return flagged && consecutiveFlags >= 2;
        }
    }

    public int getConsecutiveFlags() {
        return consecutiveFlags;
    }
}
