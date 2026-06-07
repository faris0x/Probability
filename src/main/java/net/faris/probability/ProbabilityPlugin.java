package net.faris.probability;

import net.faris.probability.stats.*;
import net.faris.probability.stats.config.StatsConfig;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ProbabilityPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, PlayerData> playerDataMap = new ConcurrentHashMap<>();
    private final Set<String> alertPlayers = ConcurrentHashMap.newKeySet();
    private final Map<String, String> watchers = new ConcurrentHashMap<>();
    private ACConfig acConfig;
    private ProbabilityCommand command;
    private BaselineEngine baselineEngine;
    private StatsConfig chiConfig;
    private long lastIntervalCheck;

    @Override
    public void onEnable() {
        acConfig = new ACConfig(this);
        acConfig.load();

        chiConfig = loadStatsConfig();
        baselineEngine = new BaselineEngine(chiConfig);

        command = new ProbabilityCommand(this);
        getCommand("probability").setExecutor(command);

        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
        lastIntervalCheck = System.nanoTime();

        for (Player player : Bukkit.getOnlinePlayers()) {
            register(player);
        }

        getLogger().info("Probability enabled — statistical anti-cheat engine v1.0");
        getLogger().info("Observables: " + chiConfig.observables().size() + " loaded");
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PacketHandler.uninject(player);
        }
        playerDataMap.clear();
        if (baselineEngine != null) baselineEngine.close();
        getLogger().info("Probability disabled");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        register(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        PacketHandler.uninject(player);
        playerDataMap.remove(player.getUniqueId());
    }

    private void tick() {
        long now = System.nanoTime();
        double tps = 20.0;

        for (Map.Entry<UUID, PlayerData> entry : playerDataMap.entrySet()) {
            PlayerData data = entry.getValue();

            long elapsed = now - data.intervalStartNanos();
            if (elapsed >= chiConfig.intervalDurationMs() * 1_000_000L) {
                long nowMs = System.currentTimeMillis();
                IntervalSnapshot snapshot = data.computeSnapshot(nowMs, tps, now);

                if (snapshot != null) {
                    List<AnomalyReport> reports = baselineEngine.processInterval(snapshot);
                    for (AnomalyReport report : reports) {
                        if (report.confidence() >= chiConfig.confidenceThreshold()) {
                            handleReport(report);
                        }
                    }
                }
            }
        }

        long watcherElapsed = now - lastIntervalCheck;
        if (watcherElapsed >= 1_000_000_000L) {
            tickWatchers();
            lastIntervalCheck = now;
        }
    }

    private void handleReport(AnomalyReport report) {
        String playerName = report.playerName();
        String checkName = report.observable().configKey();
        String detail = report.format();

        if (report.confidence() >= 0.95) {
            broadcastFlag(playerName, checkName, detail);
        } else if (report.confidence() >= 0.8) {
            getLogger().info("[Probability] " + playerName + " suspected " + checkName + ": " + detail);
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (alertPlayers.contains(player.getName())) {
                    player.sendMessage(ChatColor.YELLOW + "[Probability] " + ChatColor.WHITE
                            + playerName + ChatColor.GRAY + " suspected "
                            + ChatColor.YELLOW + checkName + ChatColor.GRAY + ": "
                            + ChatColor.WHITE + detail);
                }
            }
        }
    }

    private void tickWatchers() {
        for (Map.Entry<String, String> entry : watchers.entrySet()) {
            Player staff = Bukkit.getPlayerExact(entry.getKey());
            if (staff == null) continue;

            Player target = Bukkit.getPlayerExact(entry.getValue());
            if (target == null) {
                staff.sendMessage(ChatColor.RED + "Watch: " + entry.getValue() + " disconnected.");
                watchers.remove(entry.getKey());
                continue;
            }

            PlayerData data = playerDataMap.get(target.getUniqueId());
            if (data == null) continue;

            long pingMs = data.getActualPingNanos() > 0 ? data.getActualPingNanos() / 1_000_000 : 0;
            int intervalSize = data.currentInterval().values().stream()
                    .mapToInt(h -> (int) h.totalCount()).sum();

            staff.sendMessage(ChatColor.GRAY + ""
                    + ChatColor.BOLD + target.getName()
                    + ChatColor.RESET + "" + ChatColor.GRAY + " | "
                    + ChatColor.WHITE + "ping=" + pingMs + "ms"
                    + ChatColor.GRAY + " | "
                    + ChatColor.WHITE + "interval=" + intervalSize + " samples"
                    + ChatColor.GRAY + " | "
                    + ChatColor.WHITE + "tx=" + data.getPendingTransactionCount()
                    + ChatColor.GRAY + " | "
                    + ChatColor.WHITE + "t=" + data.getTimerCheck().getPacketCount() + "/s"
                    + ChatColor.GRAY + " | "
                    + ChatColor.WHITE + "fly=" + data.getFlightCheck().getConsecutiveFlags()
            );
        }
    }

    public void toggleWatch(String staffName, String targetName) {
        if (watchers.containsKey(staffName) && watchers.get(staffName).equals(targetName)) {
            watchers.remove(staffName);
        } else {
            watchers.put(staffName, targetName);
        }
    }

    public boolean isWatching(String staffName) {
        return watchers.containsKey(staffName);
    }

    private void register(Player player) {
        PlayerData data = new PlayerData(player.getUniqueId(), acConfig);
        data.setChiEngine(baselineEngine, chiConfig);
        playerDataMap.put(player.getUniqueId(), data);
        PacketHandler.inject(this, player, data);
    }

    public PlayerData getData(UUID uuid) {
        return playerDataMap.get(uuid);
    }

    public ACConfig getAcConfig() {
        return acConfig;
    }

    public ProbabilityCommand getCommand() {
        return command;
    }

    public BaselineEngine getBaselineEngine() {
        return baselineEngine;
    }

    public StatsConfig getStatsConfig() {
        return chiConfig;
    }

    public boolean toggleAlerts(String name) {
        if (alertPlayers.contains(name)) {
            alertPlayers.remove(name);
            return false;
        }
        alertPlayers.add(name);
        return true;
    }

    public void broadcastFlag(String target, String check, String detail) {
        String msg = ChatColor.RED + "[Probability] " + ChatColor.WHITE + target
                + ChatColor.GRAY + " flagged " + ChatColor.YELLOW + check
                + ChatColor.GRAY + ": " + ChatColor.WHITE + detail;
        getLogger().info(msg);
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (alertPlayers.contains(player.getName())) {
                player.sendMessage(msg);
            }
        }
    }

    private StatsConfig loadStatsConfig() {
        StatsConfig cfg = new StatsConfig();

        cfg.observable(ObsType.MOVEMENT_DELTA_XZ).setEnabled(true);
        cfg.observable(ObsType.MOVEMENT_DELTA_XZ).setTestMode(true);
        cfg.observable(ObsType.MOVEMENT_DELTA_XZ).setFallbackToLegacy(true);

        cfg.observable(ObsType.MOVEMENT_DELTA_Y).setEnabled(true);
        cfg.observable(ObsType.MOVEMENT_DELTA_Y).setTestMode(true);
        cfg.observable(ObsType.MOVEMENT_DELTA_Y).setFallbackToLegacy(true);

        cfg.observable(ObsType.PACKET_TIMING).setEnabled(true);
        cfg.observable(ObsType.PACKET_TIMING).setTestMode(true);
        cfg.observable(ObsType.PACKET_TIMING).setFallbackToLegacy(true);

        cfg.observable(ObsType.ATTACK_DISTANCE).setEnabled(false);
        cfg.observable(ObsType.ATTACK_DISTANCE).setTestMode(true);
        cfg.observable(ObsType.ATTACK_DISTANCE).setFallbackToLegacy(true);

        cfg.observable(ObsType.GCD_VALUE).setEnabled(true);
        cfg.observable(ObsType.GCD_VALUE).setTestMode(true);
        cfg.observable(ObsType.GCD_VALUE).setFallbackToLegacy(false);

        cfg.observable(ObsType.YAW_DELTA).setEnabled(true);
        cfg.observable(ObsType.YAW_DELTA).setTestMode(true);
        cfg.observable(ObsType.YAW_DELTA).setFallbackToLegacy(false);

        return cfg;
    }
}
