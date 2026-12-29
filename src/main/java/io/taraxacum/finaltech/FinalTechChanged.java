package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.SlimefunAddon;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.core.handlers.BlockUseHandler;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class FinalTechChanged extends JavaPlugin implements SlimefunAddon {
    private static final String PREFIX = "_FINALTECH_";
    private final BedrockTable table = new BedrockTable();
    private final Map<String, SlimefunItemStack> stacks = new LinkedHashMap<>();
    private final Map<String, String[]> rows = new LinkedHashMap<>();
    private final Map<String, ItemGroup> groups = new LinkedHashMap<>();
    private RecipeType bedrock, dust;

    @Override public JavaPlugin getJavaPlugin() { return this; }
    @Override public String getBugTrackerURL() { return null; }

    @Override public void onEnable() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(getResource("recipes.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty() || line.startsWith("#")) continue;
                String[] row = line.split("\t", -1);
                String key = row[0].substring(PREFIX.length());
                if (row.length != 6 || rows.put(key, row) != null) throw new IllegalStateException(line);
                stacks.put(key, new SlimefunItemStack(row[0], legacy(row[2]), "&b" + row[1], hint(key)));
            }
        } catch (IOException e) { throw new IllegalStateException("无法加载乱序技艺配方", e); }
        group("main", "材料与初始机器", Material.REDSTONE_TORCH_ON);
        group("manual", "快捷机器", Material.WORKBENCH);
        group("storage", "储存单元", Material.CHEST);
        group("power", "供电机", Material.GLOWSTONE);
        bedrock = new RecipeType(new NamespacedKey(this, "bedrock_craft_table"), stacks.get("BEDROCK_CRAFT_TABLE"));
        dust = new RecipeType(new NamespacedKey(this, "ordered_dust_factory"), stacks.get("ORDERED_DUST_FACTORY_STONE"));
        for (String key : rows.keySet()) register(key, rows.get(key));
        getServer().getPluginManager().registerEvents(table, this);
        getLogger().info("乱序技艺：已读取 " + rows.size() + " 个项目，不合理合成台启用 " + table.recipes.size() + " 个配方");
    }

    private void group(String id, String name, Material icon) {
        groups.put(id, new ItemGroup(new NamespacedKey(this, id), Station.icon(icon, "&b乱序技艺 &8• &f" + name)));
    }

    private void register(String key, String[] row) {
        ItemStack[] grid = new ItemStack[9];
        if (!row[5].isEmpty()) {
            String[] tokens = row[5].split(" ");
            if (tokens.length != 9) throw new IllegalArgumentException("配方长度无效: " + key);
            for (int i = 0; i < 9; i++) {
                String token = tokens[i];
                if (token.equals("-")) continue;
                if (token.startsWith("$") || token.startsWith("@")) {
                    String id = (token.startsWith("@") ? PREFIX : "") + token.substring(1);
                    SlimefunItem dependency = SlimefunItem.getById(id);
                    if (dependency == null || dependency.isDisabled()) {
                        getLogger().warning("跳过 " + key + ": 缺少前置 " + id);
                        return;
                    }
                    grid[i] = dependency.getItem().clone();
                } else grid[i] = legacy(token);
            }
        }
        RecipeType type;
        switch (row[3]) {
            case "SPECIAL": type = RecipeType.MULTIBLOCK; break;
            case "ENHANCED_CRAFTING_TABLE": type = RecipeType.ENHANCED_CRAFTING_TABLE; break;
            case "BEDROCK_CRAFT_TABLE": type = bedrock; break;
            case "ORDERED_DUST_FACTORY": type = dust; break;
            default: throw new IllegalArgumentException(row[3]);
        }
        boolean manual = key.startsWith("MANUAL_") || key.equals("CRUCIBLE");
        boolean generator = key.endsWith("_GENERATOR");
        boolean storage = key.endsWith("_STORAGE_UNIT");
        ItemGroup group = groups.get(manual ? "manual" : generator ? "power" : storage ? "storage" : "main");
        SlimefunItemStack stack = stacks.get(key);
        SlimefunItem item = new SlimefunItem(group, stack, type, grid, Station.amount(stack, Integer.parseInt(row[4])));
        Station station = null;
        if (key.startsWith("ORDERED_DUST_FACTORY_")) {
            DustFactory machine = new DustFactory(key.endsWith("STONE"), stacks.get("ORDERED_DUST"), stacks.get("UNORDERED_DUST"));
            item.addItemHandler(machine.ticker());
            station = machine;
        } else if (generator) {
            PowerStation machine = new PowerStation(key);
            item.addItemHandler(machine.ticker());
            station = machine;
        } else if (storage) station = new StorageStation(key);
        else if (key.equals("MANUAL_CRAFTING_TABLE")) {
            item.addItemHandler((BlockUseHandler) event -> {
                event.cancel();
                if (item.canUse(event.getPlayer(), true)) event.getPlayer().openWorkbench(null, true);
            });
        } else if (manual) station = new ManualStation(key.replace("MANUAL_", ""));
        item.register(this);
        if (item.isDisabled()) return;
        if (station != null) station.install(item);
        if (type == bedrock) table.recipes.add(item);
        if (key.equals("BEDROCK_CRAFT_TABLE")) table.table = item;
        if (key.equals("GEARWHEEL")) {
            item.setUseableInWorkbench(true);
            ShapedRecipe recipe = new ShapedRecipe(new NamespacedKey(this, "gearwheel"), item.getRecipeOutput().clone());
            recipe.shape("ggg", "ddd", "aaa").setIngredient('g', Material.STONE, 2)
                .setIngredient('d', Material.STONE, 4).setIngredient('a', Material.STONE, 6);
            getServer().addRecipe(recipe);
        }
    }

    private static String hint(String id) {
        switch (id) {
            case "BEDROCK_CRAFT_TABLE": return "&7从下往上：磨制安山岩、錾制石砖、发射器。放料后右键石砖，出口留空。";
            case "GEARWHEEL": return "&7万恶之源 · 也可在原版工作台合成 ×4";
            case "ORDERED_DUST_FACTORY_STONE": return "&7石型：填满18格，同种物品且各格数量不同→100%有序，否则100%无序。";
            case "ORDERED_DUST_FACTORY_DIRT": return "&7土型：自动销毁投入物，累计1024件、16种，精确达标→有序，超出→无序。";
            case "ORDERED_DUST": return "&7精确满足土型条件或石型同物异量";
            case "UNORDERED_DUST": return "&7超量满足土型条件或石型混合产出";
            case "FLINT_AND_STEEL_CARD": return "&7在不合理合成台和快捷机器中代替普通打火石，每次消耗一张";
            case "MANUAL_CRAFTING_TABLE": return "&7右键打开工作台";
            case "MANUAL_ORE_WASHER": return "&7筛矿 → 九种矿粉之一 + 石块；2 沙 → 盐；粉碎矿石 → 纯矿簇";
            case "MANUAL_GOLD_PAN": return "&7砂砾或灵魂沙 → 随机淘金产物";
            default:
                if (id.endsWith("_STORAGE_UNIT")) return StorageStation.hint(id);
                if (id.endsWith("_GENERATOR")) return PowerStation.hint(id);
                if (id.endsWith("_CARD")) return "&7可在快捷机器中替代相应的桶装材料";
                return "&7左侧放料，点击中间的星，右侧取出";
        }
    }

    private static ItemStack legacy(String name) {
        switch (name) {
            case "POLISHED_GRANITE": return data(Material.STONE, 2);
            case "POLISHED_DIORITE": return data(Material.STONE, 4);
            case "POLISHED_DEEPSLATE": case "POLISHED_ANDESITE": return data(Material.STONE, 6);
            case "CHISELED_STONE_BRICKS": return data(Material.SMOOTH_BRICK, 3);
            case "REDSTONE_TORCH": return new ItemStack(Material.REDSTONE_TORCH_ON);
            case "WHEAT_SEEDS": return new ItemStack(Material.SEEDS);
            case "CRAFTING_TABLE": return new ItemStack(Material.WORKBENCH);
            case "OAK_FENCE": return new ItemStack(Material.FENCE);
            case "OAK_SLAB": return new ItemStack(Material.WOOD_STEP);
            case "OAK_TRAPDOOR": return new ItemStack(Material.TRAP_DOOR);
            case "IRON_BARS": return new ItemStack(Material.IRON_FENCE);
            case "NETHER_BRICK_FENCE": return new ItemStack(Material.NETHER_FENCE);
            case "NETHER_BRICK": return new ItemStack(Material.NETHER_BRICK_ITEM);
            case "PISTON": return new ItemStack(Material.PISTON_BASE);
            case "STICKY_PISTON": return new ItemStack(Material.PISTON_STICKY_BASE);
            case "CAULDRON": return new ItemStack(Material.CAULDRON_ITEM);
            case "BLAST_FURNACE": return new ItemStack(Material.FURNACE);
            case "ENCHANTING_TABLE": return new ItemStack(Material.ENCHANTMENT_TABLE);
            case "BLUE_STAINED_GLASS": return data(Material.STAINED_GLASS, 11);
            case "LIGHT_GRAY_STAINED_GLASS": return data(Material.STAINED_GLASS, 8);
            case "BROWN_TERRACOTTA": return data(Material.STAINED_CLAY, 12);
            case "RED_TERRACOTTA": return data(Material.STAINED_CLAY, 14);
            case "TERRACOTTA": return new ItemStack(Material.HARD_CLAY);
            default: return new ItemStack(Material.valueOf(name));
        }
    }
    private static ItemStack data(Material material, int data) { return new ItemStack(material, 1, (short) data); }
}
