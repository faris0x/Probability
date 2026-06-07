package net.faris.probability.stats.store;

import net.faris.probability.stats.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class MemoryStore implements BaselineStore {
    private final double globalFallbackThreshold;
    private final Map<String, Map<ObservableKey, BaselineEntry>> worldBaselines = new ConcurrentHashMap<>();
    private final Map<String, Map<ObservableKey, BaselineEntry>> selfBaselines = new ConcurrentHashMap<>();
    private final Map<String, List<Double>> thresholdHistory = new ConcurrentHashMap<>();
    private final List<IntervalSnapshot> intervalHistory = Collections.synchronizedList(new ArrayList<>());
    private int maxIntervals = 100000;

    public MemoryStore(double globalFallbackThreshold) {
        this.globalFallbackThreshold = globalFallbackThreshold;
    }

    @Override
    public void saveInterval(IntervalSnapshot snapshot) {
        intervalHistory.add(snapshot);
        while (intervalHistory.size() > maxIntervals) {
            intervalHistory.remove(0);
        }
    }

    @Override
    public void saveWorldBaseline(String world, ObservableKey key, Histogram histogram, double weight) {
        worldBaselines.computeIfAbsent(world, k -> new ConcurrentHashMap<>())
                .put(key, new BaselineEntry(histogram, weight));
    }

    @Override
    public void saveSelfBaseline(String playerUuid, ObservableKey key, Histogram histogram, double weight) {
        selfBaselines.computeIfAbsent(playerUuid, k -> new ConcurrentHashMap<>())
                .put(key, new BaselineEntry(histogram, weight));
    }

    @Override
    public void recordThresholdSample(ObsType observable, Context context, int pingBucket, double gValue) {
        String key = observable.configKey() + "/" + context.name().toLowerCase() + "/" + pingBucket;
        thresholdHistory.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<>())).add(gValue);
        List<Double> list = thresholdHistory.get(key);
        while (list.size() > 10000) {
            list.remove(0);
        }
    }

    @Override
    public void recordRawObservation(String playerUuidHash, ObsType observable, double value, Context context, long timestamp) {
    }

    @Override
    public Histogram loadWorldBaseline(String world, ObservableKey key, int pingBucket) {
        Map<ObservableKey, BaselineEntry> worldData = worldBaselines.get(world);
        if (worldData == null) return null;
        BaselineEntry entry = worldData.get(key);
        return entry != null ? entry.histogram.clone() : null;
    }

    @Override
    public Histogram loadSelfBaseline(String playerUuid, ObservableKey key) {
        Map<ObservableKey, BaselineEntry> selfData = selfBaselines.get(playerUuid);
        if (selfData == null) return null;
        BaselineEntry entry = selfData.get(key);
        return entry != null ? entry.histogram.clone() : null;
    }

    @Override
    public double getPercentileThreshold(ObsType observable, Context context, int pingBucket, double percentile) {
        String key = observable.configKey() + "/" + context.name().toLowerCase() + "/" + pingBucket;
        List<Double> values = thresholdHistory.get(key);
        if (values == null || values.size() < 100) return globalFallbackThreshold;

        double[] sorted = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        int idx = (int) Math.ceil(percentile / 100.0 * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(idx, sorted.length - 1))];
    }

    @Override
    public double getGlobalFallbackThreshold() {
        return globalFallbackThreshold;
    }

    @Override
    public Map<ObservableKey, Histogram> loadAllWorldBaselines(String world, int pingBucket) {
        Map<ObservableKey, Histogram> result = new HashMap<>();
        Map<ObservableKey, BaselineEntry> worldData = worldBaselines.get(world);
        if (worldData != null) {
            for (Map.Entry<ObservableKey, BaselineEntry> entry : worldData.entrySet()) {
                result.put(entry.getKey(), entry.getValue().histogram.clone());
            }
        }
        return result;
    }

    @Override
    public Map<ObservableKey, Histogram> loadAllSelfBaselines(String playerUuid) {
        Map<ObservableKey, Histogram> result = new HashMap<>();
        Map<ObservableKey, BaselineEntry> selfData = selfBaselines.get(playerUuid);
        if (selfData != null) {
            for (Map.Entry<ObservableKey, BaselineEntry> entry : selfData.entrySet()) {
                result.put(entry.getKey(), entry.getValue().histogram.clone());
            }
        }
        return result;
    }

    @Override
    public void prune() {
        intervalHistory.clear();
    }

    @Override
    public void close() {
        prune();
    }

    private static class BaselineEntry {
        final Histogram histogram;
        double weight;

        BaselineEntry(Histogram histogram, double weight) {
            this.histogram = histogram;
            this.weight = weight;
        }
    }
}
