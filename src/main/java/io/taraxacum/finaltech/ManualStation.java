package io.taraxacum.finaltech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import io.github.thebusybiscuit.slimefun4.implementation.Slimefun;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunGadget;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunMachine;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The legacy core stores machine recipes in alternating input/output arrays. */
final class ManualStation extends Station {
    private static final String[] DUSTS = {"IRON", "GOLD", "COPPER", "TIN", "ZINC", "ALUMINUM", "MAGNESIUM", "LEAD", "SILVER"};
    private final String source;
    ManualStation(String source) {
        super(GRID, "&e左侧放料 → 点击加工 → 右侧取出");
        this.source = source;
    }

    @Override void operate(BlockMenu menu, Player p) {
        if (!craft(menu, p)) p.sendMessage("§7没有匹配的配方，请检查种类、位置与数量。");
    }

    private boolean craft(BlockMenu menu, Player p) {
        if (source.equals("GOLD_PAN") || source.equals("ORE_WASHER")) return panOrWash(menu, p);
        if (source.equals("HEATED_PRESSURE_CHAMBER") || source.equals("ANCIENT_ALTAR")) {
            RecipeType type = source.equals("ANCIENT_ALTAR") ? RecipeType.ANCIENT_ALTAR : RecipeType.HEATED_PRESSURE_CHAMBER;
            for (SlimefunItem candidate : Slimefun.getRegistry().getEnabledSlimefunItems()) {
                if (candidate.toLegacy().getRecipeType() == type.toLegacy() && !candidate.isHidden()
                    && tryRecipe(menu, p, candidate.getRecipe(), new ItemStack[]{candidate.getRecipeOutput()}, true)) return true;
            }
            return false;
        }
        SlimefunItem machine = SlimefunItem.getById(source);
        if (machine == null || machine.isDisabled()) return false;
        List<ItemStack[]> recipes;
        if (machine.toLegacy() instanceof SlimefunMachine) recipes = ((SlimefunMachine) machine.toLegacy()).getRecipes();
        else if (machine.toLegacy() instanceof SlimefunGadget) recipes = ((SlimefunGadget) machine.toLegacy()).getRecipes();
        else return false;
        boolean shaped = source.equals("ENHANCED_CRAFTING_TABLE") || source.equals("ARMOR_FORGE") || source.equals("MAGIC_WORKBENCH");
        for (int i = 0; i + 1 < recipes.size(); i += 2) {
            if (tryRecipe(menu, p, recipes.get(i), recipes.get(i + 1), shaped)) return true;
        }
        return false;
    }

    static boolean matches(ItemStack required, ItemStack actual) {
        if (empty(required) || empty(actual)) return false;
        if (required.isSimilar(actual)) return true;
        if (required.hasItemMeta()) return false;
        String card;
        switch (required.getType()) {
            case WATER_BUCKET: card = "WATER"; break;
            case MILK_BUCKET: card = "MILK"; break;
            case LAVA_BUCKET: card = "LAVA"; break;
            case FLINT_AND_STEEL:
                if (required.getDurability() != 0) return false;
                card = "FLINT_AND_STEEL";
                break;
            default: return false;
        }
        ItemStack token = sf("_FINALTECH_" + card + "_CARD");
        return token != null && token.isSimilar(actual);
    }

    private boolean tryRecipe(BlockMenu menu, Player player, ItemStack[] cost, ItemStack[] results, boolean shaped) {
        if (cost == null || cost.length > input.length || results == null || results.length == 0) return false;
        int[] used = new int[input.length];
        boolean any = false;
        for (int i = 0; i < cost.length; i++) {
            ItemStack ingredient = cost[i];
            if (empty(ingredient)) continue;
            any = true;
            int left = ingredient.getAmount();
            for (int j = 0; j < input.length && left > 0; j++) {
                if (shaped && j != i) continue;
                ItemStack stack = menu.getItemInSlot(input[j]);
                if (!matches(ingredient, stack)) continue;
                // A replacement card cannot pay for its own enhanced-table recipe.
                if (!ingredient.isSimilar(stack) && results.length == 1 && stack.isSimilar(results[0])) continue;
                int n = Math.min(stack.getAmount() - used[j], left);
                left -= n;
                used[j] += n;
            }
            if (left != 0) return false;
        }
        if (!any) return false;
        for (int i = 0; i < input.length; i++) {
            if (used[i] == 0 && !empty(menu.getItemInSlot(input[i]))) return false;
        }
        return finish(menu, player, used, results);
    }

    private boolean finish(BlockMenu menu, Player p, int[] used, ItemStack... result) {
        for (ItemStack out : result) {
            if (empty(out)) return false;
            SlimefunItem item = SlimefunItem.getByItem(out);
            if (item != null && !item.canUse(p, true)) return true;
        }
        if (!process(menu, used, result)) p.sendMessage("§c输出区空间不足。");
        return true;
    }

    private static ItemStack sf(String id) {
        SlimefunItem item = SlimefunItem.getById(id);
        return item == null || item.isDisabled() ? null : item.getItem();
    }

    private boolean panOrWash(BlockMenu menu, Player p) {
        int[] used = new int[input.length];
        for (int i = 0; i < input.length; i++) {
            ItemStack stack = menu.getItemInSlot(input[i]);
            if (empty(stack)) continue;
            used[i] = 1;
            ThreadLocalRandom random = ThreadLocalRandom.current();
            if (source.equals("GOLD_PAN")) {
                int roll = random.nextInt(100);
                if (new ItemStack(Material.GRAVEL).isSimilar(stack)) {
                    return finish(menu, p, used, roll < 40 ? new ItemStack(Material.FLINT) : roll < 60 ? new ItemStack(Material.CLAY_BALL)
                        : roll < 95 ? sf("SIFTED_ORE") : new ItemStack(Material.IRON_NUGGET));
                }
                if (new ItemStack(Material.SOUL_SAND).isSimilar(stack)) {
                    return finish(menu, p, used, new ItemStack(roll < 50 ? Material.QUARTZ : roll < 80 ? Material.GOLD_NUGGET : Material.NETHER_STALK));
                }
            } else {
                if (matches(sf("SIFTED_ORE"), stack)) return finish(menu, p, used, sf(DUSTS[random.nextInt(DUSTS.length)] + "_DUST"), sf("STONE_CHUNK"));
                if (matches(sf("PULVERIZED_ORE"), stack)) return finish(menu, p, used, sf("PURE_ORE_CLUSTER"));
                if (new ItemStack(Material.SAND).isSimilar(stack) && stack.getAmount() >= 2) {
                    used[i] = 2;
                    return finish(menu, p, used, sf("SALT"));
                }
            }
            used[i] = 0;
        }
        return false;
    }
}
