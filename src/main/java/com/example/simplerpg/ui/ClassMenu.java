package com.example.simplerpg.ui;

import com.example.simplerpg.rpg.PlayerService;
import com.example.simplerpg.rpg.RpgClass;
import com.example.simplerpg.rpg.Skill;
import com.example.simplerpg.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 직업 선택 창 (상자 GUI) */
public final class ClassMenu implements Listener {

    private static final int[] SLOTS = {11, 13, 15};

    private final PlayerService players;

    public ClassMenu(PlayerService players) {
        this.players = players;
    }

    /** 이 창인지 구분하는 표식 */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    public void open(Player player) {
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, 27, Msg.mm("<dark_gray>직업을 선택하세요"));
        holder.inventory = inv;
        RpgClass[] classes = RpgClass.values();
        for (int i = 0; i < classes.length; i++) inv.setItem(SLOTS[i], icon(classes[i], players.get(player).rpgClass()));
        player.openInventory(inv);
    }

    public boolean isMenu(Inventory inv) {
        return inv != null && inv.getHolder(false) instanceof Holder;
    }

    private ItemStack icon(RpgClass c, RpgClass current) {
        ItemStack item = ItemStack.of(c.icon());
        item.editMeta(meta -> {
            meta.displayName(Msg.item(c.color() + "<bold>" + c.displayName()));
            List<Component> lore = new ArrayList<>();
            lore.add(Msg.item("<gray>" + c.description()));
            lore.add(Msg.item("<red>기본 체력 " + (int) c.baseHealth()));
            lore.add(Msg.item(""));
            lore.add(Msg.item("<white>스킬"));
            for (Skill s : Skill.of(c)) {
                lore.add(Msg.item(" <yellow>" + s.slot() + ". " + s.displayName() + " <dark_gray>- <gray>" + s.description()));
            }
            lore.add(Msg.item(""));
            lore.add(Msg.item(c == current ? "<green>현재 직업" : "<yellow>클릭하여 선택"));
            meta.addItemFlags(ItemFlag.values());
            if (c == current) meta.setEnchantmentGlintOverride(true);
        });
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!isMenu(e.getView().getTopInventory())) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        for (int i = 0; i < SLOTS.length; i++) {
            if (e.getSlot() == SLOTS[i]) {
                RpgClass chosen = RpgClass.values()[i];
                player.closeInventory();
                if (players.get(player).rpgClass() == chosen) {
                    Msg.send(player, "이미 " + chosen.colored() + " <white>입니다.");
                } else {
                    players.chooseClass(player, chosen);
                }
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (isMenu(e.getView().getTopInventory())) e.setCancelled(true);
    }
}
