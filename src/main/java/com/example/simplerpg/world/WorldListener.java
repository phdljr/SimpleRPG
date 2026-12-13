package com.example.simplerpg.world;

import com.example.simplerpg.Keys;
import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.rpg.PlayerService;
import com.example.simplerpg.rpg.RpgClass;
import com.example.simplerpg.util.Msg;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 투기장 제단, 직업 석상, 마을·투기장 보호 */
public final class WorldListener implements Listener {

    private static final String ADMIN = "simplerpg.admin";

    private final RpgWorld rpgWorld;
    private final PlayerService players;
    /** 석상 전직 확인: 같은 석상을 5초 안에 다시 누르면 전직 */
    private final Map<UUID, RpgClass> pendingClass = new HashMap<>();
    private final Map<UUID, Long> pendingAt = new HashMap<>();

    public WorldListener(RpgWorld rpgWorld, PlayerService players) {
        this.rpgWorld = rpgWorld;
        this.players = players;
    }

    // ───────────── 제단 ─────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onAltar(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        if (e.getClickedBlock().getType() != Material.BEACON) return;
        BossType type = rpgWorld.altarAt(e.getClickedBlock());
        if (type == null) return;
        e.setCancelled(true);   // 신호기 창 대신 보스 소환
        if (e.getHand() != EquipmentSlot.HAND) return;
        rpgWorld.summonAtAltar(type, e.getPlayer());
    }

    // ───────────── 직업 석상 ─────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onStatue(PlayerInteractAtEntityEvent e) {
        RpgClass c = statueClass(e.getRightClicked());
        if (c == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        RpgClass current = players.get(p).rpgClass();
        if (current == c) {
            Msg.send(p, "이미 " + c.colored() + " <white>입니다.");
            return;
        }
        long now = System.currentTimeMillis();
        UUID id = p.getUniqueId();
        if (current == null || (pendingClass.get(id) == c && now - pendingAt.getOrDefault(id, 0L) < 5000)) {
            pendingClass.remove(id);
            pendingAt.remove(id);
            players.chooseClass(p, c);
            return;
        }
        pendingClass.put(id, c);
        pendingAt.put(id, now);
        Msg.send(p, c.colored() + " <gray>- " + c.description());
        Msg.send(p, "<gray>스킬: " + Structures.skillSummary(c));
        Msg.send(p, "<yellow>5초 안에 한 번 더 우클릭하면 전직합니다. <gray>(레벨은 유지)");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onStatueManipulate(PlayerArmorStandManipulateEvent e) {
        if (statueClass(e.getRightClicked()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onStatueDamage(EntityDamageEvent e) {
        if (statueClass(e.getEntity()) != null) e.setCancelled(true);
    }

    private RpgClass statueClass(Entity e) {
        String id = e.getPersistentDataContainer().get(Keys.STATUE, PersistentDataType.STRING);
        return id == null ? null : RpgClass.parse(id);
    }

    // ───────────── 보호 ─────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!e.getPlayer().hasPermission(ADMIN) && rpgWorld.isProtected(e.getBlock().getLocation())) {
            e.setCancelled(true);
            Msg.actionBar(e.getPlayer(), "<red>마을과 투기장은 보호 구역입니다.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!e.getPlayer().hasPermission(ADMIN) && rpgWorld.isProtected(e.getBlock().getLocation())) {
            e.setCancelled(true);
            Msg.actionBar(e.getPlayer(), "<red>마을과 투기장은 보호 구역입니다.");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        if (!e.getPlayer().hasPermission(ADMIN) && rpgWorld.isProtected(e.getBlock().getLocation())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> rpgWorld.isProtected(b.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> rpgWorld.isProtected(b.getLocation()));
    }
}
