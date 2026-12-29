package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.energy.ChargableBlock;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Local wireless supply. Never force-load neighbouring chunks while searching. */
final class PowerStation extends Station {
    private final int range, base;
    private static int power(String key) { return key.startsWith("BASIC") ? 1 : key.startsWith("ADVANCED") ? 4 : 16; }
    static String hint(String key) {
        return "&7范围 ±" + (power(key) == 16 ? 3 : 2) + "，每机器 " + power(key) + " J/轮；左槽叠放同级供电机增强";
    }
    PowerStation(String key) {
        super(new int[]{20}, "&e左侧放同级供电机增强");
        base = power(key);
        range = base == 16 ? 3 : 2;
    }
    @Override void operate(BlockMenu menu, Player p) {
        p.sendMessage("§7立方半径 " + range + "，左侧同级供电机按堆叠数量增幅，基础型最多 4 J/轮。右侧仅暂存。");
    }
    BlockTicker ticker() {
        return new BlockTicker() {
            @Override public boolean isSynchronized() { return true; }
            @Override public void tick(Block b, SlimefunItem item, Config config) {
                if (!item.getId().equals(BlockStorage.checkID(b))) return;
                BlockMenu menu = BlockStorage.getInventory(b);
                if (menu == null) return;
                ItemStack booster = menu.getItemInSlot(input[0]);
                int rate = base * (item.getItem().isSimilar(booster) ? booster.getAmount() : 1);
                if (base == 1) rate = Math.min(4, rate);
                World world = b.getWorld();
                int count = 0;
                Location cursor = b.getLocation();
                for (int x = b.getX() - range; x <= b.getX() + range; x++) {
                    for (int z = b.getZ() - range; z <= b.getZ() + range; z++) {
                        if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                        cursor.setX(x); cursor.setZ(z);
                        for (int y = Math.max(0, b.getY() - range); y <= b.getY() + range && y < world.getMaxHeight(); y++) {
                            cursor.setY(y);
                            if (!BlockStorage.hasBlockInfo(cursor)) continue;
                            Block target = cursor.getBlock();
                            if (!ChargableBlock.isRechargable(target)) continue;
                            int available = ChargableBlock.getMaxCharge(target) - ChargableBlock.getCharge(target);
                            if (available <= 0) continue;
                            ChargableBlock.addCharge(target, Math.min(rate, available));
                            count++;
                        }
                    }
                }
                if (!menu.toInventory().getViewers().isEmpty()) {
                    menu.replaceExistingItem(22, icon(Material.GLOWSTONE_DUST, "&e已供电 " + count + " 台 • " + rate + " J/台"));
                }
            }
        };
    }
}
