package com.example.simplerpg.rpg;

import com.example.simplerpg.Keys;
import com.example.simplerpg.util.Msg;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 플레이어 데이터 저장/불러오기, 직업 적용, 마나 회복, 화면 표시 */
public final class PlayerService {

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerData> data = new HashMap<>();
    private BukkitTask ticker;

    public PlayerService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    // ───────────── 설정값 ─────────────

    public int maxLevel() { return plugin.getConfig().getInt("max-level", 30); }
    public double maxMana() { return plugin.getConfig().getDouble("mana.max", 100); }
    private double regenPerSecond() { return plugin.getConfig().getDouble("mana.regen-per-second", 5); }

    // ───────────── 데이터 ─────────────

    public PlayerData get(Player player) {
        return data.computeIfAbsent(player.getUniqueId(), id -> new PlayerData());
    }

    public void load(Player player) {
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        String path = player.getUniqueId().toString();
        PlayerData d = new PlayerData();
        d.setRpgClass(RpgClass.parse(yml.getString(path + ".class")));
        d.setLevel(yml.getInt(path + ".level", 1));
        d.setXp(yml.getInt(path + ".xp", 0));
        d.setMana(maxMana());
        data.put(player.getUniqueId(), d);
        applyStats(player);
    }

    public void unload(Player player) {
        saveAll();
        data.remove(player.getUniqueId());
    }

    public void saveAll() {
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        for (Map.Entry<UUID, PlayerData> e : data.entrySet()) {
            String path = e.getKey().toString();
            PlayerData d = e.getValue();
            yml.set(path + ".class", d.rpgClass() == null ? null : d.rpgClass().name());
            yml.set(path + ".level", d.level());
            yml.set(path + ".xp", d.xp());
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("players.yml 저장 실패: " + ex.getMessage());
        }
    }

    // ───────────── 직업 ─────────────

    /** 직업 선택(변경). 레벨은 유지하고 장비·스킬을 새로 지급 */
    public void chooseClass(Player player, RpgClass rpgClass) {
        PlayerData d = get(player);
        d.setRpgClass(rpgClass);
        d.setMana(maxMana());
        d.clearCooldowns();
        removeClassItems(player);
        giveKit(player, rpgClass);
        giveSkillItems(player);
        applyStats(player);
        player.setHealth(maxHealth(player));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
        Msg.title(player, rpgClass.colored(), "<gray>직업을 선택했습니다");
        Msg.send(player, rpgClass.colored() + " <white>(으)로 전직했습니다. 핫바 2~5번 칸의 스킬 아이템을 들고 <yellow>우클릭</yellow>하세요.");
        saveAll();
    }

    /** 직업·레벨에 맞게 최대 체력 수정자 적용 */
    public void applyStats(Player player) {
        PlayerData d = get(player);
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        if (attr == null) return;
        attr.removeModifier(Keys.HEALTH_MOD);
        if (d.rpgClass() == null) return;
        double extra = d.rpgClass().baseHealth() - 20 + Leveling.bonusHealth(d.level());
        if (extra != 0) {
            attr.addTransientModifier(new AttributeModifier(Keys.HEALTH_MOD, extra, AttributeModifier.Operation.ADD_NUMBER));
        }
        if (player.getHealth() > attr.getValue()) player.setHealth(attr.getValue());
    }

    private double maxHealth(Player player) {
        AttributeInstance attr = player.getAttribute(Attribute.MAX_HEALTH);
        return attr == null ? 20 : attr.getValue();
    }

    private void giveKit(Player player, RpgClass rpgClass) {
        PlayerInventory inv = player.getInventory();
        List<ItemStack> kit = new ArrayList<>();
        switch (rpgClass) {
            case WARRIOR -> {
                kit.add(gear(Material.IRON_SWORD, "<red>전사의 장검", Enchantment.SHARPNESS, 1));
                inv.setChestplate(gear(Material.IRON_CHESTPLATE, "<red>전사의 갑옷", null, 0));
                inv.setHelmet(gear(Material.IRON_HELMET, "<red>전사의 투구", null, 0));
            }
            case MAGE -> {
                kit.add(gear(Material.BLAZE_ROD, "<aqua>마법사의 지팡이", Enchantment.KNOCKBACK, 1));
                inv.setChestplate(gear(Material.LEATHER_CHESTPLATE, "<aqua>마법사의 로브", Enchantment.PROTECTION, 2));
            }
            case ARCHER -> {
                kit.add(gear(Material.BOW, "<green>궁수의 장궁", Enchantment.INFINITY, 1));
                kit.add(gear(Material.ARROW, "<green>화살", null, 0));
                inv.setChestplate(gear(Material.CHAINMAIL_CHESTPLATE, "<green>궁수의 경갑", null, 0));
                inv.setBoots(gear(Material.LEATHER_BOOTS, "<green>바람의 장화", Enchantment.FEATHER_FALLING, 2));
            }
        }
        // 첫 칸에 무기, 나머지는 빈칸에
        ItemStack first = kit.removeFirst();
        ItemStack old = inv.getItem(0);
        inv.setItem(0, first);
        if (old != null && !old.isEmpty()) kit.add(old);
        for (ItemStack item : kit) {
            int slot = firstEmptyOutsideSkillSlots(inv);
            if (slot >= 0) inv.setItem(slot, item);
            else player.getWorld().dropItemNaturally(player.getLocation(), item);
        }
        inv.addItem(new ItemStack(Material.COOKED_BEEF, 16));
    }

    private ItemStack gear(Material material, String name, Enchantment ench, int level) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> {
            meta.displayName(Msg.item(name));
            meta.setUnbreakable(true);
            if (ench != null) meta.addEnchant(ench, level, true);
            meta.getPersistentDataContainer().set(Keys.CLASS_GEAR, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    /**
     * 직업은 있는데 직업 장비가 하나도 없으면(새 월드로 옮겨 온 경우 등) 장비를 다시 지급
     */
    public void ensureKit(Player player) {
        PlayerData d = get(player);
        if (d.rpgClass() == null) return;
        for (ItemStack it : player.getInventory().getContents()) {   // 보관함 + 갑옷 + 보조손
            if (it != null && !it.isEmpty() && it.getPersistentDataContainer().has(Keys.CLASS_GEAR)) return;
        }
        giveKit(player, d.rpgClass());
        Msg.send(player, d.rpgClass().colored() + " <white>장비를 지급했습니다.");
    }

    /** 스킬 아이템을 핫바 1~4 인덱스에 지급 (있던 아이템은 다른 칸으로 옮김) */
    public void giveSkillItems(Player player) {
        PlayerData d = get(player);
        if (d.rpgClass() == null) return;
        PlayerInventory inv = player.getInventory();
        for (Skill skill : Skill.of(d.rpgClass())) {
            ItemStack old = inv.getItem(skill.slot());
            inv.setItem(skill.slot(), SkillItems.create(skill));
            if (old != null && !old.isEmpty() && SkillItems.skillOf(old) == null) {
                int slot = firstEmptyOutsideSkillSlots(inv);
                if (slot >= 0) inv.setItem(slot, old);
                else player.getWorld().dropItemNaturally(player.getLocation(), old);
            }
        }
    }

    private int firstEmptyOutsideSkillSlots(PlayerInventory inv) {
        for (int i = 0; i < 36; i++) {
            if (i >= 1 && i <= 4) continue;
            ItemStack it = inv.getItem(i);
            if (it == null || it.isEmpty()) return i;
        }
        return -1;
    }

    /** 이전 직업의 스킬 아이템·직업 장비 제거 */
    private void removeClassItems(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || it.isEmpty()) continue;
            if (SkillItems.skillOf(it) != null
                    || it.getPersistentDataContainer().has(Keys.CLASS_GEAR)) {
                inv.setItem(i, null);
            }
        }
    }

    // ───────────── 경험치 ─────────────

    public void addXp(Player player, int amount) {
        PlayerData d = get(player);
        if (d.rpgClass() == null) return;
        int before = d.level();
        int[] r = Leveling.addXp(d.level(), d.xp(), amount, maxLevel());
        d.setLevel(r[0]);
        d.setXp(r[1]);
        Msg.actionBar(player, "<yellow>+" + amount + " XP");
        if (d.level() > before) {
            applyStats(player);
            player.setHealth(maxHealth(player));
            d.setMana(maxMana());
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            Msg.title(player, "<gold>LEVEL UP!", "<yellow>Lv." + before + " → Lv." + d.level());
        }
    }

    public void setLevel(Player player, int level) {
        PlayerData d = get(player);
        d.setLevel(Math.min(level, maxLevel()));
        d.setXp(0);
        applyStats(player);
    }

    // ───────────── 마나 회복 + HUD ─────────────

    public void startTicker() {
        ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    public void stopTicker() {
        if (ticker != null) ticker.cancel();
    }

    private void tick() {
        double regen = regenPerSecond() / 2.0;   // 0.5초마다 실행
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            PlayerData d = data.get(p.getUniqueId());
            if (d == null || d.rpgClass() == null) continue;
            d.setMana(Math.min(maxMana(), d.mana() + regen * d.rpgClass().manaRegenMultiplier()));
            p.sendActionBar(Msg.mm(hud(p, d)));
        }
    }

    private String hud(Player p, PlayerData d) {
        int max = maxLevel();
        String xp = d.level() >= max ? "MAX" : d.xp() + "/" + Leveling.xpToNext(d.level());
        return d.rpgClass().colored()
                + " <gray>Lv.<white>" + d.level()
                + " <gray>| <red>❤ " + (int) Math.ceil(p.getHealth()) + "/" + (int) maxHealth(p)
                + " <gray>| <blue>✦ " + (int) d.mana() + "/" + (int) maxMana()
                + " <gray>| <yellow>XP " + xp;
    }
}
