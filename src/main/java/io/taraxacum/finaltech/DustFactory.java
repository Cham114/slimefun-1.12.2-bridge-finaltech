package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ChestMenu;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ClickAction;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 尘埃制造机（石型 / 土型）。
 * 界面参照高版本 FinalTECH：石型沿用 OrderedDustFactoryStoneMenu 的 3x6 输入网格，
 * 土型沿用 DustFactoryDirtMenu 的输入 9/10/18/19、输出 16/17/25/26、状态 22 布局。
 */
final class DustFactory extends Station {
    private static final String PROGRESS = "ft-dust";
    private static final int AMOUNT_LIMIT = 1024;
    private static final int TYPE_LIMIT = 16;
    private static final int AMOUNT_CAP = AMOUNT_LIMIT + 1;

    private static final int[] DIRT_INPUT = {9, 10, 18, 19};
    private static final int[] DIRT_OUTPUT = {16, 17, 25, 26};
    private static final int[] DIRT_INPUT_FRAME = {0, 1, 2, 11, 20, 27, 28, 29};
    private static final int[] DIRT_OUTPUT_FRAME = {6, 7, 8, 15, 24, 33, 34, 35};
    private static final int[] PROGRESS_BAR = {36, 37, 38, 39, 40, 41, 42, 43, 44};
    private static final int DIRT_STATUS = 22;
    private static final int DIRT_HELP = 13;

    private static final int[] STONE_INPUT = {0, 1, 2, 3, 4, 5, 9, 10, 11, 12, 13, 14, 18, 19, 20, 21, 22, 23};
    private static final int[] STONE_OUTPUT = {16, 17, 25, 26};
    private static final int[] STONE_INPUT_FRAME = {6, 15, 24};
    private static final int[] STONE_OUTPUT_FRAME = {7, 8};
    private static final int STONE_STATUS = 31;
    private static final int STONE_HELP = 40;

    private final boolean stone;
    private final ItemStack ordered, unordered;

    DustFactory(boolean stone, ItemStack ordered, ItemStack unordered) {
        super(stone ? STONE_INPUT : DIRT_INPUT,
            stone ? "&e石型：填满18格 • 不满足有序必出无序" : "&e土型：累计1024件/16种 • 超出产无序");
        this.stone = stone;
        this.ordered = ordered;
        this.unordered = unordered;
    }

    @Override int size() { return stone ? 45 : 54; }
    @Override int actionSlot() { return stone ? STONE_STATUS : DIRT_STATUS; }
    @Override int[] outputs() { return stone ? STONE_OUTPUT : DIRT_OUTPUT; }

    @Override void decorate(BlockMenuPreset preset) {
        int[] out = outputs();
        int[] inFrame = stone ? STONE_INPUT_FRAME : DIRT_INPUT_FRAME;
        int[] outFrame = stone ? STONE_OUTPUT_FRAME : DIRT_OUTPUT_FRAME;
        int status = actionSlot();
        int help = stone ? STONE_HELP : DIRT_HELP;
        for (int i = 0; i < size(); i++) {
            if (contains(input, i) || contains(out, i) || i == status || i == help) continue;
            int color = 15;
            String name = "&8 ";
            if (contains(inFrame, i)) { color = 3; name = "&b输入区"; }
            else if (contains(outFrame, i)) { color = 5; name = "&a输出区"; }
            else if (!stone && contains(PROGRESS_BAR, i)) { color = 7; name = "&8进度"; }
            preset.addItem(i, pane(color, name), (p, slot, stack, click) -> false);
        }
        preset.addItem(status, pane(8, "&7等待输入"), (p, slot, stack, click) -> false);
        preset.addItem(help, helpItem(), (p, slot, stack, click) -> false);
        // Output slots are withdraw-only: allow taking with an empty cursor (incl. shift-click out),
        // block placing and hotbar swaps.
        for (final int slot : out) {
            preset.addMenuClickHandler(slot, new ChestMenu.AdvancedMenuClickHandler() {
                @Override public boolean onClick(Player p, int s, ItemStack cursor, ClickAction click) { return false; }
                @Override public boolean onClick(InventoryClickEvent event, Player p, int s, ItemStack cursor, ClickAction click) {
                    return empty(cursor) && event.getHotbarButton() == -1;
                }
            });
        }
    }

    @Override void setup(BlockMenu menu, Block block) {
        if (stone) {
            int filled = 0;
            for (int slot : input) if (!empty(menu.getItemInSlot(slot))) filled++;
            if (filled < input.length) {
                stoneWaiting(menu, filled);
            } else if (orderedReady(menu)) {
                if (space(menu, ordered)) {
                    setPane(menu, STONE_STATUS, 5, "&a就绪 &7· &a有序尘埃",
                        "&7下一轮将消耗 " + input.length + " 格输入", "&b点击查看说明");
                } else {
                    stoneBlocked(menu);
                }
            } else if (space(menu, unordered)) {
                setPane(menu, STONE_STATUS, 4, "&e就绪 &7· &e无序尘埃 &7(100%)",
                    "&7下一轮将消耗 " + input.length + " 格输入", "&b点击查看说明");
            } else {
                stoneBlocked(menu);
            }
        } else {
            Batch batch = new Batch(block);
            renderDirt(menu, batch.total, batch.types.size());
        }
    }

    BlockTicker ticker() {
        return new BlockTicker() {
            @Override public boolean isSynchronized() { return true; }
            @Override public void tick(Block b, SlimefunItem item, Config config) {
                if (!item.getId().equals(BlockStorage.checkID(b))) return;
                BlockMenu menu = BlockStorage.getInventory(b);
                if (menu == null) return;
                if (stone) roll(menu); else absorb(menu);
            }
        };
    }

    @Override void operate(BlockMenu menu, Player player) {
        if (stone) {
            player.sendMessage("§6尘埃制造机 · 石型");
            player.sendMessage("§7将输入区 §e" + input.length + " 格§7填满后整批消耗：");
            player.sendMessage("§a有序尘埃：§7同种物品且各格数量互不相同。");
            player.sendMessage("§e无序尘埃：§7其余情况 100% 产出。");
            player.sendMessage("§7输出区空间不足时不会消耗输入。");
        } else {
            Batch state = new Batch(menu.getBlock());
            player.sendMessage("§6尘埃制造机 · 土型");
            player.sendMessage("§7当前累计：§e" + state.total + "§7/1024 件，§e" + state.types.size() + "§7/16 种。");
            player.sendMessage("§a有序尘埃：§7数量 1024 与种类 16 两项恰好达标。");
            player.sendMessage("§e无序尘埃：§7任意一项超出。");
            player.sendMessage("§7输入区物品会被整组吸收。");
        }
    }

    private void roll(BlockMenu menu) {
        int[] used = new int[input.length];
        Set<Integer> amounts = new HashSet<>();
        ItemStack first = menu.getItemInSlot(input[0]);
        boolean same = true;
        int filled = 0;
        for (int i = 0; i < input.length; i++) {
            ItemStack stack = menu.getItemInSlot(input[i]);
            if (empty(stack)) continue;
            filled++;
            used[i] = stack.getAmount();
            amounts.add(used[i]);
            if (first == null || empty(first) || !first.isSimilar(stack)) same = false;
        }
        if (filled < input.length) {
            stoneWaiting(menu, filled);
            return;
        }
        boolean orderedReady = same && amounts.size() == input.length;
        // Requested behaviour (high-version-like, no probability): ordered when the exact
        // conditions hold, otherwise unordered dust is produced every time.
        if (process(menu, used, orderedReady ? ordered : unordered)) stoneProduced(menu, orderedReady);
        else stoneBlocked(menu);
    }

    private void absorb(BlockMenu menu) {
        boolean any = false;
        for (int slot : input) {
            if (!empty(menu.getItemInSlot(slot))) { any = true; break; }
        }
        if (!any) return;
        Batch batch = new Batch(menu.getBlock());
        boolean changed = false;
        int[] none = new int[input.length];
        scan:
        for (int i = 0; i < input.length; i++) {
            while (true) {
                ItemStack stack = menu.getItemInSlot(input[i]);
                if (empty(stack)) break;
                if (batch.total >= AMOUNT_LIMIT && batch.types.size() >= TYPE_LIMIT) {
                    ItemStack product = batch.total == AMOUNT_LIMIT && batch.types.size() == TYPE_LIMIT ? ordered : unordered;
                    if (!process(menu, none, product)) break scan;
                    batch.total = 0;
                    batch.types.clear();
                    changed = true;
                    continue;
                }
                int amount = stack.getAmount();
                int total = Math.min(AMOUNT_CAP, batch.total + amount);
                Set<String> types = new LinkedHashSet<>(batch.types);
                if (types.size() <= TYPE_LIMIT) types.add(identity(stack));
                if (total >= AMOUNT_LIMIT && types.size() >= TYPE_LIMIT) {
                    // Batch complete; the next iteration emits it (requires output room) and then
                    // starts a fresh batch instead of absorbing more input into a finished state.
                    batch.total = total;
                    batch.types = types;
                    changed = true;
                    continue;
                }
                if (!space(menu, ordered) && !space(menu, unordered)) break scan;
                int[] used = new int[input.length];
                used[i] = amount;
                consume(menu, used);
                batch.total = total;
                batch.types = types;
                changed = true;
            }
        }
        if (changed) {
            BlockStorage.addBlockInfo(menu.getBlock(), PROGRESS, batch.total + ":" + String.join(":", batch.types));
            renderDirt(menu, batch.total, batch.types.size());
        }
    }

    private void stoneWaiting(BlockMenu menu, int filled) {
        setPane(menu, STONE_STATUS, 14, "&c等待输入 &7· &e" + filled + "&7/" + input.length + " 格",
            "&7填满 " + input.length + " 格输入区后自动工作",
            "&a有序：&7同种物品且各格数量互不相同",
            "&e无序：&7其余情况 100% 产出无序尘埃",
            "&b点击查看说明");
    }

    private void stoneBlocked(BlockMenu menu) {
        setPane(menu, STONE_STATUS, 1, "&6输出区已满 &7· 等待空间",
            "&7输入已保留，未消耗",
            "&7请取出输出区成品",
            "&b点击查看说明");
    }

    private void stoneProduced(BlockMenu menu, boolean orderedReady) {
        if (orderedReady) {
            setPane(menu, STONE_STATUS, 5, "&a已产出 &7· &a有序尘埃",
                "&7输入已消耗，成品进入输出区",
                "&b点击查看说明");
        } else {
            setPane(menu, STONE_STATUS, 4, "&e已产出 &7· &e无序尘埃 &7(100%)",
                "&7输入已消耗，成品进入输出区",
                "&b点击查看说明");
        }
    }

    private void renderDirt(BlockMenu menu, int total, int kinds) {
        int clamped = Math.max(0, Math.min(AMOUNT_LIMIT, total));
        int clampedKinds = Math.max(0, Math.min(TYPE_LIMIT, kinds));
        boolean complete = total >= AMOUNT_LIMIT && kinds >= TYPE_LIMIT;
        boolean orderedReady = total == AMOUNT_LIMIT && kinds == TYPE_LIMIT;
        int color;
        String name;
        if (total <= 0 && kinds <= 0) {
            color = 14;
            name = "&c待机 &7· 等待输入";
        } else if (complete && !space(menu, orderedReady ? ordered : unordered)) {
            color = 1;
            name = "&6已达标 &7· 等待输出空间";
        } else if (orderedReady) {
            color = 5;
            name = "&a已达标 &7· 有序尘埃";
        } else if (complete) {
            color = 1;
            name = "&6已超限 &7· 无序尘埃";
        } else {
            color = 4;
            name = "&e累积中 &7· &e" + total + "&7/1024 件 &e" + kinds + "&7/16 种";
        }
        setPane(menu, DIRT_STATUS, color, name,
            "&7数量 &e" + total + "&7/1024 &8| &7种类 &e" + kinds + "&7/16",
            "&a有序：&7两项恰好达标（1024 件且 16 种）",
            "&6无序：&7任意一项超出",
            "&7输入区物品会被整组吸收",
            "&b点击查看详细进度");
        int filled = clamped * PROGRESS_BAR.length / AMOUNT_LIMIT;
        for (int i = 0; i < PROGRESS_BAR.length; i++) {
            boolean on = i < filled;
            setPane(menu, PROGRESS_BAR[i], on ? 5 : 7, on ? "&a■" : "&8■",
                "&7累计 &e" + clamped + "&7/1024 件 &8| &e" + clampedKinds + "&7/16 种");
        }
    }

    private static void setPane(BlockMenu menu, int slot, int color, String name, String... lore) {
        ItemStack item = pane(color, name, lore);
        ItemStack old = menu.getItemInSlot(slot);
        if (old != null && old.isSimilar(item)) return;
        menu.replaceExistingItem(slot, item);
    }

    private boolean space(BlockMenu menu, ItemStack product) {
        if (product == null) return false;
        for (int slot : outputs()) {
            ItemStack old = menu.getItemInSlot(slot);
            if (empty(old)) return true;
            if (old.isSimilar(product) && old.getAmount() < old.getMaxStackSize()) return true;
        }
        return false;
    }

    private boolean orderedReady(BlockMenu menu) {
        ItemStack first = menu.getItemInSlot(input[0]);
        if (empty(first)) return false;
        Set<Integer> amounts = new HashSet<>();
        for (int slot : input) {
            ItemStack stack = menu.getItemInSlot(slot);
            if (empty(stack) || !first.isSimilar(stack)) return false;
            amounts.add(stack.getAmount());
        }
        return amounts.size() == input.length;
    }

    private ItemStack helpItem() {
        if (stone) {
            return labeled(Material.BOOK, "&b使用说明 · 石型",
                "&7输入区：3×6 共 18 格",
                "&7填满 18 格后整批消耗",
                "&a有序：&7同种物品且 18 格数量互不相同 → 有序尘埃",
                "&e无序：&7其余情况 100% 产出无序尘埃",
                "&7输出区空间不足时不会消耗输入",
                "&b点击状态面板可查看当前状态");
        }
        return labeled(Material.BOOK, "&b使用说明 · 土型",
            "&7输入区物品会被整组吸收",
            "&7累计数量 1024、种类 16",
            "&a有序：&7两项恰好达标（数量=1024 且 种类=16）",
            "&e无序：&7任意一项超出 → 产出无序尘埃",
            "&7进度条位于下方 36-44 格",
            "&b点击状态面板可查看当前进度");
    }

    private static String identity(ItemStack stack) {
        // Durable 1.12 identity; enum and CraftMeta hash codes may change on restart.
        SlimefunItem sf = SlimefunItem.getByItem(stack);
        String key = sf == null ? stack.getType().name() + "/" + stack.getDurability() : "sf/" + sf.getId();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(key.getBytes(StandardCharsets.UTF_8));
    }

    private static final class Batch {
        int total;
        Set<String> types = new LinkedHashSet<>();
        Batch(Block block) {
            String data = BlockStorage.getBlockInfo(block, PROGRESS);
            if (data == null || data.isEmpty()) return;
            String[] parts = data.split(":");
            try {
                total = Math.max(0, Math.min(AMOUNT_CAP, Integer.parseInt(parts[0])));
            } catch (NumberFormatException ignored) {
                total = 0;
                return;
            }
            for (int i = 1; i < parts.length && types.size() <= TYPE_LIMIT; i++) types.add(parts[i]);
        }
    }
}
