package com.example.simplerpg.world;

import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.mob.MonsterType;

import java.util.List;

/**
 * RPG 월드 배치 규칙 (서버 없이 테스트 가능한 순수 로직)
 *
 *            북 (리치, 450)
 *                 │
 *  서 (이그니스, 700) ── 시작의 마을 ── 동 (고블린 왕, 250)
 *
 * 마을에서 멀어질수록 강한 몬스터가 나온다.
 */
public final class WorldLayout {

    /** 마을 광장 반지름 (31x31) */
    public static final int TOWN_RADIUS = 15;
    /** 블록 보호 범위 */
    public static final int TOWN_PROTECT_RADIUS = 18;
    /** 몬스터가 자연 스폰되지 않는 안전지대 반지름 */
    public static final int SAFE_RADIUS = 48;
    /** 투기장 바닥 반지름 */
    public static final int ARENA_RADIUS = 14;
    /** 보스가 이 거리 이상 투기장 중심에서 벗어나면 되돌아감 */
    public static final int ARENA_LEASH = 22;

    /** 지역 경계 (마을 중심으로부터의 거리) */
    public static final int ZONE_1_END = 200;
    public static final int ZONE_2_END = 400;

    private WorldLayout() {}

    /** 마을 중심 기준 투기장 위치 (x, z 오프셋). 음수 z = 북쪽 */
    public static int[] arenaOffset(BossType type) {
        return switch (type) {
            case GOBLIN_KING -> new int[]{250, 0};     // 동쪽
            case LICH -> new int[]{0, -450};           // 북쪽
            case INFERNO_BEAST -> new int[]{-700, 0};  // 서쪽
        };
    }

    /** 방향 이름 */
    public static String direction(BossType type) {
        return switch (type) {
            case GOBLIN_KING -> "동쪽";
            case LICH -> "북쪽";
            case INFERNO_BEAST -> "서쪽";
        };
    }

    /** 1 = 초원(약함), 2 = 황야, 3 = 위험지대. 0 = 안전지대 */
    public static int zone(double distanceFromTown) {
        if (distanceFromTown < SAFE_RADIUS) return 0;
        if (distanceFromTown < ZONE_1_END) return 1;
        if (distanceFromTown < ZONE_2_END) return 2;
        return 3;
    }

    public static String zoneName(int zone) {
        return switch (zone) {
            case 0 -> "<green>시작의 마을 (안전지대)";
            case 1 -> "<yellow>초원 지대 (Lv.1~5)";
            case 2 -> "<gold>황야 지대 (Lv.5~10)";
            default -> "<red>위험 지대 (Lv.10+)";
        };
    }

    /** 지역별로 나올 수 있는 몬스터 (가중치만큼 중복 포함) */
    public static List<MonsterType> monstersFor(int zone) {
        return switch (zone) {
            case 0 -> List.of();
            case 1 -> List.of(MonsterType.GOBLIN, MonsterType.GOBLIN, MonsterType.GOBLIN,
                    MonsterType.SKELETON_ARCHER, MonsterType.SKELETON_ARCHER);
            case 2 -> List.of(MonsterType.GOBLIN, MonsterType.SKELETON_ARCHER, MonsterType.SKELETON_ARCHER,
                    MonsterType.GIANT_SPIDER, MonsterType.GIANT_SPIDER, MonsterType.DARK_WITCH);
            default -> List.of(MonsterType.SKELETON_ARCHER, MonsterType.GIANT_SPIDER,
                    MonsterType.DARK_WITCH, MonsterType.DARK_WITCH, MonsterType.ORC, MonsterType.ORC, MonsterType.ORC);
        };
    }
}
