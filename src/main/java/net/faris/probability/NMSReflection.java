package net.faris.probability;

import io.netty.channel.Channel;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class NMSReflection {
    private static final String CRAFTBUKKIT = "org.bukkit.craftbukkit.v1_8_R3";
    private static final String NMS = "net.minecraft.server.v1_8_R3";

    private static Method getHandleMethod;
    private static Field playerConnectionField;
    private static Field networkManagerField;
    private static Field channelField;

    static {
        try {
            Class<?> craftPlayer = Class.forName(CRAFTBUKKIT + ".entity.CraftPlayer");
            getHandleMethod = craftPlayer.getDeclaredMethod("getHandle");

            Class<?> entityPlayer = Class.forName(NMS + ".EntityPlayer");
            playerConnectionField = entityPlayer.getDeclaredField("playerConnection");

            Class<?> playerConnection = Class.forName(NMS + ".PlayerConnection");
            networkManagerField = playerConnection.getDeclaredField("networkManager");

            Class<?> networkManager = Class.forName(NMS + ".NetworkManager");
            channelField = networkManager.getDeclaredField("channel");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Class<?> entityClass;
    private static Method entityBoundingBox;
    private static Field boundingBoxA;
    private static Field boundingBoxB;
    private static Field boundingBoxC;
    private static Field boundingBoxD;
    private static Field boundingBoxE;
    private static Field boundingBoxF;
    private static Method worldGetEntity;
    private static Method entityGetHeadHeight;

    static {
        try {
            entityClass = Class.forName(NMS + ".Entity");
            entityBoundingBox = entityClass.getDeclaredMethod("getBoundingBox");
            entityGetHeadHeight = entityClass.getDeclaredMethod("getHeadHeight");

            Class<?> boundingBoxClass = Class.forName(NMS + ".AxisAlignedBB");
            boundingBoxA = boundingBoxClass.getDeclaredField("a");
            boundingBoxB = boundingBoxClass.getDeclaredField("b");
            boundingBoxC = boundingBoxClass.getDeclaredField("c");
            boundingBoxD = boundingBoxClass.getDeclaredField("d");
            boundingBoxE = boundingBoxClass.getDeclaredField("e");
            boundingBoxF = boundingBoxClass.getDeclaredField("f");

            Class<?> worldClass = Class.forName(NMS + ".World");
            worldGetEntity = worldClass.getDeclaredMethod("a", int.class);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static Channel getChannel(Player player) {
        try {
            Object entityPlayer = getHandleMethod.invoke(player);
            Object playerConnection = playerConnectionField.get(entityPlayer);
            Object networkManager = networkManagerField.get(playerConnection);
            return (Channel) channelField.get(networkManager);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Object getEntityPlayer(Player player) {
        try {
            return getHandleMethod.invoke(player);
        } catch (Exception e) {
            return null;
        }
    }

    public static Object getEntityById(Player reference, int entityId) {
        try {
            Object entityPlayer = getHandleMethod.invoke(reference);
            Field worldField = findField(entityPlayer.getClass(), "world");
            Object world = worldField.get(entityPlayer);
            return worldGetEntity.invoke(world, entityId);
        } catch (Exception e) {
            return null;
        }
    }

    public static AxisAlignedBB getEntityBoundingBox(Object nmsEntity) {
        try {
            Object bb = entityBoundingBox.invoke(nmsEntity);
            double minX = boundingBoxA.getDouble(bb);
            double minY = boundingBoxB.getDouble(bb);
            double minZ = boundingBoxC.getDouble(bb);
            double maxX = boundingBoxD.getDouble(bb);
            double maxY = boundingBoxE.getDouble(bb);
            double maxZ = boundingBoxF.getDouble(bb);
            return new AxisAlignedBB(minX, minY, minZ, maxX, maxY, maxZ);
        } catch (Exception e) {
            return null;
        }
    }

    public static float getHeadHeight(Object nmsEntity) {
        try {
            return (float) entityGetHeadHeight.invoke(nmsEntity);
        } catch (Exception e) {
            return 1.62f;
        }
    }

    private static Field findField(Class<?> clazz, String name) throws NoSuchFieldException {
        try {
            Field f = clazz.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            Class<?> parent = clazz.getSuperclass();
            if (parent != null && parent != Object.class) {
                return findField(parent, name);
            }
            throw e;
        }
    }

    public static String getName(Object packet) {
        String name = packet.getClass().getName();
        int dollar = name.indexOf('$');
        if (dollar >= 0) {
            return name.substring(dollar + 1);
        }
        int lastDot = name.lastIndexOf('.');
        return name.substring(lastDot + 1);
    }

    public static double readDouble(Object packet, String field) {
        try {
            Field f = findField(packet.getClass(), field);
            return f.getDouble(packet);
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    public static int readInt(Object packet, String field) {
        try {
            Field f = findField(packet.getClass(), field);
            return f.getInt(packet);
        } catch (Exception e) {
            return -1;
        }
    }

    public static boolean readBoolean(Object packet, String field) {
        try {
            Field f = findField(packet.getClass(), field);
            return f.getBoolean(packet);
        } catch (Exception e) {
            return false;
        }
    }

    public static Object readObject(Object packet, String field) {
        try {
            Field f = findField(packet.getClass(), field);
            return f.get(packet);
        } catch (Exception e) {
            return null;
        }
    }

    public static float readFloat(Object packet, String field) {
        try {
            Field f = findField(packet.getClass(), field);
            return f.getFloat(packet);
        } catch (Exception e) {
            return Float.NaN;
        }
    }
}
