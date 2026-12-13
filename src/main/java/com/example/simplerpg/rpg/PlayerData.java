package com.example.simplerpg.rpg;

import java.util.EnumMap;
import java.util.Map;

/** 플레이어 한 명의 RPG 상태 */
public final class PlayerData {

    private RpgClass rpgClass;
    private int level = 1;
    private int xp;
    private double mana;
    private final Map<Skill, Long> cooldownUntil = new EnumMap<>(Skill.class);

    public RpgClass rpgClass() { return rpgClass; }
    public void setRpgClass(RpgClass rpgClass) { this.rpgClass = rpgClass; }
    public int level() { return level; }
    public void setLevel(int level) { this.level = Math.max(1, level); }
    public int xp() { return xp; }
    public void setXp(int xp) { this.xp = Math.max(0, xp); }
    public double mana() { return mana; }
    public void setMana(double mana) { this.mana = mana; }

    /** 남은 쿨다운(ms). 0 이면 사용 가능 */
    public long cooldownLeft(Skill skill, long now) {
        return Math.max(0, cooldownUntil.getOrDefault(skill, 0L) - now);
    }

    public void startCooldown(Skill skill, long now) {
        cooldownUntil.put(skill, now + skill.cooldownSeconds() * 1000L);
    }

    public void clearCooldowns() {
        cooldownUntil.clear();
    }
}
