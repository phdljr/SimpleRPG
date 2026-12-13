package com.example.simplerpg.mob;

import com.example.simplerpg.Keys;
import com.example.simplerpg.rpg.PlayerService;
import com.example.simplerpg.util.Msg;
import com.example.simplerpg.world.RpgWorld;
import com.example.simplerpg.world.WorldLayout;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 몬스터 자연 스폰 교체, 특수 공격, 처치 보상, 보스 처리 */
public final class MobListener implements Listener {

    private final JavaPlugin plugin;
    private final PlayerService players;
    private final BossManager bosses;
    private final RpgWorld rpgWorld;

    public MobListener(JavaPlugin plugin, PlayerService players, BossManager bosses, RpgWorld rpgWorld) {
        this.rpgWorld = rpgWorld;
        this.plugin = plugin;
        this.players = players;
        this.bosses = bosses;
    }

    // ───────────── 자연 스폰 교체 ─────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        if (!(e.getEntity() instanceof Enemy)) return;
        Location loc = e.getLocation();
        if (loc.getWorld().getEnvironment() != World.Environment.NORMAL) return;

        // RPG 월드: 마을 근처는 안전지대, 멀어질수록 강한 몬스터
        int zone = rpgWorld.zoneAt(loc);
        if (zone == 0) {
            e.setCancelled(true);
            return;
        }
        double chance = plugin.getConfig().getDouble("natural-replace-chance", 0.35);
        if (ThreadLocalRandom.current().nextDouble() >= chance) return;
        List<MonsterType> pool = zone > 0 ? WorldLayout.monstersFor(zone) : List.of(MonsterType.values());
        MonsterType type = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        if (!MobFactory.hasRoom(type, loc)) {
            type = MobFactory.hasRoom(MonsterType.SKELETON_ARCHER, loc) ? MonsterType.SKELETON_ARCHER : null;
        }
        if (type == null) return;   // 좁은 곳이면 바닐라 몹 그대로
        e.setCancelled(true);
        MobFactory.spawnMonster(type, loc);
    }

    /** 고블린(아기 좀비)이 물에 빠져 드라운드로 변하는 등 변신 방지 */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        if (MobFactory.monsterOf(e.getEntity()) != null || MobFactory.bossOf(e.getEntity()) != null) e.setCancelled(true);
    }

    // ───────────── 전투 ─────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent e) {
        Entity attacker = e.getDamager();
        if (attacker instanceof Projectile proj && proj.getShooter() instanceof Entity shooter) attacker = shooter;

        // RPG 몬스터·보스끼리는 서로 공격하지 않음 (보스 기술·화살 오사 방지)
        if (isRpgMob(attacker) && isRpgMob(e.getEntity())) {
            e.setCancelled(true);
            return;
        }

        // 보스 기여자 기록
        if (attacker instanceof Player p) {
            BossController c = bosses.get(e.getEntity());
            if (c != null) c.addContributor(p);
        }

        // 몬스터 특수 공격
        MonsterType type = MobFactory.monsterOf(attacker);
        if (type != null && e.getEntity() instanceof LivingEntity victim) {
            switch (type) {
                case GIANT_SPIDER -> victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 80, 0));
                case ORC -> victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
                case GOBLIN -> {
                    if (ThreadLocalRandom.current().nextDouble() < 0.25) {
                        victim.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0));
                    }
                }
                case SKELETON_ARCHER -> {
                    if (e.getDamager() instanceof Projectile) {
                        victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0));
                    }
                }
                case DARK_WITCH -> { }
            }
        }
    }

    private boolean isRpgMob(Entity e) {
        return MobFactory.monsterOf(e) != null || MobFactory.bossOf(e) != null;
    }

    /** 체력 이름표 갱신 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof LivingEntity living && MobFactory.monsterOf(living) != null) {
            Bukkit.getScheduler().runTask(plugin, () -> { if (living.isValid()) MobFactory.updateName(living); });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof LivingEntity living && MobFactory.monsterOf(living) != null) {
            Bukkit.getScheduler().runTask(plugin, () -> { if (living.isValid()) MobFactory.updateName(living); });
        }
    }

    // ───────────── 처치 보상 ─────────────

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead instanceof Player) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();

        BossType boss = MobFactory.bossOf(dead);
        if (boss != null) {
            BossController c = bosses.onDeath(dead);
            e.getDrops().clear();
            e.getDrops().add(new ItemStack(Material.DIAMOND, 3 + boss.ordinal() * 2));
            e.getDrops().add(new ItemStack(Material.EMERALD, 8 + boss.ordinal() * 4));
            e.getDrops().add(new ItemStack(Material.GOLDEN_APPLE, 2));
            if (boss == BossType.INFERNO_BEAST) e.getDrops().add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE));
            if (boss == BossType.LICH) e.getDrops().add(new ItemStack(Material.TOTEM_OF_UNDYING));
            e.setDroppedExp(200 + boss.ordinal() * 150);
            Msg.broadcast("<gold>★ " + boss.color() + "<bold>" + boss.displayName() + "</bold> <gold>을(를) 쓰러뜨렸습니다!");
            if (c != null) {
                for (UUID id : c.contributors()) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) {
                        players.addXp(p, boss.xp());
                        Msg.send(p, "<gold>보스 처치 보상 <yellow>+" + boss.xp() + " XP");
                    }
                }
            } else if (dead.getKiller() != null) {
                players.addXp(dead.getKiller(), boss.xp());
            }
            return;
        }

        Player killer = dead.getKiller();
        MonsterType type = MobFactory.monsterOf(dead);
        if (type != null) {
            if (r.nextDouble() < 0.5) e.getDrops().add(new ItemStack(Material.EMERALD, 1 + r.nextInt(2)));
            if (r.nextDouble() < 0.3) e.getDrops().add(new ItemStack(Material.GOLD_NUGGET, 2 + r.nextInt(5)));
            switch (type) {
                case GOBLIN -> { if (r.nextDouble() < 0.3) e.getDrops().add(new ItemStack(Material.BREAD, 2)); }
                case SKELETON_ARCHER -> e.getDrops().add(new ItemStack(Material.ARROW, 2 + r.nextInt(4)));
                case GIANT_SPIDER -> { if (r.nextDouble() < 0.4) e.getDrops().add(new ItemStack(Material.SPIDER_EYE)); }
                case DARK_WITCH -> { if (r.nextDouble() < 0.4) e.getDrops().add(new ItemStack(Material.EXPERIENCE_BOTTLE, 2)); }
                case ORC -> { if (r.nextDouble() < 0.2) e.getDrops().add(new ItemStack(Material.IRON_INGOT, 2)); }
            }
            e.setDroppedExp(e.getDroppedExp() + type.level());
            if (killer != null) players.addXp(killer, type.xp());
            return;
        }

        // 바닐라 적대 몹도 소량의 RPG 경험치
        if (killer != null && dead instanceof Enemy) players.addXp(killer, 5);
    }

    // ───────────── 잔여 보스 정리 ─────────────

    /** 서버 재시작 등으로 조종기가 없는 보스가 다시 로드되면 제거 */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity entity : e.getEntities()) {
            if (entity.getPersistentDataContainer().has(Keys.BOSS) && bosses.get(entity) == null) {
                entity.remove();
            }
        }
    }
}
