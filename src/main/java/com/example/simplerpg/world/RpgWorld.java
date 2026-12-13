package com.example.simplerpg.world;

import com.example.simplerpg.mob.BossController;
import com.example.simplerpg.mob.BossManager;
import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.util.Msg;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * RPG 월드: 시작의 마을 + 보스 투기장 3곳.
 * 처음 켜질 때 월드 스폰 지점에 마을을, 정해진 방향·거리에 투기장을 짓고 world.yml 에 기록한다.
 */
public final class RpgWorld {

    private final JavaPlugin plugin;
    private final BossManager bosses;
    private final File file;

    private World world;
    private boolean built;
    private int townX, townY, townZ;
    private final Map<BossType, int[]> arenas = new EnumMap<>(BossType.class);   // x, y, z (바닥)
    private final Map<BossType, BossController> active = new EnumMap<>(BossType.class);
    private final Map<BossType, Long> cooldownUntil = new EnumMap<>(BossType.class);
    private final Map<UUID, Integer> lastZone = new HashMap<>();
    private BukkitTask zoneTask;

    public RpgWorld(JavaPlugin plugin, BossManager bosses) {
        this.plugin = plugin;
        this.bosses = bosses;
        this.file = new File(plugin.getDataFolder(), "world.yml");
    }

    // ───────────── 시작 ─────────────

    public void init() {
        String name = plugin.getConfig().getString("world", "");
        world = name.isBlank() ? Bukkit.getWorlds().getFirst() : Bukkit.getWorld(name);
        if (world == null) {
            plugin.getLogger().warning("config.yml 의 world '" + name + "' 를 찾을 수 없어 기본 월드를 사용합니다.");
            world = Bukkit.getWorlds().getFirst();
        }
        applyGameRules();
        load();
        bosses.setDeathListener(this::onBossDeath);
        zoneTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::zoneTick, 40L, 20L);
        if (!built) {
            plugin.getLogger().info("RPG 월드를 처음 구성합니다: 시작의 마을과 보스 투기장 3곳을 짓습니다...");
            build(null, false);
        }
    }

    public void shutdown() {
        if (zoneTask != null) zoneTask.cancel();
    }

    private void applyGameRules() {
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);    // 잠 못 잔 플레이어를 괴롭히는 팬텀 끔
        world.setGameRule(GameRules.SPAWN_PATROLS, false);     // 약탈자 순찰대 끔
        world.setGameRule(GameRules.RAIDS, false);
        world.setGameRule(GameRules.PVP, false);
        world.setGameRule(GameRules.RESPAWN_RADIUS, 0);        // 마을 광장에서 정확히 부활
        world.setGameRule(GameRules.MOB_GRIEFING, plugin.getConfig().getBoolean("mob-griefing", false));
    }

    // ───────────── 건설 ─────────────

    /**
     * 마을·투기장 건설. rebuild 이면 기존 위치에 다시 짓는다.
     * 청크를 비동기로 불러온 뒤 메인 스레드에서 블록을 놓는다.
     */
    public void build(CommandSender notify, boolean rebuild) {
        if (!rebuild || !built) {
            Location spawn = world.getSpawnLocation();
            townX = spawn.getBlockX();
            townZ = spawn.getBlockZ();
        }
        int r = WorldLayout.TOWN_RADIUS + 3;
        loadArea(townX, townZ, r).thenRun(() -> runSync(() -> {
            if (!rebuild || !built) townY = Builder.medianGroundY(world, townX, townZ, WorldLayout.TOWN_RADIUS);
            Structures.buildTown(world, townX, townY, townZ);
            Structures.spawnStatues(world, townX, townY, townZ);
            world.setSpawnLocation(new Location(world, townX + 0.5, townY + 1, townZ + 6.5, 180f, 0f));
            report(notify, "<green>시작의 마을 완성 <gray>(" + townX + ", " + townY + ", " + townZ + ")");
            buildArenas(new ArrayList<>(List.of(BossType.values())), notify, rebuild);
        }));
    }

    /** 투기장을 하나씩 차례로 (서버 부하 분산) */
    private void buildArenas(List<BossType> todo, CommandSender notify, boolean rebuild) {
        if (todo.isEmpty()) {
            built = true;
            save();
            report(notify, "<gold>RPG 월드 구성 완료! <gray>/rpg map 으로 위치를 확인하세요.");
            return;
        }
        BossType type = todo.removeFirst();
        int[] off = WorldLayout.arenaOffset(type);
        int[] known = arenas.get(type);
        int ax = rebuild && known != null ? known[0] : townX + off[0];
        int az = rebuild && known != null ? known[2] : townZ + off[1];
        loadArea(ax, az, WorldLayout.ARENA_RADIUS + 3).thenRun(() -> runSync(() -> {
            int ay = rebuild && known != null ? known[1]
                    : Builder.medianGroundY(world, ax, az, WorldLayout.ARENA_RADIUS);
            Structures.buildArena(world, type, ax, ay, az);
            arenas.put(type, new int[]{ax, ay, az});
            report(notify, type.color() + type.displayName() + " <white>투기장 완성 <gray>(" + ax + ", " + ay + ", " + az + ")");
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> buildArenas(todo, notify, rebuild), 20L);
        }));
    }

    private CompletableFuture<Void> loadArea(int x, int z, int radius) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (int cx = (x - radius) >> 4; cx <= (x + radius) >> 4; cx++) {
            for (int cz = (z - radius) >> 4; cz <= (z + radius) >> 4; cz++) {
                futures.add(world.getChunkAtAsync(cx, cz));
            }
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    private void runSync(Runnable r) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                r.run();
            } catch (RuntimeException e) {
                plugin.getLogger().severe("RPG 월드 건설 중 오류: " + e);
                e.printStackTrace();
            }
        });
    }

    private void report(CommandSender notify, String text) {
        plugin.getLogger().info(PlainTextComponentSerializer.plainText().serialize(Msg.mm(text)));
        if (notify instanceof Player) Msg.send(notify, text);
    }

    // ───────────── 저장 ─────────────

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        if (!world.getName().equals(yml.getString("world"))) return;   // 다른 월드용 기록이면 새로 짓기
        built = yml.getBoolean("built");
        townX = yml.getInt("town.x");
        townY = yml.getInt("town.y");
        townZ = yml.getInt("town.z");
        for (BossType t : BossType.values()) {
            String p = "arenas." + t.id();
            if (yml.contains(p)) arenas.put(t, new int[]{yml.getInt(p + ".x"), yml.getInt(p + ".y"), yml.getInt(p + ".z")});
        }
        if (arenas.size() < BossType.values().length) built = false;
    }

    private void save() {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("world", world.getName());
        yml.set("built", built);
        yml.set("town.x", townX);
        yml.set("town.y", townY);
        yml.set("town.z", townZ);
        for (Map.Entry<BossType, int[]> e : arenas.entrySet()) {
            String p = "arenas." + e.getKey().id();
            yml.set(p + ".x", e.getValue()[0]);
            yml.set(p + ".y", e.getValue()[1]);
            yml.set(p + ".z", e.getValue()[2]);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("world.yml 저장 실패: " + ex.getMessage());
        }
    }

    // ───────────── 위치 판정 ─────────────

    public boolean isReady() { return built; }
    public World world() { return world; }

    public boolean isRpgWorld(World w) {
        return w != null && w.equals(world);
    }

    /** 마을 중심까지의 수평 거리. 다른 월드면 무한대 */
    public double distanceFromTown(Location loc) {
        if (!built || !isRpgWorld(loc.getWorld())) return Double.POSITIVE_INFINITY;
        double dx = loc.getX() - (townX + 0.5), dz = loc.getZ() - (townZ + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 지역 번호. RPG 월드가 아니거나 아직 안 지어졌으면 -1 */
    public int zoneAt(Location loc) {
        if (!built || !isRpgWorld(loc.getWorld())) return -1;
        return WorldLayout.zone(distanceFromTown(loc));
    }

    /** 일반 플레이어가 블록을 부수거나 놓을 수 없는 곳 (마을·투기장) */
    public boolean isProtected(Location loc) {
        if (!built || !isRpgWorld(loc.getWorld())) return false;
        int pr = WorldLayout.TOWN_PROTECT_RADIUS;
        if (Math.abs(loc.getBlockX() - townX) <= pr && Math.abs(loc.getBlockZ() - townZ) <= pr) return true;
        return arenaAt(loc, WorldLayout.ARENA_RADIUS + 3) != null;
    }

    /** 위치가 속한 투기장 */
    public BossType arenaAt(Location loc, double radius) {
        if (!built || !isRpgWorld(loc.getWorld())) return null;
        for (Map.Entry<BossType, int[]> e : arenas.entrySet()) {
            int[] a = e.getValue();
            double dx = loc.getX() - (a[0] + 0.5), dz = loc.getZ() - (a[2] + 0.5);
            if (dx * dx + dz * dz <= radius * radius) return e.getKey();
        }
        return null;
    }

    /** 이 블록이 투기장 제단(신호기)이면 해당 보스 */
    public BossType altarAt(Block block) {
        if (!built || !isRpgWorld(block.getWorld())) return null;
        for (Map.Entry<BossType, int[]> e : arenas.entrySet()) {
            int[] a = e.getValue();
            if (block.getX() == a[0] && block.getY() == a[1] + 1 && block.getZ() == a[2]) return e.getKey();
        }
        return null;
    }

    public Location townSpawn() {
        return world.getSpawnLocation();
    }

    public Location arenaEntrance(BossType type) {
        int[] a = arenas.get(type);
        if (a == null) return null;
        return new Location(world, a[0] + 0.5, a[1] + 1, a[2] + WorldLayout.ARENA_RADIUS - 1.5, 180f, 0f);
    }

    public int[] town() { return new int[]{townX, townY, townZ}; }
    public int[] arena(BossType type) { return arenas.get(type); }

    // ───────────── 보스 소환 (제단) ─────────────

    public void summonAtAltar(BossType type, Player by) {
        BossController c = active.get(type);
        if (c != null && c.entity().isValid()) {
            Msg.send(by, type.color() + type.displayName() + " <white>이(가) 이미 투기장에 있습니다!");
            return;
        }
        long left = cooldownUntil.getOrDefault(type, 0L) - System.currentTimeMillis();
        if (left > 0) {
            Msg.send(by, "<gray>제단의 힘이 회복 중입니다. <white>" + (left / 1000 + 1) + "초 <gray>후에 다시 시도하세요.");
            return;
        }
        int[] a = arenas.get(type);
        Location spawn = Structures.bossSpawn(world, a[0], a[1], a[2]);
        BossController controller = bosses.spawn(type, spawn);
        controller.setHome(new Location(world, a[0] + 0.5, a[1] + 1, a[2] + 0.5), spawn, WorldLayout.ARENA_LEASH);
        active.put(type, controller);
        Msg.broadcast("<white>" + by.getName() + " <gray>님이 " + type.color() + type.displayName() + " <gray>에게 도전합니다!");
    }

    private void onBossDeath(BossController c) {
        if (active.get(c.type()) == c) {
            active.remove(c.type());
            long seconds = plugin.getConfig().getLong("boss-cooldown-seconds", 180);
            cooldownUntil.put(c.type(), System.currentTimeMillis() + seconds * 1000);
        }
    }

    // ───────────── 지역 안내 ─────────────

    private void zoneTick() {
        if (!built) return;
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            int zone = zoneAt(p.getLocation());
            BossType arena = arenaAt(p.getLocation(), WorldLayout.ARENA_RADIUS + 1);
            int key = arena != null ? 10 + arena.ordinal() : zone;
            Integer prev = lastZone.put(p.getUniqueId(), key);
            if (prev == null || prev == key || zone < 0) continue;
            if (arena != null) {
                Msg.title(p, arena.color() + "<bold>" + arena.displayName() + "의 투기장", "<gray>권장 Lv." + arena.level() + " · 신호기를 우클릭하여 소환");
            } else {
                Msg.title(p, "", WorldLayout.zoneName(zone));
            }
        }
        lastZone.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }
}
