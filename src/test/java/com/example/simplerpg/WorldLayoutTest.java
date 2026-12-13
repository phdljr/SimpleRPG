package com.example.simplerpg;

import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.mob.MonsterType;
import com.example.simplerpg.world.WorldLayout;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WorldLayoutTest {

    @Test
    void zonesByDistance() {
        assertEquals(0, WorldLayout.zone(0));
        assertEquals(0, WorldLayout.zone(WorldLayout.SAFE_RADIUS - 1));
        assertEquals(1, WorldLayout.zone(WorldLayout.SAFE_RADIUS));
        assertEquals(2, WorldLayout.zone(WorldLayout.ZONE_1_END));
        assertEquals(3, WorldLayout.zone(WorldLayout.ZONE_2_END + 1));
    }

    @Test
    void safeZoneHasNoMonsters() {
        assertTrue(WorldLayout.monstersFor(0).isEmpty());
    }

    @Test
    void allFiveMonstersAppearSomewhere() {
        Set<MonsterType> seen = new HashSet<>();
        for (int z = 1; z <= 3; z++) seen.addAll(WorldLayout.monstersFor(z));
        assertEquals(Set.of(MonsterType.values()), seen);
    }

    @Test
    void orcsOnlyInDangerZone() {
        assertFalse(WorldLayout.monstersFor(1).contains(MonsterType.ORC));
        assertFalse(WorldLayout.monstersFor(2).contains(MonsterType.ORC));
        assertTrue(WorldLayout.monstersFor(3).contains(MonsterType.ORC));
    }

    @Test
    void arenasGetFartherWithBossLevel() {
        double prev = 0;
        for (BossType b : BossType.values()) {
            int[] o = WorldLayout.arenaOffset(b);
            double d = Math.hypot(o[0], o[1]);
            assertTrue(d > prev, b + " 투기장이 이전 보스보다 멀어야 함");
            assertTrue(d > WorldLayout.SAFE_RADIUS + WorldLayout.ARENA_RADIUS, b + " 투기장이 안전지대와 겹침");
            prev = d;
        }
    }

    @Test
    void arenasDoNotOverlap() {
        BossType[] all = BossType.values();
        for (int i = 0; i < all.length; i++) {
            for (int j = i + 1; j < all.length; j++) {
                int[] a = WorldLayout.arenaOffset(all[i]), b = WorldLayout.arenaOffset(all[j]);
                assertTrue(Math.hypot(a[0] - b[0], a[1] - b[1]) > WorldLayout.ARENA_RADIUS * 4);
            }
        }
    }
}
