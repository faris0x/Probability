package net.faris.probability;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;

import net.faris.probability.stats.*;
import net.faris.probability.stats.config.StatsConfig;
import net.faris.probability.stats.config.ObservableConfig;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumSet;

public class PacketHandler extends ChannelDuplexHandler {
    private static final String HANDLER_NAME = "probability_handler";

    private final JavaPlugin plugin;
    private final Player player;
    private final PlayerData data;
    private int flyingSinceTransaction;
    private Channel channel;

    private double lastPitch;
    private double lastYaw;
    private double lastPosX;
    private double lastPosY;
    private double lastPosZ;
    private boolean hasLastPosition;
    private long lastPacketTime;
    private long lastInterPacketTime;

    public PacketHandler(JavaPlugin plugin, Player player, PlayerData data) {
        this.plugin = plugin;
        this.player = player;
        this.data = data;
    }

    public static void inject(JavaPlugin plugin, Player player, PlayerData data) {
        Channel channel = NMSReflection.getChannel(player);
        if (channel == null) return;

        PacketHandler handler = new PacketHandler(plugin, player, data);
        handler.channel = channel;

        channel.eventLoop().execute(() -> {
            try {
                if (channel.pipeline().get(HANDLER_NAME) != null) {
                    channel.pipeline().remove(HANDLER_NAME);
                }

                if (channel.pipeline().get("packet_handler") != null) {
                    channel.pipeline().addBefore("packet_handler", HANDLER_NAME, handler);
                } else {
                    channel.pipeline().addLast(HANDLER_NAME, handler);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to inject packet handler for "
                        + player.getName() + ": " + e.getMessage());
            }
        });
    }

    public static void uninject(Player player) {
        Channel channel = NMSReflection.getChannel(player);
        if (channel == null) return;

        channel.eventLoop().execute(() -> {
            try {
                if (channel.pipeline().get(HANDLER_NAME) != null) {
                    channel.pipeline().remove(HANDLER_NAME);
                }
            } catch (Exception e) {
                // ignore
            }
        });
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object packet) throws Exception {
        onPacketIn(packet);
        super.channelRead(ctx, packet);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object packet, ChannelPromise promise) throws Exception {
        onPacketOut(packet);
        super.write(ctx, packet, promise);
    }

    private void onPacketIn(Object packet) {
        String name = NMSReflection.getName(packet);

        if (isFlying(name)) {
            handleFlying(packet, name);
        }

        if (name.equals("PacketPlayInUseEntity")) {
            int entityId = NMSReflection.readInt(packet, "a");
            Object action = NMSReflection.readObject(packet, "action");
            if (action != null && action.toString().equals("ATTACK")) {
                processAttack(entityId);
            }
        }

        if (name.equals("PacketPlayInTransaction")) {
            short actionId = (short) NMSReflection.readInt(packet, "b");
            data.confirmTransaction(actionId);
        }

        if (name.equals("PacketPlayInKeepAlive")) {
            int id = NMSReflection.readInt(packet, "a");
            data.confirmKeepAlive(id);
        }
    }

    private void handleFlying(Object packet, String name) {
        boolean hasPos = NMSReflection.readBoolean(packet, "hasPos");
        boolean hasLook = NMSReflection.readBoolean(packet, "hasLook");
        boolean onGround = NMSReflection.readBoolean(packet, "f");
        long now = System.nanoTime();

        data.markPacket();

        double x = 0, y = 0, z = 0;
        float yaw = 0, pitch = 0;

        if (hasPos) {
            x = NMSReflection.readDouble(packet, "x");
            y = NMSReflection.readDouble(packet, "y");
            z = NMSReflection.readDouble(packet, "z");
            yaw = hasLook ? NMSReflection.readFloat(packet, "yaw") : 0;
            pitch = hasLook ? NMSReflection.readFloat(packet, "pitch") : 0;

            data.addPosition(new PositionEntry(x, y, z, yaw, pitch, onGround, now));
            data.markPosition(x, y, z, onGround);
        } else if (data.getLastKnownNanos() > 0) {
            x = data.getLastKnownX();
            y = data.getLastKnownY();
            z = data.getLastKnownZ();
        }

        EnumSet<Context> ctx = updateContext(onGround);
        data.setContext(ctx);

        if (hasLastPosition) {
            double deltaX = x - lastPosX;
            double deltaY = y - lastPosY;
            double deltaZ = z - lastPosZ;
            double deltaXZ = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
            double deltaYaw = Math.abs(yaw - lastYaw);
            if (deltaYaw > 180) deltaYaw = 360 - deltaYaw;
            double deltaPitch = Math.abs(pitch - lastPitch);

            Context movementCtx = ctx.contains(Context.SPRINTING) ? Context.SPRINTING
                    : ctx.contains(Context.SNEAKING) ? Context.SNEAKING
                    : ctx.contains(Context.FLYING) ? Context.FLYING
                    : Context.WALKING;

            data.recordObservable(ObsType.MOVEMENT_DELTA_XZ, movementCtx, deltaXZ);
            data.recordObservable(ObsType.MOVEMENT_DELTA_Y, movementCtx, Math.abs(deltaY));

            if (hasLook) {
                data.recordObservable(ObsType.YAW_DELTA, Context.WALKING, deltaYaw);
            }
        }

        if (lastInterPacketTime > 0) {
            long timing = (now - lastInterPacketTime) / 1_000_000L;
            data.recordObservable(ObsType.PACKET_TIMING, Context.WALKING, timing);
        }

        lastPosX = x;
        lastPosY = y;
        lastPosZ = z;
        lastYaw = yaw;
        lastPitch = pitch;
        hasLastPosition = hasPos || hasLastPosition;
        lastPacketTime = now;
        lastInterPacketTime = now;

        StatsConfig chiConfig = ((ProbabilityPlugin) plugin).getStatsConfig();

        ObservableConfig flightConfig = chiConfig.observable(ObsType.MOVEMENT_DELTA_XZ);
        if (!flightConfig.enabled() || flightConfig.fallbackToLegacy()) {
            boolean flightFlagged = data.getFlightCheck().check(x, y, z, onGround, now);
            if (flightFlagged) {
                data.addFlag("FLIGHT", "violations=" + data.getFlightCheck().getConsecutiveFlags());
                ((ProbabilityPlugin) plugin).broadcastFlag(player.getName(), "FLIGHT",
                        "violations=" + data.getFlightCheck().getConsecutiveFlags());
            }
        }

        ObservableConfig timerConfig = chiConfig.observable(ObsType.PACKET_TIMING);
        if (!timerConfig.enabled() || timerConfig.fallbackToLegacy()) {
            boolean timerFlagged = data.getTimerCheck().check(now);
            if (data.getTimerCheck().isWindowJustCompleted()) {
                int count = data.getTimerCheck().getPacketCount();
                plugin.getLogger().info("[Probability] TIMER " + player.getName()
                        + " flying/sec=" + count
                        + " violations=" + data.getTimerCheck().getConsecutiveViolations()
                        + (timerFlagged ? " FLAG" : ""));
            }
        }

        flyingSinceTransaction++;
        if (flyingSinceTransaction >= 20) {
            flyingSinceTransaction = 0;
        }
    }

    private EnumSet<Context> updateContext(boolean onGround) {
        EnumSet<Context> ctx = EnumSet.noneOf(Context.class);

        if (onGround) {
            if (player.isSprinting()) ctx.add(Context.SPRINTING);
            else if (player.isSneaking()) ctx.add(Context.SNEAKING);
            else ctx.add(Context.WALKING);
        } else {
            ctx.add(Context.FLYING);
        }

        return ctx;
    }

    private void onPacketOut(Object packet) {
        String name = NMSReflection.getName(packet);

        if (name.equals("PacketPlayOutKeepAlive")) {
            int id = NMSReflection.readInt(packet, "a");
            data.sendKeepAlive(id);
        }

        if (name.equals("PacketPlayOutNamedEntitySpawn")) {
            int eid = NMSReflection.readInt(packet, "a");
            int x = NMSReflection.readInt(packet, "c");
            int y = NMSReflection.readInt(packet, "d");
            int z = NMSReflection.readInt(packet, "e");
            EntityPositionTracker.updatePosition(eid, x / 32.0, y / 32.0, z / 32.0);
        }

        if (name.equals("PacketPlayOutSpawnEntityLiving")) {
            int eid = NMSReflection.readInt(packet, "a");
            int x = NMSReflection.readInt(packet, "c");
            int y = NMSReflection.readInt(packet, "d");
            int z = NMSReflection.readInt(packet, "e");
            EntityPositionTracker.updatePosition(eid, x / 32.0, y / 32.0, z / 32.0);
        }

        if (name.equals("PacketPlayOutSpawnEntity")) {
            int eid = NMSReflection.readInt(packet, "a");
            int x = NMSReflection.readInt(packet, "b");
            int y = NMSReflection.readInt(packet, "c");
            int z = NMSReflection.readInt(packet, "d");
            EntityPositionTracker.updatePosition(eid, x / 32.0, y / 32.0, z / 32.0);
        }

        if (name.equals("PacketPlayOutEntityTeleport")) {
            int eid = NMSReflection.readInt(packet, "a");
            int x = NMSReflection.readInt(packet, "b");
            int y = NMSReflection.readInt(packet, "c");
            int z = NMSReflection.readInt(packet, "d");
            EntityPositionTracker.updatePosition(eid, x / 32.0, y / 32.0, z / 32.0);
        }

        if (name.equals("PacketPlayOutRelEntityMove") || name.equals("PacketPlayOutRelEntityMoveLook")) {
            int eid = NMSReflection.readInt(packet, "a");
            byte dx = (byte) NMSReflection.readInt(packet, "b");
            byte dy = (byte) NMSReflection.readInt(packet, "c");
            byte dz = (byte) NMSReflection.readInt(packet, "d");
            double[] pos = EntityPositionTracker.getPosition(eid);
            if (pos != null) {
                EntityPositionTracker.updatePosition(eid,
                        pos[0] + dx / 32.0,
                        pos[1] + dy / 32.0,
                        pos[2] + dz / 32.0);
            }
        }

        if (name.equals("PacketPlayOutEntityVelocity")) {
            int eid = NMSReflection.readInt(packet, "a");
            if (eid == player.getEntityId()) {
                double vx = NMSReflection.readInt(packet, "b") / 8000.0;
                double vy = NMSReflection.readInt(packet, "c") / 8000.0;
                double vz = NMSReflection.readInt(packet, "d") / 8000.0;
                data.getVelocityTracker().applyVelocity(vx, vy, vz, System.nanoTime());
            }
        }

        if (name.equals("PacketPlayOutEntityDestroy")) {
            Object ids = NMSReflection.readObject(packet, "a");
            if (ids instanceof int[]) {
                for (int id : (int[]) ids) {
                    EntityPositionTracker.removeEntity(id);
                }
            }
        }
    }

    private void processAttack(int entityId) {
        Object nmsEntity = NMSReflection.getEntityById(player, entityId);
        AxisAlignedBB victimBB = null;
        boolean usingNms = false;

        if (nmsEntity != null) {
            victimBB = NMSReflection.getEntityBoundingBox(nmsEntity);
            usingNms = true;
        }

        if (victimBB == null) {
            double[] trackedPos = EntityPositionTracker.getPosition(entityId);
            if (trackedPos != null) {
                victimBB = new AxisAlignedBB(
                        trackedPos[0] - 0.3, trackedPos[1], trackedPos[2] - 0.3,
                        trackedPos[0] + 0.3, trackedPos[1] + 1.8, trackedPos[2] + 0.3
                );
            }
        }

        if (victimBB == null) {
            plugin.getLogger().warning("[Probability] " + player.getName()
                    + " could not locate entity " + entityId);
            return;
        }

        Object selfNms = NMSReflection.getEntityPlayer(player);
        float eyeHeight = NMSReflection.getHeadHeight(selfNms);

        PositionEntry bestEntry = null;
        double bestDist = Double.MAX_VALUE;
        int checked = 0;
        int historySize = data.getPositionHistory().size();

        PositionEntry[] snapshot = data.getHistorySnapshot();
        for (int i = snapshot.length - 1; i >= 0; i--) {
            PositionEntry entry = snapshot[i];
            long lastConfirmed = data.getLastConfirmedNanos();
            if (lastConfirmed > 0 && entry.getNanos() < lastConfirmed) continue;
            checked++;

            double dist = RayTracer.distanceToAABB(
                    new Vec3D(entry.getX(), entry.getY() + eyeHeight, entry.getZ()),
                    victimBB);

            if (dist < bestDist) {
                bestDist = dist;
                bestEntry = entry;
            }
        }

        data.recordObservable(ObsType.ATTACK_DISTANCE, Context.WALKING, bestDist);

        StatsConfig chiConfig = ((ProbabilityPlugin) plugin).getStatsConfig();
        ObservableConfig reachConfig = chiConfig.observable(ObsType.ATTACK_DISTANCE);

        if (!reachConfig.enabled() || reachConfig.fallbackToLegacy()) {
            if (checked == 0) {
                plugin.getLogger().info("[Probability] " + player.getName()
                        + " attack victim=" + entityId + " NO_DATA");
            } else {
                double threshold = ((ProbabilityPlugin) plugin).getAcConfig().getReachThreshold();
                long pingNanos = data.getActualPingNanos();
                if (pingNanos > 0) {
                    long pingMs = pingNanos / 1_000_000;
                    threshold += pingMs * ((ProbabilityPlugin) plugin).getAcConfig().getReachPingCompensation();
                }
                boolean flag = bestDist > threshold;
                if (flag) {
                    data.addFlag("REACH",
                            String.format("%.3f", bestDist) + " > " + String.format("%.3f", threshold));
                    ((ProbabilityPlugin) plugin).broadcastFlag(player.getName(), "REACH",
                            String.format("%.3f", bestDist) + " > " + String.format("%.3f", threshold)
                            + " checked=" + checked + "/" + historySize);
                }
                plugin.getLogger().info("[Probability] " + player.getName()
                        + " attack victim=" + entityId
                        + " dist=" + String.format("%.3f", bestDist)
                        + (usingNms ? " (nms)" : " (tracked)")
                        + " checked=" + checked + "/" + historySize);
            }
        }
    }

    private boolean isFlying(String name) {
        return name.equals("PacketPlayInFlying")
                || name.equals("PacketPlayInPosition")
                || name.equals("PacketPlayInPositionLook")
                || name.equals("PacketPlayInLook");
    }
}
