package net.faris.probability.stats;

import java.util.Objects;

public class ObservableKey {
    private final ObsType observable;
    private final Context context;

    public ObservableKey(ObsType observable, Context context) {
        this.observable = observable;
        this.context = context;
    }

    public ObsType observable() { return observable; }
    public Context context() { return context; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ObservableKey)) return false;
        ObservableKey that = (ObservableKey) o;
        return observable == that.observable && context == that.context;
    }

    @Override
    public int hashCode() {
        return Objects.hash(observable, context);
    }

    @Override
    public String toString() {
        return observable.configKey() + "/" + context.name().toLowerCase();
    }
}
