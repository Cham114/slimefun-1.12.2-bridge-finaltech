package io.taraxacum.finaltech;

import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.entity.Player;

/** All cells except borders/status are saved by BlockMenu. Each cargo call gets a private slot order. */
final class StorageStation extends Station {
    private static final int[] CELLS = IntStream.range(0, 45).filter(i -> i != 22 && i != 44).toArray();
    private final String mode;
    StorageStation(String mode) {
        super(CELLS, hint(mode));
        this.mode = mode;
    }
    static String hint(String id) {
        if (id.startsWith("DIVIDED")) return "&e货运上两行输入，下两行输出";
        if (id.startsWith("RANDOM_ACCESS")) return "&e货运随机存入与取出";
        if (id.startsWith("RANDOM_OUTPUT")) return "&e货运顺序存入、随机取出";
        return "&e货运顺序存取";
    }
    @Override int[] transport(ItemTransportFlow flow) {
        if (mode.startsWith("DIVIDED")) return flow == ItemTransportFlow.INSERT ? IntStream.range(0, 18).toArray() : IntStream.range(27, 44).toArray();
        int[] order = CELLS.clone();
        if (mode.startsWith("RANDOM_ACCESS") || mode.startsWith("RANDOM_OUTPUT") && flow == ItemTransportFlow.WITHDRAW) {
            for (int i = order.length - 1; i > 0; i--) {
                int j = ThreadLocalRandom.current().nextInt(i + 1);
                int t = order[i]; order[i] = order[j]; order[j] = t;
            }
        }
        return order;
    }
    @Override void operate(BlockMenu menu, Player p) {
        int occupied = 0;
        for (int slot : CELLS) if (!empty(menu.getItemInSlot(slot))) occupied++;
        p.sendMessage("§e已用槽位 " + occupied + "/" + CELLS.length);
    }
}
