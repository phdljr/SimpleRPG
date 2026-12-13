package com.example.simplerpg.command;

import com.example.simplerpg.mob.BossManager;
import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.mob.MobFactory;
import com.example.simplerpg.mob.MonsterType;
import com.example.simplerpg.rpg.Leveling;
import com.example.simplerpg.rpg.PlayerData;
import com.example.simplerpg.rpg.PlayerService;
import com.example.simplerpg.rpg.RpgClass;
import com.example.simplerpg.rpg.Skill;
import com.example.simplerpg.ui.ClassMenu;
import com.example.simplerpg.util.Msg;
import com.example.simplerpg.world.RpgWorld;
import com.example.simplerpg.world.WorldLayout;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * /rpg                 도움말
 * /rpg class [직업]     직업 선택 창 / 바로 선택
 * /rpg info            내 정보
 * /rpg skills          스킬 아이템 다시 받기
 * /rpg mobs            몬스터·보스 도감
 * --- 관리자 ---
 * /rpg spawn <몬스터> [수]
 * /rpg boss <보스>
 * /rpg killall
 * /rpg setlevel <플레이어> <레벨>
 */
public final class RpgCommand implements BasicCommand {

    private static final String ADMIN = "simplerpg.admin";

    private final PlayerService players;
    private final ClassMenu classMenu;
    private final BossManager bosses;
    private final RpgWorld rpgWorld;

    public RpgCommand(PlayerService players, ClassMenu classMenu, BossManager bosses, RpgWorld rpgWorld) {
        this.rpgWorld = rpgWorld;
        this.players = players;
        this.classMenu = classMenu;
        this.bosses = bosses;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getExecutor() instanceof Player p ? p : source.getSender();
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "class", "직업" -> classCmd(sender, args);
            case "info", "정보" -> info(sender);
            case "skills", "스킬" -> skills(sender);
            case "mobs", "도감" -> mobs(sender);
            case "spawn" -> spawn(sender, args);
            case "boss" -> boss(sender, args);
            case "killall" -> killall(sender);
            case "setlevel" -> setLevel(sender, args);
            case "town", "마을" -> town(sender);
            case "map", "지도" -> map(sender);
            case "tp" -> tp(sender, args);
            case "rebuild" -> rebuild(sender);
            default -> help(sender);
        }
    }

    private void help(CommandSender s) {
        Msg.send(s, "<gold><bold>SimpleRPG 명령어");
        s.sendMessage(Msg.mm(" <yellow>/rpg class [warrior|mage|archer]</yellow> <gray>- 직업 선택"));
        s.sendMessage(Msg.mm(" <yellow>/rpg info</yellow> <gray>- 내 직업·레벨·스킬"));
        s.sendMessage(Msg.mm(" <yellow>/rpg skills</yellow> <gray>- 스킬 아이템 다시 받기"));
        s.sendMessage(Msg.mm(" <yellow>/rpg mobs</yellow> <gray>- 몬스터·보스 도감"));
        s.sendMessage(Msg.mm(" <yellow>/rpg map</yellow> <gray>- 마을·투기장 위치와 현재 지역"));
        s.sendMessage(Msg.mm(" <yellow>/rpg town</yellow> <gray>- 시작의 마을로 귀환 (5초)"));
        if (s.hasPermission(ADMIN)) {
            s.sendMessage(Msg.mm(" <red>/rpg spawn <몬스터> [수]</red> <gray>- 몬스터 소환"));
            s.sendMessage(Msg.mm(" <red>/rpg boss <보스></red> <gray>- 보스 소환"));
            s.sendMessage(Msg.mm(" <red>/rpg killall</red> <gray>- 모든 보스 제거"));
            s.sendMessage(Msg.mm(" <red>/rpg tp <투기장></red> <gray>- 투기장으로 이동"));
            s.sendMessage(Msg.mm(" <red>/rpg rebuild</red> <gray>- 마을·투기장 다시 짓기"));
            s.sendMessage(Msg.mm(" <red>/rpg setlevel <플레이어> <레벨></red> <gray>- 레벨 설정"));
        }
    }

    private Player requirePlayer(CommandSender s) {
        if (s instanceof Player p) return p;
        Msg.send(s, "<red>플레이어만 사용할 수 있습니다.");
        return null;
    }

    private boolean requireAdmin(CommandSender s) {
        if (s.hasPermission(ADMIN)) return true;
        Msg.send(s, "<red>권한이 없습니다.");
        return false;
    }

    private void classCmd(CommandSender s, String[] args) {
        Player p = requirePlayer(s);
        if (p == null) return;
        if (args.length < 2) {
            classMenu.open(p);
            return;
        }
        RpgClass c = RpgClass.parse(args[1]);
        if (c == null) {
            Msg.send(p, "<red>알 수 없는 직업입니다. <gray>(warrior, mage, archer)");
            return;
        }
        if (players.get(p).rpgClass() == c) {
            Msg.send(p, "이미 " + c.colored() + " <white>입니다.");
            return;
        }
        players.chooseClass(p, c);
    }

    private void info(CommandSender s) {
        Player p = requirePlayer(s);
        if (p == null) return;
        PlayerData d = players.get(p);
        if (d.rpgClass() == null) {
            Msg.send(p, "아직 직업이 없습니다. <yellow>/rpg class");
            return;
        }
        String xp = d.level() >= players.maxLevel() ? "MAX" : d.xp() + " / " + Leveling.xpToNext(d.level());
        Msg.send(p, d.rpgClass().colored() + " <gray>Lv.<white>" + d.level() + " <gray>| XP <yellow>" + xp
                + " <gray>| 스킬 피해 <white>x" + String.format("%.2f", Leveling.damageMultiplier(d.level())));
        long now = System.currentTimeMillis();
        for (Skill sk : Skill.of(d.rpgClass())) {
            long left = d.cooldownLeft(sk, now);
            p.sendMessage(Msg.mm(" <yellow>" + sk.slot() + ". " + sk.displayName()
                    + " <blue>MP " + sk.manaCost() + " <gray>쿨 " + sk.cooldownSeconds() + "초"
                    + (left > 0 ? " <red>(" + (left / 1000 + 1) + "초 남음)" : " <green>(사용 가능)")));
        }
    }

    private void skills(CommandSender s) {
        Player p = requirePlayer(s);
        if (p == null) return;
        if (players.get(p).rpgClass() == null) {
            Msg.send(p, "아직 직업이 없습니다. <yellow>/rpg class");
            return;
        }
        players.giveSkillItems(p);
        Msg.send(p, "스킬 아이템을 핫바 2~5번 칸에 다시 지급했습니다.");
    }

    private void mobs(CommandSender s) {
        Msg.send(s, "<gold><bold>몬스터 도감");
        for (MonsterType t : MonsterType.values()) {
            s.sendMessage(Msg.mm(" <gray>[Lv." + t.level() + "] " + t.color() + t.displayName()
                    + " <dark_gray>(" + t.id() + ") <red>❤" + (int) t.health() + " <yellow>" + t.xp() + "XP <gray>- " + t.description()));
        }
        s.sendMessage(Msg.mm("<gold><bold>보스"));
        for (BossType t : BossType.values()) {
            s.sendMessage(Msg.mm(" <dark_red>☠ <gray>[Lv." + t.level() + "] " + t.color() + t.displayName()
                    + " <dark_gray>(" + t.id() + ") <red>❤" + (int) t.health() + " <yellow>" + t.xp() + "XP"));
            s.sendMessage(Msg.mm("    <gray>" + t.description()));
        }
    }

    private Location spawnPoint(Player p) {
        Location eye = p.getEyeLocation();
        var block = p.getTargetBlockExact(12);
        if (block != null) return block.getLocation().add(0.5, 1, 0.5);
        return eye.add(eye.getDirection().setY(0).normalize().multiply(4));
    }

    private void spawn(CommandSender s, String[] args) {
        if (!requireAdmin(s)) return;
        Player p = requirePlayer(s);
        if (p == null) return;
        MonsterType t = args.length >= 2 ? MonsterType.parse(args[1]) : null;
        if (t == null) {
            Msg.send(p, "<red>사용법: /rpg spawn <" + String.join("|", ids(MonsterType.values())) + "> [수]");
            return;
        }
        int n = 1;
        if (args.length >= 3) {
            try { n = Math.max(1, Math.min(20, Integer.parseInt(args[2]))); } catch (NumberFormatException ignored) { }
        }
        Location at = spawnPoint(p);
        for (int i = 0; i < n; i++) MobFactory.spawnMonster(t, at);
        Msg.send(p, t.color() + t.displayName() + " <white>" + n + "마리를 소환했습니다.");
    }

    private void boss(CommandSender s, String[] args) {
        if (!requireAdmin(s)) return;
        Player p = requirePlayer(s);
        if (p == null) return;
        BossType t = args.length >= 2 ? BossType.parse(args[1]) : null;
        if (t == null) {
            Msg.send(p, "<red>사용법: /rpg boss <" + String.join("|", ids(BossType.values())) + ">");
            return;
        }
        bosses.spawn(t, spawnPoint(p));
    }

    private void killall(CommandSender s) {
        if (!requireAdmin(s)) return;
        int n = bosses.removeAll();
        Msg.send(s, "보스 " + n + "마리를 제거했습니다.");
    }

    private void setLevel(CommandSender s, String[] args) {
        if (!requireAdmin(s)) return;
        if (args.length < 3) {
            Msg.send(s, "<red>사용법: /rpg setlevel <플레이어> <레벨>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Msg.send(s, "<red>접속 중인 플레이어가 아닙니다.");
            return;
        }
        int level;
        try { level = Integer.parseInt(args[2]); } catch (NumberFormatException e) {
            Msg.send(s, "<red>레벨은 숫자여야 합니다.");
            return;
        }
        players.setLevel(target, level);
        Msg.send(s, target.getName() + " 의 레벨을 " + players.get(target).level() + "(으)로 설정했습니다.");
    }

    // ───────────── 월드 ─────────────

    private boolean requireWorld(CommandSender s) {
        if (rpgWorld.isReady()) return true;
        Msg.send(s, "<red>RPG 월드를 아직 짓는 중입니다. 잠시 후 다시 시도하세요.");
        return false;
    }

    /** 5초 동안 움직이지 않으면 마을로 귀환 */
    private void town(CommandSender s) {
        Player p = requirePlayer(s);
        if (p == null || !requireWorld(s)) return;
        Location start = p.getLocation();
        Msg.send(p, "<aqua>5초 후 시작의 마을로 귀환합니다. <gray>(움직이면 취소)");
        org.bukkit.plugin.Plugin plugin = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(RpgCommand.class);
        new org.bukkit.scheduler.BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!p.isOnline()) { cancel(); return; }
                if (!p.getWorld().equals(start.getWorld()) || p.getLocation().distanceSquared(start) > 1.0) {
                    Msg.actionBar(p, "<red>귀환이 취소되었습니다.");
                    cancel();
                    return;
                }
                if (++t >= 10) {
                    p.teleport(rpgWorld.townSpawn());
                    p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                    cancel();
                    return;
                }
                p.getWorld().spawnParticle(org.bukkit.Particle.PORTAL, p.getLocation().add(0, 1, 0), 20, 0.4, 0.8, 0.4, 0.3);
                Msg.actionBar(p, "<aqua>귀환 중... " + (10 - t + 1) / 2 + "초");
            }
        }.runTaskTimer(plugin, 10L, 10L);
    }

    private void map(CommandSender s) {
        if (!requireWorld(s)) return;
        int[] t = rpgWorld.town();
        Msg.send(s, "<gold><bold>RPG 월드 지도");
        s.sendMessage(Msg.mm(" <green>시작의 마을 <white>(" + t[0] + ", " + t[1] + ", " + t[2] + ") <gray>- 반경 "
                + WorldLayout.SAFE_RADIUS + "블록 안전지대"));
        for (BossType b : BossType.values()) {
            int[] a = rpgWorld.arena(b);
            if (a == null) continue;
            s.sendMessage(Msg.mm(" <dark_red>☠ " + b.color() + b.displayName() + " <white>(" + a[0] + ", " + a[1] + ", " + a[2]
                    + ") <gray>" + WorldLayout.direction(b) + ", 권장 Lv." + b.level()));
        }
        s.sendMessage(Msg.mm(" <gray>지역: " + WorldLayout.zoneName(1) + " <gray>~" + WorldLayout.ZONE_1_END + "블록, "
                + WorldLayout.zoneName(2) + " <gray>~" + WorldLayout.ZONE_2_END + "블록, " + WorldLayout.zoneName(3)));
        if (s instanceof Player p) {
            int zone = rpgWorld.zoneAt(p.getLocation());
            if (zone >= 0) {
                s.sendMessage(Msg.mm(" <white>현재 위치: " + WorldLayout.zoneName(zone)
                        + " <gray>(마을에서 " + (int) rpgWorld.distanceFromTown(p.getLocation()) + "블록)"));
            }
        }
        s.sendMessage(Msg.mm(" <dark_gray>투기장은 멀리서도 보이는 색색의 빛기둥을 따라가세요."));
    }

    private void tp(CommandSender s, String[] args) {
        if (!requireAdmin(s)) return;
        Player p = requirePlayer(s);
        if (p == null || !requireWorld(s)) return;
        BossType t = args.length >= 2 ? BossType.parse(args[1]) : null;
        if (t == null) {
            Msg.send(p, "<red>사용법: /rpg tp <" + String.join("|", ids(BossType.values())) + ">");
            return;
        }
        p.teleport(rpgWorld.arenaEntrance(t));
        Msg.send(p, t.color() + t.displayName() + " <white>투기장으로 이동했습니다.");
    }

    private void rebuild(CommandSender s) {
        if (!requireAdmin(s)) return;
        Msg.send(s, "마을과 투기장을 다시 짓습니다... <gray>(기존 위치 유지)");
        rpgWorld.build(s, true);
    }

    private static List<String> ids(MonsterType[] v) { return Arrays.stream(v).map(MonsterType::id).toList(); }
    private static List<String> ids(BossType[] v) { return Arrays.stream(v).map(BossType::id).toList(); }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        boolean admin = source.getSender().hasPermission(ADMIN);
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            Stream<String> subs = admin
                    ? Stream.of("class", "info", "skills", "mobs", "map", "town", "spawn", "boss", "killall", "setlevel", "tp", "rebuild")
                    : Stream.of("class", "info", "skills", "mobs", "map", "town");
            return subs.filter(x -> x.startsWith(prefix)).toList();
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> options = switch (args[0].toLowerCase(Locale.ROOT)) {
            case "class" -> args.length == 2 ? List.of("warrior", "mage", "archer") : List.of();
            case "spawn" -> admin && args.length == 2 ? ids(MonsterType.values()) : List.of();
            case "boss", "tp" -> admin && args.length == 2 ? ids(BossType.values()) : List.of();
            case "setlevel" -> admin && args.length == 2
                    ? Bukkit.getOnlinePlayers().stream().map(Player::getName).toList() : List.of();
            default -> List.of();
        };
        return options.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
