package com.example.simplerpg;

import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.mob.MonsterType;
import com.example.simplerpg.rpg.Leveling;
import com.example.simplerpg.rpg.PlayerData;
import com.example.simplerpg.rpg.RpgClass;
import com.example.simplerpg.rpg.Skill;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RpgDataTest {

    @Test
    void threeClasses() {
        assertEquals(3, RpgClass.values().length);
        assertEquals(RpgClass.WARRIOR, RpgClass.parse("warrior"));
        assertEquals(RpgClass.MAGE, RpgClass.parse("마법사"));
        assertEquals(RpgClass.ARCHER, RpgClass.parse("ARCHER"));
        assertNull(RpgClass.parse("thief"));
    }

    @Test
    void fourSkillsPerClassInSlotsOneToFour() {
        for (RpgClass c : RpgClass.values()) {
            List<Skill> skills = Skill.of(c);
            assertEquals(4, skills.size(), c + " 스킬 수");
            assertEquals(Set.of(1, 2, 3, 4), new HashSet<>(skills.stream().map(Skill::slot).toList()), c + " 슬롯");
        }
    }

    @Test
    void skillIconsAreUnique() {
        // 아이템 쿨타임 표시가 재질 단위라 아이콘이 겹치면 안 됨
        long distinct = Arrays.stream(Skill.values()).map(Skill::icon).distinct().count();
        assertEquals(Skill.values().length, distinct);
    }

    @Test
    void fiveMonstersThreeBosses() {
        assertEquals(5, MonsterType.values().length);
        assertEquals(3, BossType.values().length);
        assertEquals(MonsterType.ORC, MonsterType.parse("orc"));
        assertEquals(BossType.LICH, BossType.parse("lich"));
    }

    @Test
    void levelUpCarriesOverXp() {
        int need = Leveling.xpToNext(1);
        int[] r = Leveling.addXp(1, 0, need + 10, 30);
        assertEquals(2, r[0]);
        assertEquals(10, r[1]);
    }

    @Test
    void multipleLevelsAtOnce() {
        int total = Leveling.xpToNext(1) + Leveling.xpToNext(2) + Leveling.xpToNext(3);
        int[] r = Leveling.addXp(1, 0, total, 30);
        assertEquals(4, r[0]);
        assertEquals(0, r[1]);
    }

    @Test
    void maxLevelCapsXp() {
        int[] r = Leveling.addXp(29, 0, 1_000_000, 30);
        assertEquals(30, r[0]);
        assertEquals(0, r[1]);
        assertArrayEquals(new int[]{30, 0}, Leveling.addXp(30, 0, 500, 30));
    }

    @Test
    void cooldownTracking() {
        PlayerData d = new PlayerData();
        assertEquals(0, d.cooldownLeft(Skill.FIREBALL, 1000));
        d.startCooldown(Skill.FIREBALL, 1000);
        assertEquals(Skill.FIREBALL.cooldownSeconds() * 1000L, d.cooldownLeft(Skill.FIREBALL, 1000));
        assertEquals(0, d.cooldownLeft(Skill.FIREBALL, 1000 + Skill.FIREBALL.cooldownSeconds() * 1000L));
        d.clearCooldowns();
        assertEquals(0, d.cooldownLeft(Skill.FIREBALL, 1000));
    }
}
