package net.faris.probability.stats.config;

import net.faris.probability.stats.HistogramStrategy;
import net.faris.probability.stats.ObsType;

import java.util.*;

public class StatsConfig {
    private boolean engineEnabled = true;
    private String persistenceType = "memory";
    private String sqlitePath = "./plugins/Probability/data/baseline.db";
    private int pruneIntervalHours = 24;
    private boolean rawObservationsEnabled = false;
    private double rawSampleRate = 0.1;

    private final Map<ObsType, ObservableConfig> observables = new EnumMap<>(ObsType.class);
    private double empiricalPercentile = 99.5;
    private int minSamplesForThreshold = 100;
    private double globalFallbackThreshold = 50.0;

    private double selfDecayHalfLifeIntervals = 10;
    private double worldDecayHalfLifeIntervals = 20;
    private int pingBucketWidthMs = 50;
    private int minPlayersPerBucket = 5;
    private boolean contextSplitEnabled = true;

    private int intervalDurationMs = 5000;
    private int minSamplesPerInterval = 10;

    private int trendWindowSize = 100;
    private double spikeZScoreThreshold = 3.0;
    private double driftSlopeThreshold = 0.5;
    private double stepChangePValue = 0.01;
    private double jitterCvThreshold = 1.5;
    private double tooConsistentStdThreshold = 0.1;

    private double confidenceThreshold = 0.8;
    private int minFlaggedIntervals = 3;
    private int cooldownIntervals = 3;
    private double suspicionDecayHalfLife = 5;

    public StatsConfig() {
        for (ObsType obs : ObsType.values()) {
            observables.put(obs, new ObservableConfig(true, true, hasLegacyFallback(obs)));
        }
    }

    public boolean engineEnabled() { return engineEnabled; }
    public String persistenceType() { return persistenceType; }
    public String sqlitePath() { return sqlitePath; }
    public int pruneIntervalHours() { return pruneIntervalHours; }
    public boolean rawObservationsEnabled() { return rawObservationsEnabled; }
    public double rawSampleRate() { return rawSampleRate; }

    public ObservableConfig observable(ObsType obs) { return observables.get(obs); }
    public Map<ObsType, ObservableConfig> observables() { return Collections.unmodifiableMap(observables); }

    public double empiricalPercentile() { return empiricalPercentile; }
    public int minSamplesForThreshold() { return minSamplesForThreshold; }
    public double globalFallbackThreshold() { return globalFallbackThreshold; }

    public double selfDecayHalfLifeIntervals() { return selfDecayHalfLifeIntervals; }
    public double worldDecayHalfLifeIntervals() { return worldDecayHalfLifeIntervals; }
    public int pingBucketWidthMs() { return pingBucketWidthMs; }
    public int minPlayersPerBucket() { return minPlayersPerBucket; }
    public boolean contextSplitEnabled() { return contextSplitEnabled; }

    public int intervalDurationMs() { return intervalDurationMs; }
    public int minSamplesPerInterval() { return minSamplesPerInterval; }

    public int trendWindowSize() { return trendWindowSize; }
    public double spikeZScoreThreshold() { return spikeZScoreThreshold; }
    public double driftSlopeThreshold() { return driftSlopeThreshold; }
    public double stepChangePValue() { return stepChangePValue; }
    public double jitterCvThreshold() { return jitterCvThreshold; }
    public double tooConsistentStdThreshold() { return tooConsistentStdThreshold; }

    public double confidenceThreshold() { return confidenceThreshold; }
    public int minFlaggedIntervals() { return minFlaggedIntervals; }
    public int cooldownIntervals() { return cooldownIntervals; }
    public double suspicionDecayHalfLife() { return suspicionDecayHalfLife; }

    public HistogramStrategy strategyFor(ObsType obs) {
        switch (obs) {
            case GCD_VALUE: return HistogramStrategy.SPARSE;
            case PACKET_TIMING: return HistogramStrategy.LOG;
            default: return HistogramStrategy.LINEAR;
        }
    }

    private static boolean hasLegacyFallback(ObsType obs) {
        switch (obs) {
            case MOVEMENT_DELTA_XZ:
            case MOVEMENT_DELTA_Y:
                return true;
            case PACKET_TIMING:
                return true;
            case ATTACK_DISTANCE:
                return true;
            default:
                return false;
        }
    }
}
