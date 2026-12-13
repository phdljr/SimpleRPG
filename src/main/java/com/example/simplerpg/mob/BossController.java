package com.example.simplerpg.mob;

import com.example.simplerpg.util.Msg;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 보스 한 마리의 AI(기술 패턴)·체력바·기여자 관리 */
public final class BossController {

    private static final int TICK = 10;   // 0.5초마다 판단

    private final JavaPlugin plugin;
    private final BossManager manager;
    private final BossType type;
    private final Mob boss;
    private final BossBar bar;
    private final Set<Player> viewers = new HashSet<>();
    private final Set<UUID> contributors = new HashSet<>();
    private BukkitTask task;

    private int ticks;
    private int skillA, skillB, skillC;   // 기술별 남은 쿨타임(판단 횟수)
    private boolean enraged;
    private int idleTicks;
    /** 투기장 보스: 중심, 귀환 지점, 이탈 허용 거리 */
    private Location home;
    private Location homeSpawn;
    private double leash;

    public BossController(JavaPlugin plugin, BossManager manager, BossType type, Mob boss) {
        this.plugin = plugin;
        this.manager = manager;
        this.type = type;
        this.boss = boss;
        this.bar = BossBar.bossBar(Msg.mm(type.color() + "<bold>" + type.displayName()), 1f, type.barColor(), BossBar.Overlay.NOTCHED_10);
        skillA = 8;
        skillB = 14;
        skillC = 20;
    }

    public Mob entity() { return boss; }
    public BossType type() { return type; }
    public Set<UUID> contributors() { return contributors; }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, TICK, TICK);
        World w = boss.getWorld();
        w.playSound(boss.getLocation(), Sound.ENTITY_WITHER_SPAWN, 2f, 0.8f);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, boss.getLocation(), 2);
        Msg.broadcast("<dark_red>☠ " + type.color() + "<bold>" + type.displayName() + "</bold> <gray>이(가) 나타났습니다! "
                + "<white>(" + w.getName() + " " + boss.getLocation().getBlockX() + ", " + boss.getLocation().getBlockY()
                + ", " + boss.getLocation().getBlockZ() + ")");
    }

    /** 정리 (사망·플러그인 종료 시) */
    public void stop(boolean removeEntity) {
        if (task != null) task.cancel();
        for (Player p : viewers) p.hideBossBar(bar);
        viewers.clear();
        if (removeEntity && boss.isValid()) boss.remove();
    }

    public void addContributor(Player p) {
        contributors.add(p.getUniqueId());
    }

    /** 투기장에 묶기: center 에서 leash 이상 벗어나면 spawn 으로 되돌아감 */
    public void setHome(Location center, Location spawn, double leash) {
        this.home = center;
        this.homeSpawn = spawn;
        this.leash = leash;
    }

    private void leashCheck() {
        if (home == null || !boss.getWorld().equals(home.getWorld())) return;
        Location l = boss.getLocation();
        double dx = l.getX() - home.getX(), dz = l.getZ() - home.getZ();
        if (dx * dx + dz * dz <= leash * leash && Math.abs(l.getY() - home.getY()) < 10) return;
        boss.getWorld().spawnParticle(Particle.PORTAL, l.add(0, 1, 0), 60, 0.6, 1, 0.6, 0.5);
        boss.teleport(homeSpawn);
        boss.getWorld().playSound(homeSpawn, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.5f);
        announceNearby(type.color() + type.displayName() + " <gray>이(가) 투기장으로 돌아갔습니다.");
    }

    // ───────────── 메인 루프 ─────────────

    private void tick() {
        if (!boss.isValid() || boss.isDead()) {
            manager.forget(this);
            stop(false);
            return;
        }
        ticks++;
        if (ticks % 4 == 0) leashCheck();
        updateBar();
        Player target = nearestPlayer(32);
        if (target == null) {
            // 주변에 아무도 없으면 1분 뒤 체력 회복 (전투 초기화)
            if (++idleTicks == 120) {
                heal(maxHealth());
                contributors.clear();
            }
            return;
        }
        idleTicks = 0;
        if (boss.getTarget() == null || !(boss.getTarget() instanceof Player)) boss.setTarget(target);

        double ratio = boss.getHealth() / maxHealth();
        if (!enraged && ratio <= 0.5) enrage();

        int speedUp = enraged ? 2 : 1;
        skillA -= speedUp;
        skillB -= speedUp;
        skillC -= speedUp;
        switch (type) {
            case GOBLIN_KING -> goblinKing(target);
            case LICH -> lich(target);
            case INFERNO_BEAST -> infernoBeast(target);
        }
    }

    private void enrage() {
        enraged = true;
        World w = boss.getWorld();
        w.playSound(boss.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, 0.7f);
        w.spawnParticle(Particle.ANGRY_VILLAGER, boss.getLocation().add(0, 2, 0), 30, 1.5, 1.5, 1.5, 0);
        bar.overlay(BossBar.Overlay.NOTCHED_20);
        announceNearby("<dark_red><bold>" + type.displayName() + "</bold><red> 이(가) 분노했습니다!");
        switch (type) {
            case GOBLIN_KING -> {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1));
                boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0));
            }
            case LICH -> boss.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 0));
            case INFERNO_BEAST -> {
                boss.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 0));
                for (int i = 0; i < 3; i++) summon(MonsterType.ORC, 4);
            }
        }
    }

    // ───────────── 고블린 왕 ─────────────

    private void goblinKing(Player target) {
        if (skillA <= 0) {   // 대지 강타
            skillA = 12;
            telegraph(boss.getLocation(), 6, Particle.CLOUD, () -> {
                Location c = boss.getLocation();
                c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
                c.getWorld().spawnParticle(Particle.EXPLOSION, c, 8, 3, 0.2, 3, 0);
                for (Player p : playersNear(c, 6)) {
                    p.damage(type.damage() * 0.9, boss);
                    p.setVelocity(new Vector(0, 1.1, 0));
                }
            });
        }
        if (skillB <= 0) {   // 고블린 소환
            skillB = 30;
            int n = enraged ? 4 : 3;
            for (int i = 0; i < n; i++) summon(MonsterType.GOBLIN, 3);
            announceNearby("<green>고블린 왕: <white>\"녀석들아, 쳐라!\"");
        }
        if (skillC <= 0) {   // 도약 내려찍기
            skillC = 18;
            Vector jump = target.getLocation().toVector().subtract(boss.getLocation().toVector());
            jump.setY(0).multiply(0.18).setY(1.0);
            boss.setVelocity(jump);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!boss.isValid()) return;
                Location c = boss.getLocation();
                c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
                c.getWorld().playSound(c, Sound.ENTITY_IRON_GOLEM_ATTACK, 2f, 0.5f);
                for (Player p : playersNear(c, 4)) p.damage(type.damage(), boss);
            }, 25L);
        }
    }

    // ───────────── 리치 ─────────────

    private void lich(Player target) {
        if (skillA <= 0) {   // 암흑 화살 3연발
            skillA = 5;
            for (int i = 0; i < 3; i++) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> shadowBolt(target), i * 6L);
            }
        }
        if (skillB <= 0) {   // 해골 궁수 소환
            skillB = 32;
            for (int i = 0; i < (enraged ? 3 : 2); i++) summon(MonsterType.SKELETON_ARCHER, 4);
            announceNearby("<dark_purple>리치: <white>\"일어나라, 망자들이여...\"");
        }
        if (skillC <= 0) {   // 순간이동 후 서리 폭발
            skillC = enraged ? 14 : 22;
            Location from = boss.getLocation();
            Location to = target.getLocation().clone().add(randomOffset(5));
            to.setY(target.getLocation().getY());
            if (to.getBlock().isPassable() && to.clone().add(0, 1, 0).getBlock().isPassable()) {
                from.getWorld().spawnParticle(Particle.PORTAL, from.add(0, 1, 0), 60, 0.5, 1, 0.5, 0.5);
                boss.teleport(to);
                to.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.6f);
            }
            telegraph(boss.getLocation(), 5, Particle.SNOWFLAKE, () -> {
                Location c = boss.getLocation();
                c.getWorld().playSound(c, Sound.BLOCK_GLASS_BREAK, 1.5f, 0.5f);
                c.getWorld().spawnParticle(Particle.SNOWFLAKE, c, 120, 4, 0.5, 4, 0.05);
                for (Player p : playersNear(c, 5)) {
                    p.damage(type.damage() * 0.8, boss);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2));
                    p.setFreezeTicks(Math.max(p.getFreezeTicks(), 160));
                }
            });
        }
    }

    private void shadowBolt(Player target) {
        if (!boss.isValid() || !target.isValid()) return;
        World w = boss.getWorld();
        Location start = boss.getEyeLocation();
        Vector dir = target.getEyeLocation().toVector().subtract(start.toVector()).normalize();
        w.playSound(start, Sound.ENTITY_WITHER_SHOOT, 1f, 1.4f);
        new BukkitRunnable() {
            final Location pos = start.clone();
            int step = 0;
            @Override public void run() {
                for (int i = 0; i < 2; i++) {
                    pos.add(dir.clone().multiply(0.6));
                    w.spawnParticle(Particle.WITCH, pos, 3, 0.05, 0.05, 0.05, 0);
                    w.spawnParticle(Particle.SQUID_INK, pos, 1, 0, 0, 0, 0);
                    if (pos.getBlock().isSolid() || ++step > 50) { cancel(); return; }
                    for (Player p : playersNear(pos, 1.0)) {
                        p.damage(type.damage() * 0.7, boss);
                        p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ───────────── 화염 거수 ─────────────

    private void infernoBeast(Player target) {
        if (enraged) {   // 화염 오라
            for (Player p : playersNear(boss.getLocation(), 3.5)) p.setFireTicks(Math.max(p.getFireTicks(), 40));
            boss.getWorld().spawnParticle(Particle.FLAME, boss.getLocation().add(0, 1, 0), 20, 1.5, 0.8, 1.5, 0.02);
        }
        if (skillA <= 0) {   // 운석 낙하: 각 플레이어 위치에 경고 후 폭발
            skillA = 16;
            announceNearby("<red>하늘에서 운석이 떨어집니다! <yellow>붉은 원을 피하세요!");
            for (Player p : playersNear(boss.getLocation(), 24)) {
                Location at = p.getLocation().clone();
                meteor(at);
                if (enraged) meteor(at.clone().add(randomOffset(4)));
            }
        }
        if (skillB <= 0) {   // 화염 진각
            skillB = 10;
            telegraph(boss.getLocation(), 5, Particle.FLAME, () -> {
                Location c = boss.getLocation();
                c.getWorld().playSound(c, Sound.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
                c.getWorld().spawnParticle(Particle.LAVA, c, 40, 3, 0.3, 3, 0);
                for (Player p : playersNear(c, 5)) {
                    p.damage(type.damage() * 0.8, boss);
                    p.setFireTicks(100);
                    Vector out = p.getLocation().toVector().subtract(c.toVector()).setY(0);
                    if (out.lengthSquared() > 0.01) p.setVelocity(out.normalize().multiply(1.3).setY(0.6));
                }
            });
        }
        if (skillC <= 0) {   // 돌진
            skillC = 14;
            Vector dir = target.getLocation().toVector().subtract(boss.getLocation().toVector()).setY(0);
            if (dir.lengthSquared() < 0.01) return;
            dir.normalize();
            boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.8f);
            new BukkitRunnable() {
                int t = 0;
                final Set<UUID> hit = new HashSet<>();
                @Override public void run() {
                    if (!boss.isValid() || t++ > 12) { cancel(); return; }
                    boss.setVelocity(dir.clone().multiply(1.1).setY(boss.getVelocity().getY()));
                    boss.getWorld().spawnParticle(Particle.FLAME, boss.getLocation(), 8, 0.6, 0.2, 0.6, 0.02);
                    for (Player p : playersNear(boss.getLocation(), 2.5)) {
                        if (hit.add(p.getUniqueId())) {
                            p.damage(type.damage(), boss);
                            p.setVelocity(dir.clone().multiply(1.5).setY(0.7));
                        }
                    }
                }
            }.runTaskTimer(plugin, 10L, 1L);
        }
    }

    private void meteor(Location at) {
        World w = at.getWorld();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!boss.isValid()) { cancel(); return; }
                if (t < 30) {   // 1.5초 경고
                    circle(at, 2.5);
                    double h = 12 - t * 0.4;
                    w.spawnParticle(Particle.FLAME, at.clone().add(0, h, 0), 6, 0.3, 0.3, 0.3, 0.01);
                    t++;
                    return;
                }
                w.spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
                w.spawnParticle(Particle.LAVA, at, 20, 1.5, 0.3, 1.5, 0);
                w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.8f);
                for (Player p : playersNear(at, 2.8)) {
                    p.damage(type.damage() * 1.1, boss);
                    p.setFireTicks(80);
                }
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ───────────── 공통 도구 ─────────────

    /** 경고 원을 1초간 보여 준 뒤 효과 실행 (피할 시간 제공) */
    private void telegraph(Location center, double radius, Particle particle, Runnable effect) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!boss.isValid()) { cancel(); return; }
                if (t++ < 4) {
                    Location c = boss.getLocation();
                    circle(c, radius);
                    c.getWorld().spawnParticle(particle,
                            c, 15, radius / 2, 0.1, radius / 2, 0.01);
                    return;
                }
                effect.run();
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    private void circle(Location c, double r) {
        World w = c.getWorld();
        int points = (int) (r * 12);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            w.spawnParticle(Particle.DUST, c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0,
                    new Particle.DustOptions(org.bukkit.Color.RED, 1.2f));
        }
    }

    private void summon(MonsterType type, double spread) {
        Location at = boss.getLocation().add(randomOffset(spread));
        if (!at.getBlock().isPassable()) at = boss.getLocation();
        Mob mob = MobFactory.spawnMonster(type, at);
        boss.getWorld().spawnParticle(Particle.LARGE_SMOKE, at.add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
        Player near = nearestPlayer(24);
        if (near != null) mob.setTarget(near);
    }

    private Vector randomOffset(double spread) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return new Vector(r.nextDouble(-spread, spread), 0, r.nextDouble(-spread, spread));
    }

    private Player nearestPlayer(double range) {
        Location c = boss.getLocation();
        return playersNear(c, range).stream()
                .min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(c)))
                .orElse(null);
    }

    private List<Player> playersNear(Location c, double range) {
        return c.getWorld().getPlayers().stream()
                .filter(p -> p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)
                .filter(p -> !p.isDead() && p.getLocation().distanceSquared(c) <= range * range)
                .toList();
    }

    private void announceNearby(String text) {
        for (Player p : playersNear(boss.getLocation(), manager.barRange())) Msg.send(p, text);
    }

    private double maxHealth() {
        AttributeInstance a = boss.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? type.health() : a.getValue();
    }

    private void heal(double amount) {
        boss.setHealth(Math.min(maxHealth(), boss.getHealth() + amount));
    }

    private void updateBar() {
        bar.progress((float) Math.max(0, Math.min(1, boss.getHealth() / maxHealth())));
        bar.name(Msg.mm(type.color() + "<bold>" + type.displayName() + "</bold> <gray>[Lv." + type.level() + "] <white>"
                + (int) Math.ceil(boss.getHealth()) + " / " + (int) maxHealth() + (enraged ? " <red>[분노]" : "")));
        double range = manager.barRange();
        Location c = boss.getLocation();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            boolean near = p.getWorld().equals(c.getWorld()) && p.getLocation().distanceSquared(c) <= range * range;
            if (near && viewers.add(p)) p.showBossBar(bar);
            else if (!near && viewers.remove(p)) p.hideBossBar(bar);
        }
        viewers.removeIf(p -> !p.isOnline());
    }
}
