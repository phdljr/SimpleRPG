package com.example.simplerpg.rpg;

import com.example.simplerpg.Keys;
import com.example.simplerpg.util.Msg;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 스킬 12종의 실제 효과 */
public final class SkillCaster {

    private final JavaPlugin plugin;
    private final PlayerService players;

    public SkillCaster(JavaPlugin plugin, PlayerService players) {
        this.plugin = plugin;
        this.players = players;
    }

    /** 직업·마나·쿨타임 검사 후 시전 */
    public void tryCast(Player player, Skill skill) {
        PlayerData d = players.get(player);
        if (d.rpgClass() != skill.rpgClass()) {
            Msg.actionBar(player, "<red>" + skill.rpgClass().displayName() + " 전용 스킬입니다.");
            return;
        }
        long now = System.currentTimeMillis();
        long left = d.cooldownLeft(skill, now);
        if (left > 0) {
            Msg.actionBar(player, "<red>" + skill.displayName() + " 쿨타임 " + String.format("%.1f", left / 1000.0) + "초");
            return;
        }
        if (d.mana() < skill.manaCost()) {
            Msg.actionBar(player, "<blue>마나가 부족합니다. (" + (int) d.mana() + "/" + skill.manaCost() + ")");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }
        double mult = Leveling.damageMultiplier(d.level());
        boolean used = switch (skill) {
            case POWER_STRIKE -> powerStrike(player, mult);
            case CHARGE -> charge(player, mult);
            case WHIRLWIND -> whirlwind(player, mult);
            case WAR_CRY -> warCry(player);
            case FIREBALL -> fireball(player, mult);
            case FROST_NOVA -> frostNova(player, mult);
            case LIGHTNING -> lightning(player, mult);
            case BLINK -> blink(player);
            case RAPID_SHOT -> rapidShot(player, mult);
            case MULTI_SHOT -> multiShot(player, mult);
            case EXPLOSIVE_ARROW -> explosiveArrow(player, mult);
            case BACKSTEP -> backstep(player);
        };
        if (!used) return;
        d.setMana(d.mana() - skill.manaCost());
        d.startCooldown(skill, now);
        player.setCooldown(SkillItems.create(skill), skill.cooldownSeconds() * 20);
    }

    // ───────────── 전사 ─────────────

    private boolean powerStrike(Player p, double mult) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().setY(0).normalize();
        int hits = 0;
        for (LivingEntity e : Targets.enemiesNear(p.getLocation(), 4.5)) {
            Vector to = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (to.lengthSquared() < 0.01 || to.normalize().dot(dir) > 0.5) {   // 약 120도 부채꼴
                Targets.hit(e, 12 * mult, p);
                e.setVelocity(dir.clone().multiply(1.2).setY(0.4));
                hits++;
            }
        }
        Location center = p.getLocation().add(dir.clone().multiply(2)).add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.SWEEP_ATTACK, center, 5, 1, 0.3, 1, 0);
        p.getWorld().spawnParticle(Particle.CRIT, center, 30, 1, 0.5, 1, 0.3);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1f, 0.7f);
        if (hits == 0) Msg.actionBar(p, "<gray>강타! (맞은 적 없음)");
        return true;
    }

    private boolean charge(Player p, double mult) {
        Vector dir = p.getLocation().getDirection().setY(0).normalize();
        p.setVelocity(dir.clone().multiply(1.8).setY(0.25));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.7f, 1.5f);
        Set<UUID> hit = new HashSet<>();
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline() || t++ > 10) { cancel(); return; }
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 4, 0.3, 0.1, 0.3, 0.01);
                for (LivingEntity e : Targets.enemiesNear(p.getLocation().add(0, 1, 0), 1.8)) {
                    if (hit.add(e.getUniqueId())) {
                        Targets.hit(e, 8 * mult, p);
                        e.setVelocity(dir.clone().multiply(0.8).setY(0.6));
                        p.getWorld().playSound(e.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return true;
    }

    private boolean whirlwind(Player p, double mult) {
        World w = p.getWorld();
        w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
        new BukkitRunnable() {
            int spin = 0;
            @Override public void run() {
                if (!p.isOnline() || spin >= 3) { cancel(); return; }
                Location c = p.getLocation().add(0, 1, 0);
                for (int i = 0; i < 16; i++) {
                    double a = Math.PI * 2 * i / 16 + spin;
                    w.spawnParticle(Particle.SWEEP_ATTACK, c.clone().add(Math.cos(a) * 3, 0, Math.sin(a) * 3), 1, 0, 0, 0, 0);
                }
                for (LivingEntity e : Targets.enemiesNear(c, 4)) {
                    Targets.hit(e, 5 * mult, p);
                    Vector out = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                    if (out.lengthSquared() > 0.01) e.setVelocity(out.normalize().multiply(0.5).setY(0.2));
                }
                w.playSound(c, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1f + spin * 0.2f);
                spin++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
        return true;
    }

    private boolean warCry(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 160, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 1));
        int taunted = 0;
        for (LivingEntity e : Targets.enemiesNear(p.getLocation(), 12)) {
            if (e instanceof Mob mob) {
                mob.setTarget(p);
                taunted++;
            }
            e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 0));
        }
        p.getWorld().playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 1.5f, 1.2f);
        p.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, p.getLocation().add(0, 1, 0), 20, 1.5, 1, 1.5, 0);
        Msg.actionBar(p, "<red>전투의 함성! <gray>적 " + taunted + "마리의 시선을 끌었습니다.");
        return true;
    }

    // ───────────── 마법사 ─────────────

    private boolean fireball(Player p, double mult) {
        World w = p.getWorld();
        Location start = p.getEyeLocation();
        Vector dir = start.getDirection().normalize();
        w.playSound(start, Sound.ENTITY_BLAZE_SHOOT, 1f, 1f);
        new BukkitRunnable() {
            final Location pos = start.clone();
            int step = 0;
            @Override public void run() {
                for (int i = 0; i < 3; i++) {   // 틱당 1.5블록
                    pos.add(dir.clone().multiply(0.5));
                    w.spawnParticle(Particle.FLAME, pos, 3, 0.08, 0.08, 0.08, 0.01);
                    w.spawnParticle(Particle.SMOKE, pos, 1, 0, 0, 0, 0);
                    boolean blocked = pos.getBlock().isSolid();
                    LivingEntity target = Targets.enemiesNear(pos, 1.2).stream().findFirst().orElse(null);
                    if (blocked || target != null || ++step > 60) {
                        explode(pos);
                        cancel();
                        return;
                    }
                }
            }
            private void explode(Location at) {
                w.spawnParticle(Particle.EXPLOSION, at, 1);
                w.spawnParticle(Particle.FLAME, at, 40, 0.8, 0.8, 0.8, 0.05);
                w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.4f);
                for (LivingEntity e : Targets.enemiesNear(at, 2.5)) {
                    Targets.hit(e, 9 * mult, p);
                    e.setFireTicks(80);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    private boolean frostNova(Player p, double mult) {
        World w = p.getWorld();
        Location c = p.getLocation().add(0, 0.2, 0);
        for (double r = 1; r <= 5; r += 1) {
            for (int i = 0; i < r * 10; i++) {
                double a = Math.PI * 2 * i / (r * 10);
                w.spawnParticle(Particle.SNOWFLAKE, c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0, 0.1, 0, 0);
            }
        }
        w.playSound(c, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        w.playSound(c, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1f);
        for (LivingEntity e : Targets.enemiesNear(c, 5)) {
            Targets.hit(e, 6 * mult, p);
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
            e.setFreezeTicks(Math.max(e.getFreezeTicks(), 140));
        }
        return true;
    }

    private boolean lightning(Player p, double mult) {
        RayTraceResult ray = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30,
                FluidCollisionMode.NEVER, true, 0.5, e -> Targets.isEnemy(e));
        Location at;
        if (ray == null) {
            at = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(30));
        } else {
            at = ray.getHitPosition().toLocation(p.getWorld());
        }
        p.getWorld().strikeLightningEffect(at);   // 화재·피해 없는 연출용 번개
        for (LivingEntity e : Targets.enemiesNear(at, 3)) {
            Targets.hit(e, 14 * mult, p);
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 5));
        }
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 60, 1.2, 1, 1.2, 0.2);
        return true;
    }

    private boolean blink(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        RayTraceResult ray = p.getWorld().rayTraceBlocks(eye, dir, 10, FluidCollisionMode.NEVER, true);
        double dist = ray == null ? 10 : Math.max(0, ray.getHitPosition().distance(eye.toVector()) - 1);
        Location dest = null;
        for (double d = dist; d >= 1; d -= 0.5) {
            Location feet = p.getLocation().add(dir.clone().multiply(d));
            if (isSafe(feet)) { dest = feet; break; }
        }
        if (dest == null) {
            Msg.actionBar(p, "<red>순간이동할 공간이 없습니다.");
            return false;
        }
        p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.5);
        dest.setYaw(p.getLocation().getYaw());
        dest.setPitch(p.getLocation().getPitch());
        p.teleport(dest);
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, dest.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.1);
        p.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        return true;
    }

    private boolean isSafe(Location feet) {
        Block b = feet.getBlock();
        return b.isPassable() && b.getRelative(0, 1, 0).isPassable() && !b.isLiquid();
    }

    // ───────────── 궁수 ─────────────

    private Arrow shoot(Player p, Vector velocity, double damage) {
        Arrow arrow = p.launchProjectile(Arrow.class, velocity);
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setCritical(true);
        arrow.getPersistentDataContainer().set(Keys.SKILL_ARROW, PersistentDataType.DOUBLE, damage);
        return arrow;
    }

    private boolean rapidShot(Player p, double mult) {
        new BukkitRunnable() {
            int n = 0;
            @Override public void run() {
                if (!p.isOnline() || n++ >= 6) { cancel(); return; }
                shoot(p, p.getEyeLocation().getDirection().multiply(3.0), 5 * mult);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.4f);
            }
        }.runTaskTimer(plugin, 0L, 3L);
        return true;
    }

    private boolean multiShot(Player p, double mult) {
        Vector base = p.getEyeLocation().getDirection().normalize();
        for (int i = -3; i <= 3; i++) {
            Vector v = base.clone().rotateAroundY(Math.toRadians(i * 8)).multiply(2.6);
            shoot(p, v, 6 * mult);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_CROSSBOW_SHOOT, 1f, 0.9f);
        return true;
    }

    private boolean explosiveArrow(Player p, double mult) {
        Arrow arrow = shoot(p, p.getEyeLocation().getDirection().multiply(2.8), 8 * mult);
        arrow.getPersistentDataContainer().set(Keys.EXPLOSIVE, PersistentDataType.DOUBLE, 10 * mult);
        arrow.setColor(Color.RED);
        arrow.setGlowing(true);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1.6f);
        return true;
    }

    private boolean backstep(Player p) {
        Vector back = p.getLocation().getDirection().setY(0).normalize().multiply(-1.6).setY(0.55);
        p.setVelocity(back);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 1));
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 15, 0.4, 0.1, 0.4, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 1.2f);
        return true;
    }

    /** 폭발 화살 착탄 처리 (리스너에서 호출) */
    public void detonate(Arrow arrow, Player shooter) {
        Double dmg = arrow.getPersistentDataContainer().get(Keys.EXPLOSIVE, PersistentDataType.DOUBLE);
        if (dmg == null) return;
        Location at = arrow.getLocation();
        World w = at.getWorld();
        w.spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1f);
        for (LivingEntity e : Targets.enemiesNear(at, 3.5)) {
            Targets.hit(e, dmg, shooter);
            Vector out = e.getLocation().toVector().subtract(at.toVector());
            if (out.lengthSquared() > 0.01) e.setVelocity(out.normalize().multiply(0.8).setY(0.5));
        }
        arrow.remove();
    }
}
