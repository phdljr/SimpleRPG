package com.example.simplerpg.rpg;

/** 레벨·경험치 계산 (서버 없이 테스트 가능한 순수 로직) */
public final class Leveling {

    private Leveling() {}

    /** 해당 레벨에서 다음 레벨까지 필요한 경험치 */
    public static int xpToNext(int level) {
        return 50 + level * 50;
    }

    /** 레벨당 추가 최대 체력 (레벨 1 = 0) */
    public static double bonusHealth(int level) {
        return (level - 1) * 1.0;
    }

    /** 레벨에 따른 스킬 피해 배율 (레벨 1 = 1.0, 레벨당 +4%) */
    public static double damageMultiplier(int level) {
        return 1.0 + (level - 1) * 0.04;
    }

    /**
     * 경험치를 더한 결과. 최대 레벨에 도달하면 경험치는 0 으로 고정.
     * @return {level, xp}
     */
    public static int[] addXp(int level, int xp, int gained, int maxLevel) {
        if (level >= maxLevel) return new int[]{maxLevel, 0};
        xp += Math.max(0, gained);
        while (level < maxLevel && xp >= xpToNext(level)) {
            xp -= xpToNext(level);
            level++;
        }
        if (level >= maxLevel) xp = 0;
        return new int[]{level, xp};
    }
}
