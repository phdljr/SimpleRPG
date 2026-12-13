package com.example.simplerpg.rpg;

import org.bukkit.Material;

import java.util.Locale;

/** 직업 3종 */
public enum RpgClass {

    WARRIOR("전사", "<red>", Material.IRON_SWORD, 30, 1.0,
            "근접 탱커. 높은 체력과 강력한 범위 공격"),
    MAGE("마법사", "<aqua>", Material.BLAZE_ROD, 20, 1.6,
            "원거리 마법 딜러. 마나 회복이 빠름"),
    ARCHER("궁수", "<green>", Material.BOW, 24, 1.2,
            "원거리 물리 딜러. 빠른 기동력");

    private final String displayName;
    private final String color;
    private final Material icon;
    private final double baseHealth;
    private final double manaRegenMultiplier;
    private final String description;

    RpgClass(String displayName, String color, Material icon, double baseHealth,
             double manaRegenMultiplier, String description) {
        this.displayName = displayName;
        this.color = color;
        this.icon = icon;
        this.baseHealth = baseHealth;
        this.manaRegenMultiplier = manaRegenMultiplier;
        this.description = description;
    }

    public String displayName() { return displayName; }
    public String color() { return color; }
    /** 색상 포함 이름 (MiniMessage) */
    public String colored() { return color + displayName + "</" + color.substring(1); }
    public Material icon() { return icon; }
    public double baseHealth() { return baseHealth; }
    public double manaRegenMultiplier() { return manaRegenMultiplier; }
    public String description() { return description; }

    /** 영문 id 또는 한글 이름으로 찾기. 없으면 null */
    public static RpgClass parse(String text) {
        if (text == null) return null;
        for (RpgClass c : values()) {
            if (c.name().equalsIgnoreCase(text) || c.displayName.equals(text)) return c;
        }
        return switch (text.toLowerCase(Locale.ROOT)) {
            case "warrior", "knight" -> WARRIOR;
            case "mage", "wizard" -> MAGE;
            case "archer", "ranger" -> ARCHER;
            default -> null;
        };
    }
}
