package net.faris.probability.stats.store;

import net.faris.probability.stats.*;

import java.util.Map;

public interface BaselineStore {
    void saveInterval(IntervalSnapshot snapshot);
    void saveWorldBaseline(String world, ObservableKey key, Histogram histogram, double weight);
    void saveSelfBaseline(String playerUuid, ObservableKey key, Histogram histogram, double weight);
    void recordThresholdSample(ObsType observable, Context context, int pingBucket, double gValue);
    void recordRawObservation(String playerUuidHash, ObsType observable, double value, Context context, long timestamp);

    Histogram loadWorldBaseline(String world, ObservableKey key, int pingBucket);
    Histogram loadSelfBaseline(String playerUuid, ObservableKey key);
    double getPercentileThreshold(ObsType observable, Context context, int pingBucket, double percentile);
    double getGlobalFallbackThreshold();

    Map<ObservableKey, Histogram> loadAllWorldBaselines(String world, int pingBucket);
    Map<ObservableKey, Histogram> loadAllSelfBaselines(String playerUuid);

    void prune();
    void close();
}
