package net.faris.probability;

import net.faris.probability.stats.*;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ProbabilityCommand implements CommandExecutor {
    private final JavaPlugin plugin;
    private final Set<String> verbosePlayers = ConcurrentHashMap.newKeySet();

    public ProbabilityCommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isVerbose(Player player) {
        return verbosePlayers.contains(player.getName());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "watch":
                handleWatch(sender, args);
                break;
            case "alerts":
                handleAlerts(sender);
                break;
            case "debug":
                handleDebug(sender, args);
                break;
            case "status":
                handleStatus(sender);
                break;
            case "reload":
                handleReload(sender);
                break;
            default:
                sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Probability Anti-Cheat");
        sender.sendMessage(ChatColor.YELLOW + "/p alerts" + ChatColor.WHITE + " — Toggle flag alerts in chat");
        sender.sendMessage(ChatColor.YELLOW + "/p watch <player>" + ChatColor.WHITE + " — Live-updating data every second");
        sender.sendMessage(ChatColor.YELLOW + "/p debug <player>" + ChatColor.WHITE + " — Show G-test data for a player");
        sender.sendMessage(ChatColor.YELLOW + "/p status" + ChatColor.WHITE + " — Engine status");
        sender.sendMessage(ChatColor.YELLOW + "/p reload" + ChatColor.WHITE + " — Reload config");
    }

    private void handleWatch(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use watch.");
            return;
        }
        if (!sender.hasPermission("probability.debug")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        ProbabilityPlugin ac = (ProbabilityPlugin) plugin;
        if (args.length < 2) {
            if (ac.isWatching(sender.getName())) {
                ac.toggleWatch(sender.getName(), "");
                sender.sendMessage(ChatColor.RED + "Watch stopped.");
            } else {
                sender.sendMessage(ChatColor.RED + "Usage: /p watch <player>");
            }
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return;
        }

        ac.toggleWatch(sender.getName(), target.getName());
        if (ac.isWatching(sender.getName())) {
            sender.sendMessage(ChatColor.GREEN + "Now watching " + target.getName()
                    + " (updates every second). Run /p watch again to stop.");
        } else {
            sender.sendMessage(ChatColor.RED + "Watch stopped.");
        }
    }

    private void handleAlerts(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Console always sees alerts.");
            return;
        }
        if (!sender.hasPermission("probability.alerts")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }
        ProbabilityPlugin ac = (ProbabilityPlugin) plugin;
        boolean on = ac.toggleAlerts(sender.getName());
        sender.sendMessage(on ? ChatColor.GREEN + "Alerts on."
                : ChatColor.RED + "Alerts off.");
    }

    private void handleDebug(CommandSender sender, String[] args) {
        if (!sender.hasPermission("probability.debug")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /p debug <player>");
            return;
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return;
        }

        ProbabilityPlugin ac = (ProbabilityPlugin) plugin;
        PlayerData data = ac.getData(target.getUniqueId());
        if (data == null) {
            sender.sendMessage(ChatColor.RED + "No data for " + target.getName());
            return;
        }

        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "=== " + target.getName() + " ===");

        long pingMs = data.getActualPingNanos() > 0 ? data.getActualPingNanos() / 1_000_000 : 0;
        sender.sendMessage(ChatColor.YELLOW + "Ping: " + ChatColor.WHITE + pingMs + "ms"
                + ChatColor.GRAY + " | Interval samples: "
                + ChatColor.WHITE + data.currentInterval().values().stream()
                        .mapToInt(h -> (int) h.totalCount()).sum());

        for (java.util.Map.Entry<ObservableKey, Histogram> entry : data.currentInterval().entrySet()) {
            ObservableKey key = entry.getKey();
            Histogram hist = entry.getValue();
            sender.sendMessage(ChatColor.GRAY + "  " + key.toString()
                    + ": " + ChatColor.WHITE + hist.totalCount() + " samples"
                    + ChatColor.GRAY + " bins=" + hist.bins());
        }

        sender.sendMessage(ChatColor.YELLOW + "Legacy: "
                + ChatColor.WHITE + data.getTimerCheck().getPacketCount() + " pkts/sec"
                + ChatColor.YELLOW + " | Flight flags: "
                + ChatColor.WHITE + data.getFlightCheck().getConsecutiveFlags());
    }

    private void handleStatus(CommandSender sender) {
        if (!sender.hasPermission("probability.debug")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }
        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Probability Engine Status");
        sender.sendMessage(ChatColor.YELLOW + "Intervals processed: "
                + ChatColor.WHITE + ((ProbabilityPlugin) plugin).getBaselineEngine().intervalCount());
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("probability.reload")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }
        ((ProbabilityPlugin) plugin).getAcConfig().load();
        sender.sendMessage(ChatColor.GREEN + "Config reloaded.");
    }
}
