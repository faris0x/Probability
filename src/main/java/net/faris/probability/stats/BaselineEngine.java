package net.faris.probability.stats;

import net.faris.probability.stats.config.StatsConfig;
import net.faris.probability.stats.config.ObservableConfig;
import net.faris.probability.stats.store.BaselineStore;
import net.faris.probability.stats.store.MemoryStore;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class BaselineEngine {
    private final StatsConfig config;
    private final BaselineStore store;
    private final Map<String, Map<ObservableKey, WeightedHistogram>> worldBaselines = new ConcurrentHashMap<>();
    private final Map<String, Map<ObservableKey, WeightedHistogram>> selfBaselines = new ConcurrentHashMap<>();
    private final Map<String, Map<ObservableKey, TrendAnalyzer>> trendAnalyzers = new ConcurrentHashMap<>();
    private final Map<String, Map<ObservableKey, Integer>> cooldowns = new ConcurrentHashMap<>();
    private final Map<String, Map<ObservableKey, Double>> suspicionScores = new ConcurrentHashMap<>();
    private int intervalCount = 0;

    public BaselineEngine(StatsConfig config) {
        this.config = config;
        this.store = new MemoryStore(config.globalFallbackThreshold());
    }

    public BaselineEngine(StatsConfig config, BaselineStore store) {
        this.config = config;
        this.store = store;
    }

    public BaselineStore store() { return store; }

    public List<AnomalyReport> processInterval(IntervalSnapshot snapshot) {
        List<AnomalyReport> reports = new ArrayList<>();
        String uuid = snapshot.playerUuid();
        String world = snapshot.worldName();
        int pingBucket = snapshot.pingBucket();
        double tps = snapshot.tpsAvg();
        intervalCount++;

        for (Map.Entry<ObservableKey, ObservableResult> entry : snapshot.results().entrySet()) {
            ObservableKey key = entry.getKey();
            ObservableResult result = entry.getValue();
            ObservableConfig obsConfig = config.observable(key.observable());

            if (!config.engineEnabled() || !obsConfig.enabled()) continue;
            if (result.samplesCount() < config.minSamplesPerInterval()) continue;

            int cooldown = getCooldown(uuid, key);
            if (cooldown > 0) {
                setCooldown(uuid, key, cooldown - 1);
                continue;
            }

            Histogram selfHist = result.intervalHistogram();
            if (selfHist.totalCount() == 0) continue;

            ObservableKey worldKey = new ObservableKey(key.observable(), key.context());

            WeightedHistogram worldBaseline = getWorldBaseline(world, worldKey, pingBucket);
            WeightedHistogram selfBaseline = getSelfBaseline(uuid, worldKey);

            Histogram worldHist = worldBaseline != null ? worldBaseline.histogram() : null;
            Histogram selfHistBaseline = selfBaseline != null ? selfBaseline.histogram() : null;

            double gWorld = 0, gSelf = 0;
            double gWorldThreshold = store.getPercentileThreshold(
                    key.observable(), key.context(), pingBucket, config.empiricalPercentile());
            double gSelfThreshold = gWorldThreshold;

            if (worldHist != null && worldHist.totalCount() >= config.minSamplesForThreshold()) {
                gWorld = GTest.gTest(worldHist, selfHist);
            }

            if (selfHistBaseline != null && selfHistBaseline.totalCount() >= config.minSamplesForThreshold()) {
                gSelf = GTest.gTest(selfHistBaseline, selfHist);
            }

            double divergence = calculateDivergence(gWorld, gSelf);

            store.recordThresholdSample(key.observable(), key.context(), pingBucket, gWorld);

            updateBaseline(world, worldKey, pingBucket, selfHist, config.worldDecayHalfLifeIntervals());
            updateSelfBaseline(uuid, worldKey, selfHist, config.selfDecayHalfLifeIntervals());

            TrendAnalyzer analyzer = getTrendAnalyzer(uuid, key);
            analyzer.addGValue(Math.max(gWorld, gSelf));
            TrendAnalyzer.TrendResult trend = analyzer.analyze();

            double confidence = calculateConfidence(gWorld, gSelf, divergence, gWorldThreshold, trend);

            if ("SPIKE".equals(trend.pattern().name())) {
            }

            boolean flagged = false;
            if (result.samplesCount() >= config.minSamplesPerInterval()) {
                boolean worldFlag = worldHist != null && gWorld > gWorldThreshold;
                boolean selfFlag = selfHistBaseline != null && gSelf > gSelfThreshold;
                boolean divFlag = Math.abs(divergence) > 2.0;
                flagged = worldFlag || selfFlag || divFlag;
            }

            if (flagged && !obsConfig.testMode()) {
                double suspicion = suspicionScores
                        .computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                        .merge(key, confidence, Double::sum);
                flagged = suspicion >= config.confidenceThreshold();
            }

            int[] topBins = findTopBins(worldHist != null ? worldHist : selfHist, selfHist, 3);
            String[] topLabels = new String[topBins.length];
            for (int i = 0; i < topBins.length; i++) {
                topLabels[i] = "bin:" + topBins[i];
            }

            AnomalyReport report = new AnomalyReport(
                    snapshot.playerUuid(), snapshot.playerUuid(),
                    key.observable(), key.context(),
                    gWorld, gSelf, divergence,
                    gWorldThreshold, gSelfThreshold,
                    confidence, trend, topBins, topLabels);

            reports.add(report);
        }

        return reports;
    }

    private double calculateDivergence(double gWorld, double gSelf) {
        double denom = Math.max(gSelf, 0.001);
        return (gWorld - gSelf) / denom;
    }

    private double calculateConfidence(double gWorld, double gSelf, double divergence,
                                       double threshold, TrendAnalyzer.TrendResult trend) {
        double maxRatio = Math.max(gWorld / Math.max(threshold, 0.001),
                gSelf / Math.max(threshold, 0.001));
        double divContribution = Math.abs(divergence) / 5.0;
        double trendContribution = "SPIKE".equals(trend.pattern().name()) ? 0.3 : 0;
        double raw = maxRatio + divContribution + trendContribution;
        return 1.0 - Math.exp(-raw);
    }

    private int[] findTopBins(Histogram expected, Histogram observed, int count) {
        int n = Math.min(expected.bins(), observed.bins());
        double[] contributions = new double[n];
        for (int i = 0; i < n; i++) {
            double e = expected.getCount(i) + 0.5;
            double o = observed.getCount(i) + 0.5;
            contributions[i] = o * Math.log(o / e);
        }

        Integer[] indices = new Integer[n];
        for (int i = 0; i < n; i++) indices[i] = i;
        java.util.Arrays.sort(indices, (a, b) -> Double.compare(contributions[b], contributions[a]));

        int resultCount = Math.min(count, n);
        int[] result = new int[resultCount];
        for (int i = 0; i < resultCount; i++) result[i] = indices[i];
        return result;
    }

    private synchronized WeightedHistogram getWorldBaseline(String world, ObservableKey key, int pingBucket) {
        String mapKey = world + "@" + pingBucket;
        return worldBaselines.computeIfAbsent(mapKey, k -> new ConcurrentHashMap<>()).get(key);
    }

    private synchronized WeightedHistogram getSelfBaseline(String uuid, ObservableKey key) {
        return selfBaselines.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).get(key);
    }

    private synchronized void updateBaseline(String world, ObservableKey key, int pingBucket,
                                             Histogram sample, double halfLife) {
        String mapKey = world + "@" + pingBucket;
        double decayFactor = Math.pow(0.5, 1.0 / halfLife);
        Map<ObservableKey, WeightedHistogram> baselines = worldBaselines.computeIfAbsent(mapKey, k -> new ConcurrentHashMap<>());
        WeightedHistogram existing = baselines.get(key);
        if (existing == null) {
            baselines.put(key, new WeightedHistogram(sample.clone(), 1.0));
        } else {
            Histogram merged = Histogram.merge(existing.histogram(), sample);
            existing.update(merged, decayFactor);
        }
        store.saveWorldBaseline(mapKey, key, sample, existing != null ? existing.weight() : 1.0);
    }

    private synchronized void updateSelfBaseline(String uuid, ObservableKey key,
                                                 Histogram sample, double halfLife) {
        double decayFactor = Math.pow(0.5, 1.0 / halfLife);
        Map<ObservableKey, WeightedHistogram> baselines = selfBaselines.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
        WeightedHistogram existing = baselines.get(key);
        if (existing == null) {
            baselines.put(key, new WeightedHistogram(sample.clone(), 1.0));
        } else {
            Histogram merged = Histogram.merge(existing.histogram(), sample);
            existing.update(merged, decayFactor);
        }
        store.saveSelfBaseline(uuid, key, sample, existing != null ? existing.weight() : 1.0);
    }

    private synchronized TrendAnalyzer getTrendAnalyzer(String uuid, ObservableKey key) {
        return trendAnalyzers.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(key, k -> new TrendAnalyzer(config.trendWindowSize()));
    }

    private int getCooldown(String uuid, ObservableKey key) {
        Map<ObservableKey, Integer> playerCooldowns = cooldowns.get(uuid);
        return playerCooldowns != null ? playerCooldowns.getOrDefault(key, 0) : 0;
    }

    private void setCooldown(String uuid, ObservableKey key, int value) {
        cooldowns.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>()).put(key, value);
    }

    public void resetSelfBaseline(String uuid) {
        selfBaselines.remove(uuid);
        trendAnalyzers.remove(uuid);
        cooldowns.remove(uuid);
        suspicionScores.remove(uuid);
    }

    public void prune() {
        store.prune();
    }

    public void close() {
        store.close();
    }

    public int intervalCount() { return intervalCount; }
}
