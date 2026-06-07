package net.faris.probability.stats;

public enum ObsType {
    MOVEMENT_DELTA_XZ("movement_delta_xz", "xz"),
    MOVEMENT_DELTA_Y("movement_delta_y", "y"),
    PACKET_TIMING("inter_packet_arrival_ms", "timing"),
    ATTACK_DISTANCE("attack_distance", "combat"),
    GCD_VALUE("gcd_value", "combat"),
    YAW_DELTA("yaw_delta", "combat");

    private final String configKey;
    private final String category;

    ObsType(String configKey, String category) {
        this.configKey = configKey;
        this.category = category;
    }

    public String configKey() { return configKey; }
    public String category() { return category; }
}
