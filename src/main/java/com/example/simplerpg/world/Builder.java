package com.example.simplerpg.world;

import com.example.simplerpg.util.Msg;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.block.sign.Side;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 블록 배치 도구 (지형 맞춤, 바닥 깔기, 표지판) */
final class Builder {

    private Builder() {}

    /** 나무·풀을 무시한 실제 지면 높이 */
    static int groundY(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        while (y > w.getMinHeight()) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            boolean skip = Tag.LOGS.isTagged(m) || Tag.LEAVES.isTagged(m) || (b.isPassable() && !b.isLiquid());
            if (!skip) break;
            y--;
        }
        return y;
    }

    /** 영역 안 여러 지점의 지면 높이 중앙값 (바다면 해수면에 맞춤) */
    static int medianGroundY(World w, int cx, int cz, int radius) {
        List<Integer> ys = new ArrayList<>();
        int step = Math.max(1, radius / 2);
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                ys.add(groundY(w, cx + dx, cz + dz));
            }
        }
        Collections.sort(ys);
        int median = ys.get(ys.size() / 2);
        return Math.max(median, w.getSeaLevel() - 1);
    }

    /**
     * 한 칸 기둥 정리: y 에 바닥, 아래는 빈 곳을 기초로 메우고, 위는 clearHeight 칸 비움
     */
    static void column(World w, int x, int y, int z, Material floor, Material foundation, int depth, int clearHeight) {
        set(w, x, y, z, floor);
        for (int d = 1; d <= depth; d++) {
            Block b = w.getBlockAt(x, y - d, z);
            if (b.isPassable() || b.isLiquid() || Tag.LEAVES.isTagged(b.getType()) || Tag.LOGS.isTagged(b.getType())) {
                b.setType(foundation, false);
            } else {
                break;
            }
        }
        for (int h = 1; h <= clearHeight; h++) {
            Block b = w.getBlockAt(x, y + h, z);
            if (!b.getType().isAir()) b.setType(Material.AIR, false);
        }
    }

    /** 위쪽을 하늘까지 비움 (신호기 빛줄기용) */
    static void clearToSky(World w, int x, int fromY, int z) {
        for (int y = fromY; y < w.getMaxHeight(); y++) {
            Block b = w.getBlockAt(x, y, z);
            if (!b.getType().isAir()) b.setType(Material.AIR, false);
        }
    }

    static void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    /** 썩지 않는 나뭇잎 (울타리용) */
    static void hedge(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        BlockData data = Material.OAK_LEAVES.createBlockData();
        if (data instanceof Leaves leaves) leaves.setPersistent(true);
        b.setBlockData(data, false);
    }

    static Material pick(Material... options) {
        return options[ThreadLocalRandom.current().nextInt(options.length)];
    }

    /**
     * 서 있는 표지판. bothSides 면 뒷면에도 같은 글을 쓴다. 왁스칠해서 수정 불가.
     * lines 는 MiniMessage, 최대 4줄
     */
    static void sign(World w, int x, int y, int z, BlockFace facing, boolean bothSides, String... lines) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.SPRUCE_SIGN, false);
        if (b.getBlockData() instanceof Rotatable rot) {
            rot.setRotation(facing);
            b.setBlockData(rot, false);
        }
        if (!(b.getState() instanceof Sign sign)) return;
        for (int i = 0; i < Math.min(4, lines.length); i++) {
            sign.getSide(Side.FRONT).line(i, Msg.mm(lines[i]));
            if (bothSides) sign.getSide(Side.BACK).line(i, Msg.mm(lines[i]));
        }
        sign.setWaxed(true);
        sign.update(true, false);
    }
}
