package net.faris.probability.stats;

import java.util.Arrays;
import java.util.concurrent.atomic.LongAdder;

public class Histogram {
    private final int binCount;
    private final HistogramStrategy strategy;
    private final double min;
    private final double max;
    private final LongAdder[] bins;
    private final boolean hasUnderflow;
    private final boolean hasOverflow;

    public Histogram(int binCount, HistogramStrategy strategy, double min, double max) {
        this.binCount = binCount;
        this.strategy = strategy;
        this.min = min;
        this.max = max;
        this.hasUnderflow = true;
        this.hasOverflow = true;
        this.bins = new LongAdder[binCount + (hasUnderflow ? 1 : 0) + (hasOverflow ? 1 : 0)];
        for (int i = 0; i < this.bins.length; i++) {
            bins[i] = new LongAdder();
        }
    }

    private Histogram(int binCount, HistogramStrategy strategy, double min, double max,
                      boolean hasUnderflow, boolean hasOverflow, LongAdder[] bins) {
        this.binCount = binCount;
        this.strategy = strategy;
        this.min = min;
        this.max = max;
        this.hasUnderflow = hasUnderflow;
        this.hasOverflow = hasOverflow;
        this.bins = bins;
    }

    public void increment(double value) {
        int idx = discretize(value);
        if (idx >= 0 && idx < bins.length) {
            bins[idx].increment();
        }
    }

    public int discretize(double value) {
        int underflowOffset = hasUnderflow ? 1 : 0;
        int overflowOffset = hasOverflow ? 1 : 0;

        if (value < min) return 0;
        if (value > max) return bins.length - 1;

        switch (strategy) {
            case LINEAR:
                return underflowOffset + (int) Math.floor((value - min) / (max - min) * binCount);
            case LOG:
                double ratio = (value - min) / (max - min);
                if (ratio <= 0) return underflowOffset;
                int logBin = (int) Math.floor(Math.log(ratio * (Math.E - 1) + 1) * binCount);
                return Math.min(underflowOffset + logBin, bins.length - 1 - overflowOffset);
            case CONSTANT:
                return underflowOffset;
            case SPARSE:
            case QUANTILE:
            default:
                return underflowOffset + (int) Math.floor((value - min) / (max - min) * binCount);
        }
    }

    public long getCount(int binIndex) {
        if (binIndex < 0 || binIndex >= bins.length) return 0;
        return bins[binIndex].sum();
    }

    public long totalCount() {
        long sum = 0;
        for (LongAdder bin : bins) sum += bin.sum();
        return sum;
    }

    public int bins() { return bins.length; }
    public int dataBins() { return binCount; }
    public HistogramStrategy strategy() { return strategy; }
    public double min() { return min; }
    public double max() { return max; }

    public double[] expectedFrequencies(double totalObservations) {
        double uniform = totalObservations / bins.length;
        double[] expected = new double[bins.length];
        Arrays.fill(expected, uniform);
        return expected;
    }

    public void clear() {
        for (LongAdder bin : bins) bin.reset();
    }

    public Histogram clone() {
        LongAdder[] clonedBins = new LongAdder[bins.length];
        for (int i = 0; i < bins.length; i++) {
            clonedBins[i] = new LongAdder();
            clonedBins[i].add(bins[i].sum());
        }
        return new Histogram(binCount, strategy, min, max, hasUnderflow, hasOverflow, clonedBins);
    }

    public static Histogram merge(Histogram a, Histogram b) {
        if (a.bins.length != b.bins.length) {
            throw new IllegalArgumentException("Histogram bin counts differ");
        }
        LongAdder[] merged = new LongAdder[a.bins.length];
        for (int i = 0; i < merged.length; i++) {
            merged[i] = new LongAdder();
            merged[i].add(a.bins[i].sum());
            merged[i].add(b.bins[i].sum());
        }
        return new Histogram(a.binCount, a.strategy, a.min, a.max,
                a.hasUnderflow, a.hasOverflow, merged);
    }
}
