package net.faris.probability;

import net.faris.probability.stats.*;
import net.faris.probability.stats.config.StatsConfig;
import net.faris.probability.stats.config.ObservableConfig;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerData {
    private static final int MAX_HISTORY = 50;
    private static final long HISTORY_WINDOW_NANOS = 100_000_000;
    private static final int MAX_PENDING_TRANSACTIONS = 30;

    private final UUID playerId;
    private final Deque<PositionEntry> positionHistory = new ArrayDeque<>();
    private final Deque<TransactionEntry> pendingTransactions = new ArrayDeque<>();
    private final Deque<PendingAttack> pendingAttacks = new ArrayDeque<>();
    private final TimerCheck timerCheck;
    private final FlightCheck flightCheck;
    private final VelocityTracker velocityTracker = new VelocityTracker();
    private final Deque<String> recentFlags = new ArrayDeque<>();
    private short transactionIdCounter;

    private long lastPacketNanos;
    private double lastKnownX;
    private double lastKnownY;
    private double lastKnownZ;
    private boolean lastKnownOnGround;
    private long lastKnownNanos;
    private long lastConfirmedNanos;
    private short lastConfirmedActionId;

    private int pendingKeepAliveId;
    private long pendingKeepAliveNanos;
    private long actualPingNanos;

    private final Map<ObservableKey, Histogram> currentInterval = new ConcurrentHashMap<>();
    private EnumSet<Context> currentContext = EnumSet.of(Context.WALKING);
    private BaselineEngine baselineEngine;
    private StatsConfig chiConfig;
    private long intervalStartNanos;
    private long intervalStartMs;

    public PlayerData(UUID playerId, ACConfig config) {
        this.playerId = playerId;
        this.timerCheck = new TimerCheck(config.getTimerMaxPackets(), config.getTimerGraceSeconds());
        this.flightCheck = new FlightCheck(config.getFlightMaxHorizontalSpeed(), velocityTracker);
        this.intervalStartNanos = System.nanoTime();
        this.intervalStartMs = System.currentTimeMillis();
    }

    public void setChiEngine(BaselineEngine baselineEngine, StatsConfig chiConfig) {
        this.baselineEngine = baselineEngine;
        this.chiConfig = chiConfig;
    }

    public void recordObservable(ObsType observable, Context context, double value) {
        if (chiConfig == null || !chiConfig.engineEnabled()) return;
        ObservableConfig obsConfig = chiConfig.observable(observable);
        if (!obsConfig.enabled()) return;

        ObservableKey key = new ObservableKey(observable, context);
        Histogram hist = currentInterval.computeIfAbsent(key, k -> createHistogram(observable));
        hist.increment(value);
    }

    private Histogram createHistogram(ObsType observable) {
        switch (observable) {
            case MOVEMENT_DELTA_XZ:
                return new Histogram(40, HistogramStrategy.LINEAR, 0, 2.0);
            case MOVEMENT_DELTA_Y:
                return new Histogram(30, HistogramStrategy.LINEAR, -1.0, 1.0);
            case PACKET_TIMING:
                return new Histogram(20, HistogramStrategy.LOG, 1, 100);
            case ATTACK_DISTANCE:
                return new Histogram(30, HistogramStrategy.LINEAR, 0, 6.0);
            case GCD_VALUE:
                return new Histogram(5, HistogramStrategy.SPARSE, 0, 4);
            case YAW_DELTA:
                return new Histogram(36, HistogramStrategy.LINEAR, 0, 180);
            default:
                return new Histogram(20, HistogramStrategy.LINEAR, 0, 10);
        }
    }

    public IntervalSnapshot computeSnapshot(long nowMs, double tps, long nowNanos) {
        if (chiConfig == null) {
            return null;
        }

        int pingBucket = getPingBucket();
        Map<ObservableKey, ObservableResult> results = new HashMap<>();

        for (Iterator<Map.Entry<ObservableKey, Histogram>> it = currentInterval.entrySet().iterator(); it.hasNext();) {
            Map.Entry<ObservableKey, Histogram> entry = it.next();
            ObservableKey key = entry.getKey();
            Histogram intervalHist = entry.getValue();

            if (intervalHist.totalCount() == 0) continue;

            if (baselineEngine != null) {
                results.put(key, new ObservableResult(
                        key.observable(), key.context(),
                        (int) intervalHist.totalCount(), intervalHist.clone(),
                        0, 0, 0,
                        chiConfig.globalFallbackThreshold(),
                        chiConfig.globalFallbackThreshold(),
                        false, 0, new int[0]
                ));
            }
        }

        IntervalSnapshot snapshot = new IntervalSnapshot(
                playerId.toString(), "world", intervalStartMs, nowMs,
                pingBucket, tps, results);

        currentInterval.clear();
        intervalStartNanos = nowNanos;
        intervalStartMs = nowMs;

        return snapshot;
    }

    private int getPingBucket() {
        long pingMs = actualPingNanos > 0 ? actualPingNanos / 1_000_000 : 0;
        if (chiConfig == null) return 0;
        int width = chiConfig.pingBucketWidthMs();
        return (int) (Math.round(pingMs / (double) width) * width);
    }

    public Map<ObservableKey, Histogram> currentInterval() { return currentInterval; }
    public EnumSet<Context> currentContext() { return currentContext; }
    public long intervalStartNanos() { return intervalStartNanos; }
    public long intervalStartMs() { return intervalStartMs; }

    public void setContext(EnumSet<Context> context) {
        this.currentContext = context;
    }

    public UUID getPlayerId() { return playerId; }

    public void addPosition(PositionEntry entry) {
        synchronized (positionHistory) {
            positionHistory.addLast(entry);
            if (positionHistory.size() > MAX_HISTORY) positionHistory.removeFirst();
            trimByTime();
        }
    }

    public void markPacket() {
        lastPacketNanos = System.nanoTime();
    }

    public void markPosition(double x, double y, double z, boolean onGround) {
        lastKnownX = x;
        lastKnownY = y;
        lastKnownZ = z;
        lastKnownOnGround = onGround;
        lastKnownNanos = System.nanoTime();
    }

    public long getLastKnownNanos() { return lastKnownNanos; }
    public double getLastKnownX() { return lastKnownX; }
    public double getLastKnownY() { return lastKnownY; }
    public double getLastKnownZ() { return lastKnownZ; }
    public boolean getLastKnownOnGround() { return lastKnownOnGround; }

    public long getLastPacketNanos() { return lastPacketNanos; }

    private void trimByTime() {
        long cutoff = System.nanoTime() - HISTORY_WINDOW_NANOS;
        while (!positionHistory.isEmpty() && positionHistory.peekFirst().getNanos() < cutoff) {
            positionHistory.removeFirst();
        }
    }

    public Deque<PositionEntry> getPositionHistory() { return positionHistory; }

    public PositionEntry[] getHistorySnapshot() {
        synchronized (positionHistory) {
            return positionHistory.toArray(new PositionEntry[0]);
        }
    }

    public short nextTransactionId() { return ++transactionIdCounter; }

    public short getLastConfirmedActionId() { return lastConfirmedActionId; }

    public long getLastConfirmedNanos() { return lastConfirmedNanos; }

    public void sendTransaction(short id) {
        pendingTransactions.addLast(new TransactionEntry(id, System.nanoTime()));
        if (pendingTransactions.size() > MAX_PENDING_TRANSACTIONS) {
            pendingTransactions.removeFirst();
        }
    }

    public boolean confirmTransaction(short id) {
        Iterator<TransactionEntry> it = pendingTransactions.iterator();
        while (it.hasNext()) {
            TransactionEntry entry = it.next();
            entry.setConfirmed(true);
            it.remove();
            if (entry.getId() == id) {
                lastConfirmedNanos = entry.getSentNanos();
                lastConfirmedActionId = id;
                return true;
            }
        }
        return false;
    }

    public int getPendingTransactionCount() { return pendingTransactions.size(); }

    public void queueAttack(int entityId) {
        pendingAttacks.addLast(new PendingAttack(entityId, System.nanoTime()));
    }

    public PendingAttack pollAttack() { return pendingAttacks.pollFirst(); }
    public boolean hasPendingAttacks() { return !pendingAttacks.isEmpty(); }

    public TimerCheck getTimerCheck() { return timerCheck; }
    public FlightCheck getFlightCheck() { return flightCheck; }
    public VelocityTracker getVelocityTracker() { return velocityTracker; }

    public void sendKeepAlive(int id) {
        pendingKeepAliveId = id;
        pendingKeepAliveNanos = System.nanoTime();
    }

    public boolean confirmKeepAlive(int id) {
        if (id == pendingKeepAliveId && pendingKeepAliveNanos > 0) {
            actualPingNanos = System.nanoTime() - pendingKeepAliveNanos;
            lastConfirmedNanos = pendingKeepAliveNanos;
            pendingKeepAliveNanos = 0;
            return true;
        }
        return false;
    }

    public long getActualPingNanos() { return actualPingNanos; }

    public void addFlag(String type, String detail) {
        String entry = "[" + java.time.Instant.now().toString().substring(11, 19) + "] " + type + ": " + detail;
        recentFlags.addLast(entry);
        if (recentFlags.size() > 20) recentFlags.removeFirst();
    }

    public Deque<String> getRecentFlags() { return recentFlags; }
}
