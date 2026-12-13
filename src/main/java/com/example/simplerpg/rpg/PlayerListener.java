package com.example.simplerpg.rpg;

import com.example.simplerpg.Keys;
import com.example.simplerpg.ui.ClassMenu;
import com.example.simplerpg.util.Msg;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 접속·스킬 시전·스킬 아이템 보호·사망 시 장비 유지 */
public final class PlayerListener implements Listener {

    private final JavaPlugin plugin;
    private final PlayerService players;
    private final SkillCaster caster;
    private final ClassMenu classMenu;
    /** 사망 시 보관한 직업 장비 (부활 때 돌려줌) */
    private final Map<UUID, List<ItemStack>> keptGear = new HashMap<>();

    public PlayerListener(JavaPlugin plugin, PlayerService players, SkillCaster caster, ClassMenu classMenu) {
        this.plugin = plugin;
        this.players = players;
        this.caster = caster;
        this.classMenu = classMenu;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        players.load(p);
        if (players.get(p).rpgClass() == null) {
            // 접속 직후엔 인벤토리가 잘 안 열리므로 잠시 뒤에 직업 선택 창
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline() && players.get(p).rpgClass() == null) classMenu.open(p);
            }, 40L);
            Msg.send(p, "환영합니다! 직업을 선택하세요. <yellow>/rpg class</yellow>");
        } else {
            players.ensureKit(p);
            players.giveSkillItems(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        players.unload(e.getPlayer());
    }

    // ───────────── 스킬 시전 ─────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Skill skill = SkillItems.skillOf(e.getItem());
        if (skill == null) return;
        e.setCancelled(true);   // 눈덩이 던지기·블록 설치 등 바닐라 동작 막기
        if (e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            caster.tryCast(e.getPlayer(), skill);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (SkillItems.skillOf(e.getItemInHand()) != null) e.setCancelled(true);
    }

    // ───────────── 스킬 아이템 보호 ─────────────

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (SkillItems.skillOf(e.getItemDrop().getItemStack()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (SkillItems.skillOf(e.getOffHandItem()) != null || SkillItems.skillOf(e.getMainHandItem()) != null) {
            e.setCancelled(true);
        }
    }

    /** 스킬 아이템은 자기 칸에서 움직일 수 없음 */
    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (classMenu.isMenu(e.getView().getTopInventory())) return;   // 직업 메뉴는 ClassMenu 가 처리
        boolean skillInvolved = SkillItems.skillOf(e.getCurrentItem()) != null
                || SkillItems.skillOf(e.getCursor()) != null;
        if (e.getHotbarButton() >= 0) {
            skillInvolved |= SkillItems.skillOf(e.getWhoClicked().getInventory().getItem(e.getHotbarButton())) != null;
        }
        if (skillInvolved) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (SkillItems.skillOf(e.getOldCursor()) != null) e.setCancelled(true);
    }

    // ───────────── 사망·부활 ─────────────

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (e.getKeepInventory()) return;
        List<ItemStack> kept = new ArrayList<>();
        e.getDrops().removeIf(item -> {
            if (SkillItems.skillOf(item) != null) return true;   // 부활 때 새로 지급
            if (item.getPersistentDataContainer().has(Keys.CLASS_GEAR)) {
                kept.add(item);
                return true;
            }
            return false;
        });
        if (!kept.isEmpty()) keptGear.put(e.getPlayer().getUniqueId(), kept);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            List<ItemStack> kept = keptGear.remove(p.getUniqueId());
            if (kept != null) {
                for (ItemStack item : kept) {
                    if (isArmor(item) && equipIfEmpty(p, item)) continue;
                    p.getInventory().addItem(item).values()
                            .forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
                }
            }
            players.giveSkillItems(p);
            PlayerData d = players.get(p);
            d.setMana(players.maxMana());
        });
    }

    private boolean isArmor(ItemStack item) {
        String n = item.getType().name();
        return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
    }

    private boolean equipIfEmpty(Player p, ItemStack item) {
        var inv = p.getInventory();
        String n = item.getType().name();
        if (n.endsWith("_HELMET") && isEmpty(inv.getHelmet())) { inv.setHelmet(item); return true; }
        if (n.endsWith("_CHESTPLATE") && isEmpty(inv.getChestplate())) { inv.setChestplate(item); return true; }
        if (n.endsWith("_LEGGINGS") && isEmpty(inv.getLeggings())) { inv.setLeggings(item); return true; }
        if (n.endsWith("_BOOTS") && isEmpty(inv.getBoots())) { inv.setBoots(item); return true; }
        return false;
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.isEmpty();
    }

    // ───────────── 스킬 화살 ─────────────

    @EventHandler(ignoreCancelled = true)
    public void onArrowDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Arrow arrow)) return;
        Double dmg = arrow.getPersistentDataContainer().get(Keys.SKILL_ARROW, PersistentDataType.DOUBLE);
        if (dmg == null) return;
        if (e.getEntity() instanceof Player) {   // 스킬 화살은 플레이어를 맞히지 않음
            e.setCancelled(true);
            return;
        }
        e.setDamage(dmg);
        if (e.getEntity() instanceof org.bukkit.entity.LivingEntity living) {
            plugin.getServer().getScheduler().runTask(plugin, () -> living.setNoDamageTicks(0));   // 연사가 무적시간에 막히지 않게
        }
    }

    @EventHandler
    public void onArrowHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Arrow arrow)) return;
        if (!arrow.getPersistentDataContainer().has(Keys.SKILL_ARROW)) return;
        if (e.getHitBlock() != null) {   // 땅에 박힌 스킬 화살은 정리
            plugin.getServer().getScheduler().runTaskLater(plugin, arrow::remove, 20L);
        }
        if (!arrow.getPersistentDataContainer().has(Keys.EXPLOSIVE)) return;
        if (arrow.getShooter() instanceof Player shooter) {
            if (e.getHitEntity() instanceof Player) {
                e.setCancelled(true);
                return;
            }
            caster.detonate(arrow, shooter);
        }
    }
}
