package net.faris.probability.stats;

import java.util.ArrayDeque;
import java.util.Deque;

public class TrendAnalyzer {
    private final Deque<Double> recentGValues = new ArrayDeque<>();
    private final int windowSize;

    public TrendAnalyzer(int windowSize) {
        this.windowSize = windowSize;
    }

    public void addGValue(double gValue) {
        recentGValues.addLast(gValue);
        while (recentGValues.size() > windowSize) {
            recentGValues.removeFirst();
        }
    }

    public TrendResult analyze() {
        if (recentGValues.size() < 5) {
            return new TrendResult(TrendPattern.INSUFFICIENT_DATA, 0, 0, 0);
        }

        double[] values = recentGValues.stream().mapToDouble(Double::doubleValue).toArray();
        double mean = mean(values);
        double std = std(values, mean);
        double latest = values[values.length - 1];
        double cv = std / Math.max(mean, 0.001);
        double slope = linearRegressionSlope(values);
        double slopePerInterval = slope / values.length;

        double max = Double.MIN_VALUE;
        double median = median(values);
        for (double v : values) max = Math.max(max, v);

        if (values.length >= 10) {
            int midpoint = values.length / 2;
            double[] firstHalf = java.util.Arrays.copyOfRange(values, 0, midpoint);
            double[] secondHalf = java.util.Arrays.copyOfRange(values, midpoint, values.length);
            double tStat = welchTTest(firstHalf, secondHalf);
            if (tStat > 2.58 && Math.abs(mean(firstHalf) - mean(secondHalf)) > std * 2) {
                return new TrendResult(TrendPattern.STEP_CHANGE, latest, slopePerInterval, tStat);
            }
        }

        double zScore = (latest - mean) / Math.max(std, 0.001);
        if (zScore > 3.0 && max > 50 && median < 20) {
            return new TrendResult(TrendPattern.SPIKE, latest, slopePerInterval, zScore);
        }

        if (slopePerInterval > 0.5 && latest > 30) {
            return new TrendResult(TrendPattern.DRIFT, latest, slopePerInterval, zScore);
        }

        if (cv > 1.5 && Math.abs(slopePerInterval) < 0.1) {
            return new TrendResult(TrendPattern.JITTER, latest, slopePerInterval, cv);
        }

        if (std < 0.1 && mean > 10) {
            return new TrendResult(TrendPattern.TOO_CONSISTENT, latest, slopePerInterval, std);
        }

        return new TrendResult(TrendPattern.NORMAL, latest, slopePerInterval, zScore);
    }

    public int sampleCount() { return recentGValues.size(); }

    private static double mean(double[] values) {
        double sum = 0;
        for (double v : values) sum += v;
        return sum / values.length;
    }

    private static double std(double[] values, double mean) {
        double sum = 0;
        for (double v : values) sum += Math.pow(v - mean, 2);
        return Math.sqrt(sum / values.length);
    }

    private static double median(double[] values) {
        double[] sorted = values.clone();
        java.util.Arrays.sort(sorted);
        int mid = sorted.length / 2;
        return sorted.length % 2 == 0 ? (sorted[mid - 1] + sorted[mid]) / 2.0 : sorted[mid];
    }

    private static double linearRegressionSlope(double[] values) {
        int n = values.length;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            sumX += i;
            sumY += values[i];
            sumXY += i * values[i];
            sumX2 += i * i;
        }
        double denom = n * sumX2 - sumX * sumX;
        return denom == 0 ? 0 : (n * sumXY - sumX * sumY) / denom;
    }

    private static double welchTTest(double[] a, double[] b) {
        double meanA = mean(a), meanB = mean(b);
        double varA = Math.pow(std(a, meanA), 2);
        double varB = Math.pow(std(b, meanB), 2);
        double denom = Math.sqrt(varA / a.length + varB / b.length);
        return denom == 0 ? 0 : (meanA - meanB) / denom;
    }

    public enum TrendPattern {
        INSUFFICIENT_DATA,
        NORMAL,
        SPIKE,
        DRIFT,
        STEP_CHANGE,
        JITTER,
        TOO_CONSISTENT
    }

    public static class TrendResult {
        private final TrendPattern pattern;
        private final double latestG;
        private final double slopePerInterval;
        private final double score;

        public TrendResult(TrendPattern pattern, double latestG, double slopePerInterval, double score) {
            this.pattern = pattern;
            this.latestG = latestG;
            this.slopePerInterval = slopePerInterval;
            this.score = score;
        }

        public TrendPattern pattern() { return pattern; }
        public double latestG() { return latestG; }
        public double slopePerInterval() { return slopePerInterval; }
        public double score() { return score; }
    }
}
