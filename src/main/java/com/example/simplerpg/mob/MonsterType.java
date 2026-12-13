package com.example.simplerpg.mob;

import org.bukkit.entity.EntityType;

import java.util.Locale;

/** 일반 몬스터 5종 */
public enum MonsterType {

    GOBLIN("고블린", "<green>", EntityType.ZOMBIE, 1, 18, 3, 15, 0.9,
            "작고 재빠른 녹색 약탈자"),
    SKELETON_ARCHER("해골 궁수", "<white>", EntityType.SKELETON, 3, 24, 3, 20, 1.0,
            "멀리서 화살을 쏘는 언데드"),
    GIANT_SPIDER("독거미", "<dark_green>", EntityType.SPIDER, 5, 28, 4, 25, 1.4,
            "물리면 중독되는 거대 거미"),
    DARK_WITCH("어둠의 마녀", "<dark_purple>", EntityType.WITCH, 7, 32, 2, 35, 1.0,
            "저주 물약을 던지는 마녀"),
    ORC("오크 전사", "<gold>", EntityType.VINDICATOR, 9, 45, 8, 45, 1.15,
            "도끼를 휘두르는 강인한 전사");

    private final String displayName;
    private final String color;
    private final EntityType entityType;
    private final int level;
    private final double health;
    private final double damage;
    private final int xp;
    private final double scale;
    private final String description;

    MonsterType(String displayName, String color, EntityType entityType, int level, double health,
                double damage, int xp, double scale, String description) {
        this.displayName = displayName;
        this.color = color;
        this.entityType = entityType;
        this.level = level;
        this.health = health;
        this.damage = damage;
        this.xp = xp;
        this.scale = scale;
        this.description = description;
    }

    public String displayName() { return displayName; }
    public String color() { return color; }
    public EntityType entityType() { return entityType; }
    public int level() { return level; }
    public double health() { return health; }
    public double damage() { return damage; }
    public int xp() { return xp; }
    public double scale() { return scale; }
    public String description() { return description; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static MonsterType parse(String text) {
        for (MonsterType t : values()) {
            if (t.id().equalsIgnoreCase(text) || t.name().equalsIgnoreCase(text) || t.displayName.replace(" ", "").equals(text)) return t;
        }
        return null;
    }
}
