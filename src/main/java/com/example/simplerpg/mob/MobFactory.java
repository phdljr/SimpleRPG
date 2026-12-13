package com.example.simplerpg.mob;

import com.example.simplerpg.Keys;
import com.example.simplerpg.util.Msg;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Raider;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

/** RPG 몬스터·보스 엔티티 생성과 이름표(체력) 갱신 */
public final class MobFactory {

    private MobFactory() {}

    public static Mob spawnMonster(MonsterType type, Location at) {
        return (Mob) at.getWorld().spawnEntity(at, type.entityType(), CreatureSpawnEvent.SpawnReason.CUSTOM, e -> {
            Mob mob = (Mob) e;
            mob.getPersistentDataContainer().set(Keys.MONSTER, PersistentDataType.STRING, type.name());
            setupStats(mob, type.health(), type.damage(), type.scale());
            mob.setCanPickupItems(false);
            EntityEquipment eq = mob.getEquipment();
            eq.clear();
            switch (type) {
                case GOBLIN -> {
                    Zombie z = (Zombie) mob;
                    z.setBaby();
                    z.setShouldBurnInDay(false);
                    eq.setHelmet(dyed(Material.LEATHER_HELMET, Color.fromRGB(0x4C8C2B)));
                    eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, Color.fromRGB(0x5B3A1E)));
                    eq.setItemInMainHand(ItemStack.of(Material.STONE_SWORD));
                }
                case SKELETON_ARCHER -> {
                    ((AbstractSkeleton) mob).setShouldBurnInDay(false);
                    ItemStack bow = ItemStack.of(Material.BOW);
                    bow.addUnsafeEnchantment(Enchantment.POWER, 1);
                    eq.setItemInMainHand(bow);
                    eq.setHelmet(ItemStack.of(Material.CHAINMAIL_HELMET));
                }
                case ORC -> {
                    eq.setItemInMainHand(ItemStack.of(Material.IRON_AXE));
                    eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, Color.fromRGB(0x3F5F2A)));
                    if (mob instanceof Raider raider) raider.setCanJoinRaid(false);
                }
                case DARK_WITCH -> {
                    if (mob instanceof Raider raider) raider.setCanJoinRaid(false);
                }
                case GIANT_SPIDER -> { }
            }
            noDrops(eq);
            updateName(mob);
        });
    }

    /** 보스 엔티티의 기본 설정 (기술은 BossController 가 담당) */
    public static Mob spawnBoss(BossType type, Location at) {
        return (Mob) at.getWorld().spawnEntity(at, type.entityType(), CreatureSpawnEvent.SpawnReason.CUSTOM, e -> {
            Mob mob = (Mob) e;
            mob.getPersistentDataContainer().set(Keys.BOSS, PersistentDataType.STRING, type.name());
            setupStats(mob, type.health(), type.damage(), type.scale());
            setBase(mob, Attribute.KNOCKBACK_RESISTANCE, 1.0);
            setBase(mob, Attribute.FOLLOW_RANGE, 40);
            setBase(mob, Attribute.ARMOR, 8);
            mob.setRemoveWhenFarAway(false);
            mob.setCanPickupItems(false);
            EntityEquipment eq = mob.getEquipment();
            eq.clear();
            switch (type) {
                case GOBLIN_KING -> {
                    Zombie z = (Zombie) mob;
                    z.setAdult();
                    z.setShouldBurnInDay(false);
                    eq.setHelmet(ItemStack.of(Material.GOLDEN_HELMET));
                    eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, Color.fromRGB(0x2E6B1F)));
                    eq.setItemInMainHand(ItemStack.of(Material.GOLDEN_AXE));
                }
                case LICH -> {
                    ((AbstractSkeleton) mob).setShouldBurnInDay(false);
                    eq.setHelmet(ItemStack.of(Material.WITHER_SKELETON_SKULL));
                    eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, Color.fromRGB(0x2A0F3D)));
                    eq.setItemInMainHand(ItemStack.of(Material.BLAZE_ROD));
                }
                case INFERNO_BEAST -> {
                    if (mob instanceof Raider raider) raider.setCanJoinRaid(false);
                    mob.setVisualFire(true);
                    mob.setFireTicks(0);
                }
            }
            noDrops(eq);
            mob.setGlowing(false);
            updateName(mob);
        });
    }

    private static void setupStats(Mob mob, double health, double damage, double scale) {
        setBase(mob, Attribute.MAX_HEALTH, health);
        setBase(mob, Attribute.ATTACK_DAMAGE, damage);
        setBase(mob, Attribute.SCALE, scale);
        mob.setHealth(health);
        mob.setCustomNameVisible(true);
    }

    private static void setBase(LivingEntity e, Attribute attribute, double value) {
        AttributeInstance a = e.getAttribute(attribute);
        if (a != null) a.setBaseValue(value);
    }

    private static ItemStack dyed(Material leather, Color color) {
        ItemStack item = ItemStack.of(leather);
        item.editMeta(LeatherArmorMeta.class, m -> m.setColor(color));
        return item;
    }

    private static void noDrops(EntityEquipment eq) {
        eq.setHelmetDropChance(0);
        eq.setChestplateDropChance(0);
        eq.setLeggingsDropChance(0);
        eq.setBootsDropChance(0);
        eq.setItemInMainHandDropChance(0);
        eq.setItemInOffHandDropChance(0);
    }

    /** 몸집이 커진 몬스터가 벽에 끼어 질식하지 않을 공간이 있는지 */
    public static boolean hasRoom(MonsterType type, Location at) {
        int half = type == MonsterType.GIANT_SPIDER ? 1 : 0;   // 독거미는 폭이 약 2블록
        int height = (int) Math.ceil(2.0 * type.scale());
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                for (int dy = 0; dy < height; dy++) {
                    if (!at.clone().add(dx, dy, dz).getBlock().isPassable()) return false;
                }
            }
        }
        return true;
    }

    public static MonsterType monsterOf(org.bukkit.entity.Entity e) {
        String id = e.getPersistentDataContainer().get(Keys.MONSTER, PersistentDataType.STRING);
        if (id == null) return null;
        try { return MonsterType.valueOf(id); } catch (IllegalArgumentException ex) { return null; }
    }

    public static BossType bossOf(org.bukkit.entity.Entity e) {
        String id = e.getPersistentDataContainer().get(Keys.BOSS, PersistentDataType.STRING);
        if (id == null) return null;
        try { return BossType.valueOf(id); } catch (IllegalArgumentException ex) { return null; }
    }

    /** 이름표: [Lv.3] 해골 궁수 ❤ 20/24 */
    public static void updateName(LivingEntity e) {
        AttributeInstance max = e.getAttribute(Attribute.MAX_HEALTH);
        int maxHp = max == null ? 20 : (int) Math.ceil(max.getValue());
        int hp = (int) Math.ceil(Math.max(0, e.getHealth()));
        MonsterType m = monsterOf(e);
        if (m != null) {
            e.customName(Msg.mm("<gray>[Lv." + m.level() + "] " + m.color() + m.displayName() + " <red>❤ " + hp + "/" + maxHp));
            return;
        }
        BossType b = bossOf(e);
        if (b != null) {
            e.customName(Msg.mm("<dark_red>☠ <gray>[Lv." + b.level() + "] " + b.color() + "<bold>" + b.displayName()));
        }
    }
}
