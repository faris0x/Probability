package net.faris.probability.stats;

public class GTest {
    private static final double EPSILON = 0.5;

    public static double gTest(Histogram expected, Histogram observed) {
        if (expected.bins() != observed.bins()) {
            throw new IllegalArgumentException("Expected and observed histograms must have same bin count");
        }

        double sum = 0.0;
        for (int i = 0; i < expected.bins(); i++) {
            double e = expected.getCount(i) + EPSILON;
            double o = observed.getCount(i) + EPSILON;
            sum += o * Math.log(o / e);
        }
        return 2.0 * sum;
    }

    public static double gTest(double[] expected, Histogram observed) {
        if (expected.length != observed.bins()) {
            throw new IllegalArgumentException("Expected array and histogram bin counts differ");
        }

        double sum = 0.0;
        for (int i = 0; i < expected.length; i++) {
            double e = expected[i] + EPSILON;
            double o = observed.getCount(i) + EPSILON;
            sum += o * Math.log(o / e);
        }
        return 2.0 * sum;
    }

    public static int degreesOfFreedom(Histogram histogram) {
        return histogram.bins() - 1;
    }
}
