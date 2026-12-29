package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.util.ArrayList;
import java.util.List;
import me.mrCookieSlime.CSCoreLibPlugin.CSCoreLib;
import me.mrCookieSlime.Slimefun.Misc.compatibles.ProtectionUtils;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.Directional;

/** Three vanilla blocks, not a placeable machine. The dispenser dispenses the entire matched batch. */
final class BedrockTable implements Listener {
    final List<SlimefunItem> recipes = new ArrayList<>();
    SlimefunItem table;

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void click(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        Block middle = event.getClickedBlock();
        if (middle == null || middle.getType() != Material.SMOOTH_BRICK || middle.getData() != 3) return;
        Block upper = middle.getRelative(BlockFace.UP);
        Block lower = middle.getRelative(BlockFace.DOWN);
        if (upper.getType() != Material.DISPENSER || lower.getType() != Material.STONE || lower.getData() != 6) return;
        if (BlockStorage.hasBlockInfo(middle) || BlockStorage.hasBlockInfo(upper) || BlockStorage.hasBlockInfo(lower)) return;
        Player player = event.getPlayer();
        event.setCancelled(true);
        if (table == null || !table.canUse(player, true) || !ProtectionUtils.canAccessItem(player, upper)
                || !CSCoreLib.getLib().getProtectionManager().canAccessChest(player.getUniqueId(), upper, true)) return;
        Dispenser dispenser = (Dispenser) upper.getState();
        Block destination = upper.getRelative(((Directional) dispenser.getData()).getFacing());
        if (destination.getType() != Material.AIR) {
            player.sendMessage("§c发射器出口需留空。");
            return;
        }
        Inventory inventory = dispenser.getInventory();
        ItemStack[] grid = inventory.getContents();
        for (SlimefunItem candidate : recipes) {
            ItemStack output = candidate.getRecipeOutput();
            ItemStack[] input = candidate.getRecipe();
            int batches = output.getMaxStackSize() / output.getAmount();
            for (int i = 0; i < 9; i++) {
                if (Station.empty(input[i]) && Station.empty(grid[i])) continue;
                if (!ManualStation.matches(input[i], grid[i])) { batches = 0; break; }
                batches = Math.min(batches, grid[i].getAmount() / input[i].getAmount());
            }
            if (batches < 1) continue;
            if (!candidate.canUse(player, true)) return;
            for (int i = 0; i < 9; i++) {
                if (!Station.empty(input[i])) inventory.setItem(i, Station.amount(grid[i], grid[i].getAmount() - batches * input[i].getAmount()));
            }
            destination.getWorld().dropItem(destination.getLocation().add(.5, .5, .5), Station.amount(output, batches * output.getAmount()));
            return;
        }
        player.sendMessage("§7不合理合成台：请按指南 3×3 配方摆放物品。");
    }
}
