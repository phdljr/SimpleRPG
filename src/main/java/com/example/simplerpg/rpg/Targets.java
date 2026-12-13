package com.example.simplerpg.rpg;

import com.example.simplerpg.Keys;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.List;

/** 스킬이 맞힐 수 있는 대상 판별. 플레이어·주민·펫 등은 맞히지 않는다 */
public final class Targets {

    private Targets() {}

    public static boolean isEnemy(Entity e) {
        if (!(e instanceof LivingEntity living) || living.isDead()) return false;
        if (e instanceof Player || e instanceof ArmorStand) return false;
        return e instanceof Enemy
                || e.getPersistentDataContainer().has(Keys.MONSTER)
                || e.getPersistentDataContainer().has(Keys.BOSS);
    }

    public static List<LivingEntity> enemiesNear(Location center, double radius) {
        return center.getWorld().getNearbyEntities(center, radius, radius, radius, Targets::isEnemy).stream()
                .map(e -> (LivingEntity) e)
                .filter(e -> e.getLocation().distanceSquared(center) <= radius * radius)
                .toList();
    }

    /** 무적 시간을 무시하고 플레이어가 준 피해로 처리 (처치 시 경험치가 플레이어에게 감) */
    public static void hit(LivingEntity target, double damage, Player attacker) {
        target.setNoDamageTicks(0);
        target.damage(damage, attacker);
    }
}
