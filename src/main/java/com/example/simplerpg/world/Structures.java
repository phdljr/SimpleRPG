package com.example.simplerpg.world;

import com.example.simplerpg.Keys;
import com.example.simplerpg.mob.BossType;
import com.example.simplerpg.rpg.RpgClass;
import com.example.simplerpg.rpg.Skill;
import com.example.simplerpg.util.Msg;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import static com.example.simplerpg.world.Builder.column;
import static com.example.simplerpg.world.Builder.pick;
import static com.example.simplerpg.world.Builder.set;
import static com.example.simplerpg.world.Builder.sign;

/** 시작의 마을과 보스 투기장 건설 */
final class Structures {

    private Structures() {}

    // ═════════════════ 시작의 마을 ═════════════════

    /** 직업 석상 위치 (마을 중심 기준 x, z) */
    static final int[][] STATUE_OFFSETS = {{-6, -9}, {0, -10}, {6, -9}};

    static void buildTown(World w, int cx, int y, int cz) {
        int r = WorldLayout.TOWN_RADIUS;

        // 바닥: 광장(돌벽돌) + 바깥 2칸은 잔디로 자연스럽게
        for (int dx = -r - 2; dx <= r + 2; dx++) {
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                int x = cx + dx, z = cz + dz;
                boolean plaza = Math.abs(dx) <= r && Math.abs(dz) <= r;
                Material floor;
                if (!plaza) floor = Material.GRASS_BLOCK;
                else if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) floor = Material.POLISHED_ANDESITE;   // 십자 대로
                else floor = pick(Material.STONE_BRICKS, Material.STONE_BRICKS, Material.STONE_BRICKS,
                            Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS);
                column(w, x, y, z, floor, plaza ? Material.STONE : Material.DIRT, 10, 14);
            }
        }

        // 울타리: 나뭇잎 생울타리 + 5칸마다 등불 기둥, 동서남북 입구(5칸)
        for (int i = -r; i <= r; i++) {
            for (int[] p : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                int dx = p[0], dz = p[1];
                int along = Math.abs(dx) == r ? dz : dx;
                if (Math.abs(along) <= 2) continue;   // 입구
                int x = cx + dx, z = cz + dz;
                if (along % 5 == 0 || Math.abs(along) == r) {
                    set(w, x, y + 1, z, Material.STONE_BRICKS);
                    set(w, x, y + 2, z, Material.LANTERN);
                } else {
                    Builder.hedge(w, x, y + 1, z);
                }
            }
        }

        // 분수대
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx, z = cz + dz;
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) set(w, x, y + 1, z, Material.POLISHED_ANDESITE);
                else if (dx == 0 && dz == 0) {
                    set(w, x, y + 1, z, Material.CHISELED_STONE_BRICKS);
                    set(w, x, y + 2, z, Material.CHISELED_STONE_BRICKS);
                    set(w, x, y + 3, z, Material.SEA_LANTERN);
                } else set(w, x, y + 1, z, Material.WATER);
            }
        }

        // 꽃밭 (네 모서리)
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int fx = cx + sx * 10, fz = cz + sz * 10;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        set(w, fx + dx, y, fz + dz, Material.GRASS_BLOCK);
                        if (dx != 0 || dz != 0) {
                            set(w, fx + dx, y + 1, fz + dz, pick(Material.POPPY, Material.DANDELION,
                                    Material.CORNFLOWER, Material.OXEYE_DAISY, Material.ALLIUM));
                        }
                    }
                }
                set(w, fx, y + 1, fz, Material.SPRUCE_FENCE);
                set(w, fx, y + 2, fz, Material.LANTERN);
            }
        }

        // 작업장 (서쪽): 제작대·화로·모루·대장장이 작업대
        Material[] work = {Material.CRAFTING_TABLE, Material.FURNACE, Material.ANVIL, Material.SMITHING_TABLE, Material.GRINDSTONE};
        for (int i = 0; i < work.length; i++) set(w, cx - 12, y + 1, cz + 2 + i, work[i]);
        // 동쪽 장식: 건초 더미
        for (int i = 0; i < 3; i++) set(w, cx + 12, y + 1, cz + 3 + i, Material.HAY_BLOCK);

        // 직업 석상 받침대 + 안내판
        RpgClass[] classes = RpgClass.values();
        for (int i = 0; i < classes.length; i++) {
            int x = cx + STATUE_OFFSETS[i][0], z = cz + STATUE_OFFSETS[i][1];
            set(w, x, y + 1, z, Material.CHISELED_QUARTZ_BLOCK);
            RpgClass c = classes[i];
            sign(w, x, y + 1, z + 1, BlockFace.SOUTH, false,
                    c.color() + "<bold>" + c.displayName(),
                    "<black>체력 " + (int) c.baseHealth(),
                    "<dark_gray>석상을 우클릭",
                    "<dark_gray>하여 전직");
        }

        // 분수대 주변 표지판: 동·북·서 = 투기장 방향, 남 = 환영 안내
        for (BossType b : BossType.values()) {
            int[] off = WorldLayout.arenaOffset(b);
            int sx = Integer.signum(off[0]) * 3, sz = Integer.signum(off[1]) * 3;
            BlockFace face = sx > 0 ? BlockFace.EAST : sx < 0 ? BlockFace.WEST : BlockFace.NORTH;
            sign(w, cx + sx, y + 1, cz + sz, face, true,
                    "<dark_red>☠ " + WorldLayout.direction(b) + " " + Math.max(Math.abs(off[0]), Math.abs(off[1])) + "블록",
                    "<black>" + b.displayName(),
                    "<dark_gray>권장 Lv." + b.level(),
                    "<dark_gray>(" + (cx + off[0]) + ", " + (cz + off[1]) + ")");
        }
        sign(w, cx, y + 1, cz + 3, BlockFace.SOUTH, true,
                "<dark_green><bold>시작의 마을",
                "<black>안전지대입니다",
                "<dark_gray>/rpg map 지도",
                "<dark_gray>/rpg town 귀환");
    }

    /** 직업 석상 (갑옷 거치대). 이미 있으면 지우고 새로 세움 */
    static void spawnStatues(World w, int cx, int y, int cz) {
        Location center = new Location(w, cx + 0.5, y + 1, cz + 0.5);
        for (Entity e : w.getNearbyEntities(center, 24, 10, 24)) {
            if (e.getPersistentDataContainer().has(Keys.STATUE)) e.remove();
        }
        RpgClass[] classes = RpgClass.values();
        for (int i = 0; i < classes.length; i++) {
            RpgClass c = classes[i];
            Location at = new Location(w, cx + STATUE_OFFSETS[i][0] + 0.5, y + 2, cz + STATUE_OFFSETS[i][1] + 0.5, 0f, 0f);   // 남쪽(광장)을 바라봄
            w.spawn(at, ArmorStand.class, as -> {
                as.getPersistentDataContainer().set(Keys.STATUE, PersistentDataType.STRING, c.name());
                as.setInvulnerable(true);
                as.setGravity(false);
                as.setPersistent(true);
                as.setArms(true);
                as.setBasePlate(false);
                as.setCustomNameVisible(true);
                as.customName(Msg.mm(c.color() + "<bold>" + c.displayName() + "</bold> <gray>- 우클릭하여 전직"));
                as.setDisabledSlots(EquipmentSlot.values());
                var eq = as.getEquipment();
                switch (c) {
                    case WARRIOR -> {
                        eq.setHelmet(ItemStack.of(Material.IRON_HELMET));
                        eq.setChestplate(ItemStack.of(Material.IRON_CHESTPLATE));
                        eq.setLeggings(ItemStack.of(Material.IRON_LEGGINGS));
                        eq.setBoots(ItemStack.of(Material.IRON_BOOTS));
                        eq.setItemInMainHand(ItemStack.of(Material.IRON_SWORD));
                        eq.setItemInOffHand(ItemStack.of(Material.SHIELD));
                    }
                    case MAGE -> {
                        eq.setHelmet(dyed(Material.LEATHER_HELMET, 0x3B4FB5));
                        eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, 0x3B4FB5));
                        eq.setLeggings(dyed(Material.LEATHER_LEGGINGS, 0x2A2F6B));
                        eq.setBoots(dyed(Material.LEATHER_BOOTS, 0x2A2F6B));
                        eq.setItemInMainHand(ItemStack.of(Material.BLAZE_ROD));
                        eq.setItemInOffHand(ItemStack.of(Material.BOOK));
                    }
                    case ARCHER -> {
                        eq.setHelmet(dyed(Material.LEATHER_HELMET, 0x3E7B32));
                        eq.setChestplate(ItemStack.of(Material.CHAINMAIL_CHESTPLATE));
                        eq.setLeggings(dyed(Material.LEATHER_LEGGINGS, 0x5B4026));
                        eq.setBoots(dyed(Material.LEATHER_BOOTS, 0x5B4026));
                        eq.setItemInMainHand(ItemStack.of(Material.BOW));
                        eq.setItemInOffHand(ItemStack.of(Material.ARROW));
                    }
                }
            });
        }
    }

    private static ItemStack dyed(Material m, int rgb) {
        ItemStack item = ItemStack.of(m);
        item.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(Color.fromRGB(rgb)));
        return item;
    }

    // ═════════════════ 보스 투기장 ═════════════════

    private record Theme(Material[] floor, Material foundation, Material pillar, Material pillarTop, Material glass) {}

    private static Theme theme(BossType type) {
        return switch (type) {
            case GOBLIN_KING -> new Theme(
                    new Material[]{Material.COARSE_DIRT, Material.MOSSY_COBBLESTONE, Material.COBBLESTONE, Material.PACKED_MUD},
                    Material.COBBLESTONE, Material.STRIPPED_SPRUCE_LOG, Material.LANTERN, Material.LIME_STAINED_GLASS);
            case LICH -> new Theme(
                    new Material[]{Material.BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS,
                            Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, Material.SOUL_SOIL},
                    Material.BLACKSTONE, Material.POLISHED_BLACKSTONE_BRICKS, Material.SOUL_LANTERN, Material.PURPLE_STAINED_GLASS);
            case INFERNO_BEAST -> new Theme(
                    new Material[]{Material.NETHERRACK, Material.NETHERRACK, Material.BLACKSTONE,
                            Material.NETHER_BRICKS, Material.MAGMA_BLOCK},
                    Material.NETHERRACK, Material.BASALT, Material.SHROOMLIGHT, Material.RED_STAINED_GLASS);
        };
    }

    /** 투기장. 중심 (ax, y, az) 의 y 는 바닥 높이 */
    static void buildArena(World w, BossType type, int ax, int y, int az) {
        Theme t = theme(type);
        int r = WorldLayout.ARENA_RADIUS;
        for (int dx = -r - 2; dx <= r + 2; dx++) {
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 2.5) continue;
                Material floor = d <= r + 0.5 ? pick(t.floor()) : t.foundation();
                column(w, ax + dx, y, az + dz, floor, t.foundation(), 12, 20);
            }
        }
        // 기둥 12개
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            int x = ax + (int) Math.round(Math.cos(a) * r), z = az + (int) Math.round(Math.sin(a) * r);
            for (int h = 1; h <= 4; h++) set(w, x, y + h, z, t.pillar());
            set(w, x, y + 5, z, t.pillarTop());
        }
        // 제단: 철 블록 3x3 위 신호기 + 색유리 → 멀리서도 빛기둥이 보임
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) set(w, ax + dx, y, az + dz, Material.IRON_BLOCK);
        }
        set(w, ax, y + 1, az, Material.BEACON);
        set(w, ax, y + 2, az, t.glass());
        Builder.clearToSky(w, ax, y + 3, az);
        sign(w, ax, y + 1, az + 3, BlockFace.SOUTH, true,
                type.color() + "<bold>☠ " + type.displayName(),
                "<black>권장 Lv." + type.level(),
                "<dark_red>신호기를 우클릭하여",
                "<dark_red>보스를 소환");
    }

    /** 보스가 나타나는 위치 (제단 북쪽) */
    static Location bossSpawn(World w, int ax, int y, int az) {
        return new Location(w, ax + 0.5, y + 1, az - 6.5);
    }

    /** 스킬 요약 (석상 클릭 시 안내) */
    static String skillSummary(RpgClass c) {
        StringBuilder sb = new StringBuilder();
        for (Skill s : Skill.of(c)) {
            if (!sb.isEmpty()) sb.append("<gray>, ");
            sb.append("<yellow>").append(s.displayName());
        }
        return sb.toString();
    }
}
