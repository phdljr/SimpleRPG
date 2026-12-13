package com.example.simplerpg.mob;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** 살아 있는 보스 목록 */
public final class BossManager {

    private final JavaPlugin plugin;
    private final Map<UUID, BossController> bosses = new HashMap<>();
    private Consumer<BossController> deathListener = c -> { };

    public BossManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public double barRange() {
        return plugin.getConfig().getDouble("boss-bar-range", 48);
    }

    public BossController spawn(BossType type, Location at) {
        Mob mob = MobFactory.spawnBoss(type, at);
        BossController c = new BossController(plugin, this, type, mob);
        bosses.put(mob.getUniqueId(), c);
        c.start();
        return c;
    }

    public BossController get(Entity e) {
        return bosses.get(e.getUniqueId());
    }

    void forget(BossController c) {
        bosses.remove(c.entity().getUniqueId());
    }

    /** 보스가 죽었을 때 */
    public BossController onDeath(Entity e) {
        BossController c = bosses.remove(e.getUniqueId());
        if (c != null) {
            c.stop(false);
            deathListener.accept(c);
        }
        return c;
    }

    /** 보스가 죽었을 때 알림 받을 곳 (투기장 재소환 대기시간 등) */
    public void setDeathListener(Consumer<BossController> listener) {
        this.deathListener = listener;
    }

    public List<BossController> all() {
        return new ArrayList<>(bosses.values());
    }

    /** 모든 보스 제거 (/rpg killall, 플러그인 종료) */
    public int removeAll() {
        int n = bosses.size();
        for (BossController c : bosses.values()) c.stop(true);
        bosses.clear();
        return n;
    }
}
