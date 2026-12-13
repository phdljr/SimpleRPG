package com.example.simplerpg;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** PersistentDataContainer / 속성 수정자 키 모음 */
public final class Keys {

    /** 스킬 아이템: 값 = Skill 이름 */
    public static NamespacedKey SKILL;
    /** 직업 무기·방어구 표시 */
    public static NamespacedKey CLASS_GEAR;
    /** RPG 몬스터: 값 = MonsterType 이름 */
    public static NamespacedKey MONSTER;
    /** 보스: 값 = BossType 이름 */
    public static NamespacedKey BOSS;
    /** 스킬로 쏜 화살: 값 = 피해량 */
    public static NamespacedKey SKILL_ARROW;
    /** 폭발 화살 표시 */
    public static NamespacedKey EXPLOSIVE;
    /** 마을 직업 석상: 값 = RpgClass 이름 */
    public static NamespacedKey STATUE;
    /** 직업·레벨 최대 체력 수정자 */
    public static NamespacedKey HEALTH_MOD;

    private Keys() {}

    public static void init(Plugin plugin) {
        SKILL = new NamespacedKey(plugin, "skill");
        CLASS_GEAR = new NamespacedKey(plugin, "class_gear");
        MONSTER = new NamespacedKey(plugin, "monster");
        BOSS = new NamespacedKey(plugin, "boss");
        SKILL_ARROW = new NamespacedKey(plugin, "skill_arrow");
        EXPLOSIVE = new NamespacedKey(plugin, "explosive");
        HEALTH_MOD = new NamespacedKey(plugin, "class_health");
        STATUE = new NamespacedKey(plugin, "statue");
    }
}
