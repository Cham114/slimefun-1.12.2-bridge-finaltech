package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import me.mrCookieSlime.CSCoreLibPlugin.CSCoreLib;
import me.mrCookieSlime.Slimefun.Misc.compatibles.ProtectionUtils;
import me.mrCookieSlime.Slimefun.Objects.SlimefunBlockHandler;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.UnregisterReason;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Persistent core inventory. Slots are owned by the preset, not a per-player GUI. */
abstract class Station {
    static final int[] GRID = {10,11,12,19,20,21,28,29,30};
    static final int[] OUTPUT = {14,15,16,23,24,25,32,33,34};
    final int[] input;
    private final String action;

    Station(int[] input, String action) {
        this.input = input;
        this.action = action;
    }

    abstract void operate(BlockMenu menu, Player player);

    /** Menu size (multiple of 9). A subclass that grows the menu must draw its extra slots. */
    int size() { return 45; }
    /** Clickable status/action slot. */
    int actionSlot() { return 22; }
    /** Output slots; also the withdraw slots exposed to item transport. */
    int[] outputs() { return OUTPUT; }
    /** Static preview items (borders, panes, help) drawn once on the preset. */
    void decorate(BlockMenuPreset preset) {}
    /** Called once a block's menu exists; subclasses show their initial status here. */
    void setup(BlockMenu menu, Block block) {}

    int[] transport(ItemTransportFlow flow) {
        return flow == ItemTransportFlow.INSERT ? input : outputs();
    }

    void install(final SlimefunItem item) {
        final int slots = size();
        final int act = actionSlot();
        final int[] outs = outputs();
        new BlockMenuPreset(item.getId(), ChatColor.stripColor(item.getItemName())) {
            @Override public void init() {
                // Let ChestMenu infer size: setSize() would clear the last slot in clone().
                ItemStack glass = icon(Material.STAINED_GLASS_PANE, " ");
                for (int i = 0; i < slots; i++) {
                    if (contains(input, i) || contains(outs, i)) continue;
                    addItem(i, i == act ? icon(Material.NETHER_STAR, action) : glass, (p, slot, stack, click) -> false);
                }
                Station.this.decorate(this);
            }
            @Override public void newInstance(final BlockMenu menu, final Block block) {
                menu.addMenuClickHandler(act, (p, slot, stack, click) -> {
                    if (item.getId().equals(BlockStorage.checkID(block)) && canOpen(block, p)) operate(menu, p);
                    return false;
                });
                Station.this.setup(menu, block);
            }
            @Override public boolean canOpen(Block b, Player p) {
                return item.canUse(p, true) && (p.hasPermission("slimefun.inventory.bypass")
                    || CSCoreLib.getLib().getProtectionManager().canAccessChest(p.getUniqueId(), b, true))
                    && ProtectionUtils.canAccessItem(p, b);
            }
            @Override public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return transport(flow);
            }
        };
        // The legacy break path also sees explosion and android removals.
        me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem.registerBlockHandler(item.getId(), new SlimefunBlockHandler() {
            @Override public void onPlace(Player p, Block b, me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem i) {}
            @Override public boolean onBreak(Player p, Block b, me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem i, UnregisterReason reason) {
                BlockMenu menu = BlockStorage.getInventory(b);
                if (menu != null) {
                    menu.close();
                    for (int slot : menu.getPreset().getInventorySlots()) {
                        ItemStack stack = menu.getItemInSlot(slot);
                        if (!empty(stack)) {
                            b.getWorld().dropItemNaturally(b.getLocation(), stack.clone());
                            menu.replaceExistingItem(slot, null);
                        }
                    }
                }
                return true;
            }
        });
    }

    static boolean contains(int[] slots, int slot) {
        for (int s : slots) if (s == slot) return true;
        return false;
    }
    private static String colors(String text) { return ChatColor.translateAlternateColorCodes('&', text); }
    private static List<String> colors(List<String> lines) {
        List<String> out = new ArrayList<String>(lines.size());
        for (String line : lines) out.add(ChatColor.translateAlternateColorCodes('&', line));
        return out;
    }
    static ItemStack icon(Material type, String name) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(colors(name));
        stack.setItemMeta(meta);
        return stack;
    }
    static ItemStack labeled(Material type, String name, String... lore) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(colors(name));
        if (lore.length > 0) meta.setLore(colors(Arrays.asList(lore)));
        stack.setItemMeta(meta);
        return stack;
    }
    static ItemStack pane(int color, String name, String... lore) {
        ItemStack stack = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short) color);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(colors(name));
        if (lore.length > 0) meta.setLore(colors(Arrays.asList(lore)));
        stack.setItemMeta(meta);
        return stack;
    }
    static boolean empty(ItemStack s) { return s == null || s.getType() == Material.AIR || s.getAmount() < 1; }
    static ItemStack amount(ItemStack stack, int qty) {
        if (qty < 1) return null;
        ItemStack copy = stack.clone();
        copy.setAmount(qty);
        return copy;
    }
    /**
     * Validate the requested input and simulate every product first; apply the whole batch once
     * at the end. A full output never consumes inputs or partially emits a batch.
     */
    boolean process(BlockMenu menu, int[] consumed, ItemStack... products) {
        int[] out = outputs();
        int[] use = consumed == null ? new int[0] : consumed;
        for (int i = 0; i < input.length && i < use.length; i++) {
            int n = use[i];
            if (n <= 0) continue;
            ItemStack stack = menu.getItemInSlot(input[i]);
            if (empty(stack) || stack.getAmount() < n) return false;
        }
        ItemStack[] after = new ItemStack[out.length];
        for (int i = 0; i < after.length; i++) after[i] = menu.getItemInSlot(out[i]);
        for (ItemStack result : products) {
            if (empty(result)) return false;
            int left = result.getAmount();
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                for (int i = 0; i < after.length && left > 0; i++) {
                    if (pass == 0 ? empty(after[i]) || !result.isSimilar(after[i]) : !empty(after[i])) continue;
                    int n = empty(after[i]) ? 0 : after[i].getAmount();
                    int added = Math.min(left, result.getMaxStackSize() - n);
                    if (added > 0) { after[i] = amount(result, n + added); left -= added; }
                }
            }
            if (left > 0) return false;
        }
        consume(menu, use);
        for (int i = 0; i < after.length; i++) menu.replaceExistingItem(out[i], after[i]);
        return true;
    }

    /** Removes requested amounts from input slots. This is the only place inputs are deducted. */
    void consume(BlockMenu menu, int[] consumed) {
        for (int i = 0; i < input.length && i < consumed.length; i++) {
            int n = consumed[i];
            if (n <= 0) continue;
            ItemStack stack = menu.getItemInSlot(input[i]);
            if (empty(stack)) continue;
            int left = stack.getAmount() - n;
            menu.replaceExistingItem(input[i], left < 1 ? null : amount(stack, left));
        }
    }
}
