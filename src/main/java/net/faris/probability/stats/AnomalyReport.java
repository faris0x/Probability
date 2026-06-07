package net.faris.probability.stats;

import java.util.*;

public class AnomalyReport {
    private final String playerName;
    private final String playerUuid;
    private final ObsType observable;
    private final Context context;
    private final double gSelfVsWorld;
    private final double gSelfVsSelf;
    private final double divergenceScore;
    private final double gWorldThreshold;
    private final double gSelfThreshold;
    private final double confidence;
    private final TrendAnalyzer.TrendResult trendResult;
    private final int[] topBins;
    private final String[] topBinLabels;
    private final long timestamp;

    public AnomalyReport(String playerName, String playerUuid,
                         ObsType observable, Context context,
                         double gSelfVsWorld, double gSelfVsSelf,
                         double divergenceScore, double gWorldThreshold,
                         double gSelfThreshold, double confidence,
                         TrendAnalyzer.TrendResult trendResult,
                         int[] topBins, String[] topBinLabels) {
        this.playerName = playerName;
        this.playerUuid = playerUuid;
        this.observable = observable;
        this.context = context;
        this.gSelfVsWorld = gSelfVsWorld;
        this.gSelfVsSelf = gSelfVsSelf;
        this.divergenceScore = divergenceScore;
        this.gWorldThreshold = gWorldThreshold;
        this.gSelfThreshold = gSelfThreshold;
        this.confidence = confidence;
        this.trendResult = trendResult;
        this.topBins = topBins;
        this.topBinLabels = topBinLabels;
        this.timestamp = System.currentTimeMillis();
    }

    public String playerName() { return playerName; }
    public String playerUuid() { return playerUuid; }
    public ObsType observable() { return observable; }
    public Context context() { return context; }
    public double gSelfVsWorld() { return gSelfVsWorld; }
    public double gSelfVsSelf() { return gSelfVsSelf; }
    public double divergenceScore() { return divergenceScore; }
    public double gWorldThreshold() { return gWorldThreshold; }
    public double gSelfThreshold() { return gSelfThreshold; }
    public double confidence() { return confidence; }
    public TrendAnalyzer.TrendResult trendResult() { return trendResult; }
    public int[] topBins() { return topBins; }
    public String[] topBinLabels() { return topBinLabels; }
    public long timestamp() { return timestamp; }

    public String format() {
        return String.format("%s/%s g=%s(gw=%.1f/%.1f gs=%.1f/%.1f) div=%.2f trend=%s conf=%.2f",
                observable.configKey(), context.name().toLowerCase(),
                confidence >= 0.8 ? "!" : "",
                gSelfVsWorld, gWorldThreshold,
                gSelfVsSelf, gSelfThreshold,
                divergenceScore,
                trendResult.pattern().name().toLowerCase(),
                confidence);
    }
}
