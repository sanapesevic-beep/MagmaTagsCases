package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class CaseManager {

    private final MagmaCases plugin;

    public record RewardEntry(String display, ItemStack icon, double weight, Runnable action) {}

    public CaseManager(MagmaCases plugin) {
        this.plugin = plugin;
    }

    public List<RewardEntry> buildPool(Player player, String type) {
        List<RewardEntry> pool = new ArrayList<>();
        String cleanType = type.toLowerCase();

        switch (cleanType) {
            case "free" -> {
                List<ItemStack> items = plugin.getDataManager().getFreeRewards();
                for (ItemStack item : items) {
                    if (item == null || item.getType() == Material.AIR) continue;
                    ItemStack clone = item.clone();
                    String name = clone.hasItemMeta() && clone.getItemMeta().hasDisplayName()
                            ? TextUtil.toLegacy(clone.getItemMeta().getDisplayName())
                            : clone.getType().name();
                    pool.add(new RewardEntry(name, clone, 10.0, () -> {
                        HashMap<Integer, ItemStack> left = player.getInventory().addItem(clone.clone());
                        left.values().forEach(drop -> player.getWorld().dropItemNaturally(player.getLocation(), drop));
                    }));
                }
            }
            case "donate" -> {
                ConfigurationSection sec = plugin.getConfig().getConfigurationSection("cases.donate.rewards");
                List<Map<?, ?>> durations = plugin.getConfig().getMapList("donate-durations");
                if (sec != null && !durations.isEmpty()) {
                    for (String key : sec.getKeys(false)) {
                        String group = sec.getString(key + ".group", key);
                        String display = sec.getString(key + ".display", key);
                        double chance = sec.getDouble(key + ".chance", 10.0);
                        Material mat = Material.matchMaterial(sec.getString(key + ".material", "NETHER_STAR"));
                        if (mat == null) mat = Material.NETHER_STAR;

                        ItemStack icon = createIcon(mat, display);

                        pool.add(new RewardEntry(display, icon, chance, () -> {
                            Map<?, ?> chosenDur = pickRandomDuration(durations);
                            String durName = String.valueOf(chosenDur.get("name"));
                            String cmd = String.valueOf(chosenDur.get("command"))
                                    .replace("%player%", player.getName())
                                    .replace("%group%", group);
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);

                            String fullPrize = display + " &f(" + durName + ")";
                            broadcastWin(player, "donate", fullPrize);
                        }));
                    }
                }
            }
            case "magmustik" -> {
                List<Map<?, ?>> list = plugin.getConfig().getMapList("cases.magmustik.rewards");
                String baseCmd = plugin.getConfig().getString("cases.magmustik.command", "p give %player% %amount%");
                for (Map<?, ?> map : list) {
                    int amount = Integer.parseInt(String.valueOf(map.get("amount")));
                    String display = String.valueOf(map.get("display"));
                    double chance = Double.parseDouble(String.valueOf(map.get("chance")));
                    ItemStack icon = createIcon(Material.MAGMA_CREAM, display);

                    pool.add(new RewardEntry(display, icon, chance, () -> {
                        String cmd = baseCmd.replace("%player%", player.getName())
                                .replace("%amount%", String.valueOf(amount));
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                        broadcastWin(player, "magmustik", display);
                    }));
                }
            }
            case "titles" -> {
                for (DataManager.TitleData title : plugin.getDataManager().getTitles().values()) {
                    ItemStack icon = createIcon(Material.NAME_TAG, title.display());
                    pool.add(new RewardEntry(title.display(), icon, title.chance(), () -> {
                        plugin.getDataManager().unlockTitle(player.getUniqueId(), title.id());
                        broadcastWin(player, "titles", title.display());
                    }));
                }
            }
        }
        return pool;
    }

    public RewardEntry pickWeighted(List<RewardEntry> pool) {
        double totalWeight = pool.stream().mapToDouble(RewardEntry::weight).sum();
        if (totalWeight <= 0) return pool.get(0);
        double r = ThreadLocalRandom.current().nextDouble(totalWeight);
        double current = 0;
        for (RewardEntry entry : pool) {
            current += entry.weight();
            if (r <= current) return entry;
        }
        return pool.get(pool.size() - 1);
    }

    private Map<?, ?> pickRandomDuration(List<Map<?, ?>> durations) {
        double total = 0;
        for (Map<?, ?> d : durations) {
            total += Double.parseDouble(String.valueOf(d.get("weight")));
        }
        double r = ThreadLocalRandom.current().nextDouble(total);
        double cur = 0;
        for (Map<?, ?> d : durations) {
            cur += Double.parseDouble(String.valueOf(d.get("weight")));
            if (r <= cur) return d;
        }
        return durations.get(0);
    }

    public void broadcastWin(Player player, String type, String prizeDisplay) {
        String caseTitle = plugin.getConfig().getString("cases." + type + ".title", type);
        String msg = plugin.getConfig().getString("messages.win-broadcast", "")
                .replace("%player%", player.getName())
                .replace("%case%", caseTitle)
                .replace("%prize%", prizeDisplay);
        if (!msg.isEmpty()) {
            Bukkit.broadcast(TextUtil.color(msg));
        }
    }

    private ItemStack createIcon(Material mat, String display) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.color(display));
            item.setItemMeta(meta);
        }
        return item;
    }
}
