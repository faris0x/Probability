package net.faris.probability;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EntityPositionTracker {
    private static final Map<Integer, double[]> positions = new ConcurrentHashMap<>();

    public static void updatePosition(int entityId, double x, double y, double z) {
        positions.put(entityId, new double[]{x, y, z});
    }

    public static void removeEntity(int entityId) {
        positions.remove(entityId);
    }

    public static double[] getPosition(int entityId) {
        return positions.get(entityId);
    }
}
