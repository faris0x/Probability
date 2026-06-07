package net.faris.probability.stats;

public class WeightedHistogram {
    private final Histogram histogram;
    private double weight;

    public WeightedHistogram(Histogram histogram, double initialWeight) {
        this.histogram = histogram;
        this.weight = initialWeight;
    }

    public Histogram histogram() { return histogram; }
    public double weight() { return weight; }

    public void update(Histogram sample, double decayFactor) {
        weight = weight * decayFactor + 1.0;
    }

    public void decay(double decayFactor) {
        weight *= decayFactor;
    }
}
