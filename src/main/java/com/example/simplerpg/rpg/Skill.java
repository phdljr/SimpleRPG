package com.example.simplerpg.rpg;

import org.bukkit.Material;

import java.util.Arrays;
import java.util.List;

/**
 * 직업별 스킬 4개씩, 총 12개.
 * 스킬 아이템은 핫바 2~5번 칸(인덱스 1~4)에 지급되고, 손에 들고 우클릭하면 시전된다.
 */
public enum Skill {

    // ── 전사 ──
    POWER_STRIKE(RpgClass.WARRIOR, 1, "강타", Material.IRON_AXE, 15, 5,
            "전방 부채꼴의 적에게 큰 피해를 주고 밀쳐냅니다."),
    CHARGE(RpgClass.WARRIOR, 2, "돌진", Material.FEATHER, 20, 8,
            "바라보는 방향으로 돌진하며 부딪힌 적에게 피해를 줍니다."),
    WHIRLWIND(RpgClass.WARRIOR, 3, "회전베기", Material.GOLDEN_SWORD, 30, 10,
            "주변 4블록의 모든 적을 베어냅니다."),
    WAR_CRY(RpgClass.WARRIOR, 4, "전투의 함성", Material.GOAT_HORN, 40, 30,
            "8초간 힘·저항 버프, 주변 적의 어그로를 끌어옵니다."),

    // ── 마법사 ──
    FIREBALL(RpgClass.MAGE, 1, "화염구", Material.BLAZE_POWDER, 15, 2,
            "직선으로 화염구를 날려 폭발 피해와 화상을 입힙니다."),
    FROST_NOVA(RpgClass.MAGE, 2, "서리 폭발", Material.PACKED_ICE, 30, 10,
            "주변 5블록의 적에게 피해를 주고 크게 느려지게 합니다."),
    LIGHTNING(RpgClass.MAGE, 3, "낙뢰", Material.LIGHTNING_ROD, 40, 8,
            "바라보는 지점(최대 30블록)에 번개를 떨어뜨립니다."),
    BLINK(RpgClass.MAGE, 4, "순간이동", Material.ENDER_PEARL, 25, 6,
            "바라보는 방향으로 최대 10블록 순간이동합니다."),

    // ── 궁수 ──
    RAPID_SHOT(RpgClass.ARCHER, 1, "연사", Material.ARROW, 15, 4,
            "1초 동안 화살 6발을 빠르게 발사합니다."),
    MULTI_SHOT(RpgClass.ARCHER, 2, "확산 사격", Material.SPECTRAL_ARROW, 25, 7,
            "부채꼴로 화살 7발을 한 번에 발사합니다."),
    EXPLOSIVE_ARROW(RpgClass.ARCHER, 3, "폭발 화살", Material.TNT, 35, 10,
            "맞은 곳에서 폭발하는 화살을 쏩니다. (지형 파괴 없음)"),
    BACKSTEP(RpgClass.ARCHER, 4, "후방 도약", Material.RABBIT_FOOT, 20, 8,
            "뒤로 크게 도약하고 3초간 신속 효과를 얻습니다.");

    private final RpgClass rpgClass;
    private final int slot;
    private final String displayName;
    private final Material icon;
    private final int manaCost;
    private final int cooldownSeconds;
    private final String description;

    Skill(RpgClass rpgClass, int slot, String displayName, Material icon, int manaCost,
          int cooldownSeconds, String description) {
        this.rpgClass = rpgClass;
        this.slot = slot;
        this.displayName = displayName;
        this.icon = icon;
        this.manaCost = manaCost;
        this.cooldownSeconds = cooldownSeconds;
        this.description = description;
    }

    public RpgClass rpgClass() { return rpgClass; }
    /** 스킬 번호 1~4 (핫바 인덱스와 같음) */
    public int slot() { return slot; }
    public String displayName() { return displayName; }
    public Material icon() { return icon; }
    public int manaCost() { return manaCost; }
    public int cooldownSeconds() { return cooldownSeconds; }
    public String description() { return description; }

    public static List<Skill> of(RpgClass rpgClass) {
        return Arrays.stream(values()).filter(s -> s.rpgClass == rpgClass).toList();
    }
}
