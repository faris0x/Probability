package net.faris.probability;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ACConfig {
    private final JavaPlugin plugin;
    private FileConfiguration config;

    public ACConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();
    }

    public boolean isReachEnabled() {
        return config.getBoolean("checks.reach.enabled", true);
    }

    public double getReachThreshold() {
        return config.getDouble("checks.reach.threshold", 3.0);
    }

    public double getReachPingCompensation() {
        return config.getDouble("checks.reach.ping_compensation", 0.005);
    }

    public boolean isTimerEnabled() {
        return config.getBoolean("checks.timer.enabled", true);
    }

    public int getTimerMaxPackets() {
        return config.getInt("checks.timer.max_packets_per_second", 23);
    }

    public int getTimerGraceSeconds() {
        return config.getInt("checks.timer.grace_seconds", 5);
    }

    public boolean isFlightEnabled() {
        return config.getBoolean("checks.flight.enabled", true);
    }

    public double getFlightMaxHorizontalSpeed() {
        return config.getDouble("checks.flight.max_horizontal_speed", 0.35);
    }

    public boolean areAlertsEnabled() {
        return config.getBoolean("alerts.notify_console", true);
    }
}
