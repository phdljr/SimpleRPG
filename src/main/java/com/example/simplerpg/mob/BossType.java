package com.example.simplerpg.mob;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.entity.EntityType;

import java.util.Locale;

/** 보스 3종 */
public enum BossType {

    GOBLIN_KING("고블린 왕 그롬", "<green>", EntityType.ZOMBIE, 15, 350, 10, 600, 2.2, BossBar.Color.GREEN,
            "대지 강타 · 고블린 소환 · 체력 50% 이하 광폭화"),
    LICH("리치 모르가스", "<dark_purple>", EntityType.WITHER_SKELETON, 22, 500, 9, 1000, 1.5, BossBar.Color.PURPLE,
            "암흑 화살 · 해골 궁수 소환 · 순간이동 · 서리 폭발"),
    INFERNO_BEAST("화염 거수 이그니스", "<red>", EntityType.RAVAGER, 30, 800, 14, 1800, 1.6, BossBar.Color.RED,
            "운석 낙하 · 화염 진각 · 돌진 · 체력 50% 이하 오크 소환과 화염 오라");

    private final String displayName;
    private final String color;
    private final EntityType entityType;
    private final int level;
    private final double health;
    private final double damage;
    private final int xp;
    private final double scale;
    private final BossBar.Color barColor;
    private final String description;

    BossType(String displayName, String color, EntityType entityType, int level, double health, double damage,
             int xp, double scale, BossBar.Color barColor, String description) {
        this.displayName = displayName;
        this.color = color;
        this.entityType = entityType;
        this.level = level;
        this.health = health;
        this.damage = damage;
        this.xp = xp;
        this.scale = scale;
        this.barColor = barColor;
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
    public BossBar.Color barColor() { return barColor; }
    public String description() { return description; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static BossType parse(String text) {
        for (BossType t : values()) {
            if (t.id().equalsIgnoreCase(text) || t.name().equalsIgnoreCase(text)) return t;
        }
        return null;
    }
}
