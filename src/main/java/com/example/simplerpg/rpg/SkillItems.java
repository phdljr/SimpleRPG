package com.example.simplerpg.rpg;

import com.example.simplerpg.Keys;
import com.example.simplerpg.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** 스킬 아이템 생성·판별 */
public final class SkillItems {

    private SkillItems() {}

    public static ItemStack create(Skill skill) {
        ItemStack item = ItemStack.of(skill.icon());
        item.editMeta(meta -> {
            meta.displayName(Msg.item(skill.rpgClass().color() + "<bold>[" + skill.slot() + "] " + skill.displayName()));
            List<Component> lore = List.of(
                    Msg.item("<gray>" + skill.description()),
                    Msg.item(""),
                    Msg.item("<blue>마나 " + skill.manaCost() + "  <gray>|  <white>쿨타임 " + skill.cooldownSeconds() + "초"),
                    Msg.item("<yellow>손에 들고 우클릭으로 시전"));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.values());
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(Keys.SKILL, PersistentDataType.STRING, skill.name());
        });
        return item;
    }

    /** 스킬 아이템이면 그 스킬, 아니면 null */
    public static Skill skillOf(ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        String id = item.getPersistentDataContainer().get(Keys.SKILL, PersistentDataType.STRING);
        if (id == null) return null;
        try {
            return Skill.valueOf(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
