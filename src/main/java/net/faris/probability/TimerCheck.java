package net.faris.probability;

public class TimerCheck {
    private static final int MIN_PACKETS_PER_SECOND = 15;
    private static final int REQUIRED_SAMPLES = 3;

    private final int maxPacketsPerSecond;
    private final long graceNanos;

    private final Object lock = new Object();
    private int packetCount;
    private long secondStart;
    private int consecutiveViolations;
    private long lastPacketNanos;
    private long totalIntervals;
    private long zeroIntervalCount;
    private long connectNanos;

    private int lastWindowCount;
    private long lastCompletionNanos;
    private boolean windowJustCompleted;

    public TimerCheck(int maxPacketsPerSecond, int graceSeconds) {
        this.maxPacketsPerSecond = maxPacketsPerSecond;
        this.graceNanos = graceSeconds * 1_000_000_000L;
    }

    public boolean check(long nowNanos) {
        synchronized (lock) {
            windowJustCompleted = false;

            if (secondStart == 0) {
                connectNanos = nowNanos;
                secondStart = nowNanos;
                lastPacketNanos = nowNanos;
                packetCount = 1;
                return false;
            }

            if (lastPacketNanos > 0) {
                long interval = nowNanos - lastPacketNanos;
                if (interval < 100_000) {
                    zeroIntervalCount++;
                }
                totalIntervals++;
            }
            lastPacketNanos = nowNanos;

            packetCount++;
            long elapsed = nowNanos - secondStart;

            if (elapsed >= 1_000_000_000) {
                boolean flagged = false;
                lastWindowCount = packetCount;
                lastCompletionNanos = nowNanos;
                windowJustCompleted = true;

                if (nowNanos - connectNanos < graceNanos) {
                    // In grace period — don't flag, just observe
                } else if (packetCount > maxPacketsPerSecond) {
                    consecutiveViolations++;
                    flagged = true;
                } else if (packetCount < MIN_PACKETS_PER_SECOND) {
                    if (consecutiveViolations > 0) {
                        consecutiveViolations = 0;
                    }
                } else {
                    if (consecutiveViolations > 0) {
                        consecutiveViolations--;
                    }
                }

                packetCount = 0;
                secondStart = nowNanos;
                totalIntervals = 0;
                zeroIntervalCount = 0;

                return flagged;
            }

            return false;
        }
    }

    public boolean isWindowJustCompleted() {
        return windowJustCompleted;
    }

    public int getPacketCount() {
        return lastWindowCount;
    }

    public int getConsecutiveViolations() {
        return consecutiveViolations;
    }
}
