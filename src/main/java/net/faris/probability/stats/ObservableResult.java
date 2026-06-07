package net.faris.probability.stats;

public class ObservableResult {
    private final ObsType observable;
    private final Context context;
    private final int samplesCount;
    private final Histogram intervalHistogram;
    private final double gSelfVsWorld;
    private final double gSelfVsSelf;
    private final double divergenceScore;
    private final double gWorldThreshold;
    private final double gSelfThreshold;
    private final boolean flagged;
    private final double confidence;
    private final int[] topBins;

    public ObservableResult(ObsType observable, Context context,
                            int samplesCount, Histogram intervalHistogram,
                            double gSelfVsWorld, double gSelfVsSelf,
                            double divergenceScore, double gWorldThreshold,
                            double gSelfThreshold, boolean flagged,
                            double confidence, int[] topBins) {
        this.observable = observable;
        this.context = context;
        this.samplesCount = samplesCount;
        this.intervalHistogram = intervalHistogram;
        this.gSelfVsWorld = gSelfVsWorld;
        this.gSelfVsSelf = gSelfVsSelf;
        this.divergenceScore = divergenceScore;
        this.gWorldThreshold = gWorldThreshold;
        this.gSelfThreshold = gSelfThreshold;
        this.flagged = flagged;
        this.confidence = confidence;
        this.topBins = topBins;
    }

    public ObsType observable() { return observable; }
    public Context context() { return context; }
    public int samplesCount() { return samplesCount; }
    public Histogram intervalHistogram() { return intervalHistogram; }
    public double gSelfVsWorld() { return gSelfVsWorld; }
    public double gSelfVsSelf() { return gSelfVsSelf; }
    public double divergenceScore() { return divergenceScore; }
    public double gWorldThreshold() { return gWorldThreshold; }
    public double gSelfThreshold() { return gSelfThreshold; }
    public boolean flagged() { return flagged; }
    public double confidence() { return confidence; }
    public int[] topBins() { return topBins; }
}
