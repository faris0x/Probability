package net.faris.probability.stats.config;

public class ObservableConfig {
    private boolean enabled;
    private boolean testMode;
    private boolean fallbackToLegacy;

    public ObservableConfig(boolean enabled, boolean testMode, boolean fallbackToLegacy) {
        this.enabled = enabled;
        this.testMode = testMode;
        this.fallbackToLegacy = fallbackToLegacy;
    }

    public boolean enabled() { return enabled; }
    public boolean testMode() { return testMode; }
    public boolean fallbackToLegacy() { return fallbackToLegacy; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setTestMode(boolean testMode) { this.testMode = testMode; }
    public void setFallbackToLegacy(boolean fallbackToLegacy) { this.fallbackToLegacy = fallbackToLegacy; }
}
