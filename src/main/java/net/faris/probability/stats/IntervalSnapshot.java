package net.faris.probability.stats;

import java.util.HashMap;
import java.util.Map;

public class IntervalSnapshot {
    private final String playerUuid;
    private final String worldName;
    private final long startMs;
    private final long endMs;
    private final int pingBucket;
    private final double tpsAvg;
    private final Map<ObservableKey, ObservableResult> results;
    private final long timestamp;

    public IntervalSnapshot(String playerUuid, String worldName, long startMs, long endMs,
                            int pingBucket, double tpsAvg,
                            Map<ObservableKey, ObservableResult> results) {
        this.playerUuid = playerUuid;
        this.worldName = worldName;
        this.startMs = startMs;
        this.endMs = endMs;
        this.pingBucket = pingBucket;
        this.tpsAvg = tpsAvg;
        this.results = new HashMap<>(results);
        this.timestamp = System.currentTimeMillis();
    }

    public String playerUuid() { return playerUuid; }
    public String worldName() { return worldName; }
    public long startMs() { return startMs; }
    public long endMs() { return endMs; }
    public int pingBucket() { return pingBucket; }
    public double tpsAvg() { return tpsAvg; }
    public Map<ObservableKey, ObservableResult> results() { return results; }
    public long timestamp() { return timestamp; }
}
