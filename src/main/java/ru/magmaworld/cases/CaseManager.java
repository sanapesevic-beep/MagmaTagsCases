package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class CaseManager {

    private final MagmaCases plugin;
    private final List<String> groupHierarchy = List.of(
            "spark", "ember", "pyro", "aether", "void", "chrono", "inferno", "magma"
    );

    public static class RewardEntry {
        public final String display;
        public final ItemStack icon;
        public final double weight;
        public final Runnable action;

        public RewardEntry(String display, ItemStack icon, double weight, Runnable action) {
            this.display = display;
            this.icon = icon;
            this.weight = weight;
            this.action = action;
        }

        public double weight() {
            return weight;
        }
    }

    public CaseManager(MagmaCases plugin) {
        this.plugin = plugin;
    }

    public List<RewardEntry> buildPool(Player player, String type) {
        List<RewardEntry> pool = new ArrayList<>();
        String cleanType = type.toLowerCase(Locale.ROOT);

        if ("free".equals(cleanType)) {
            for (DataManager.FreeRewardItem fri : plugin.getDataManager().getFreeRewards()) {
                ItemStack item = fri.item();
                if (item == null || item.getType() == Material.AIR) continue;
                ItemStack clone = item.clone();
                String ruName = MaterialUtil.getRussianName(clone);
                pool.add(new RewardEntry("&f" + ruName, clone, fri.chance(), () -> {
                    HashMap<Integer, ItemStack> left = player.getInventory().addItem(clone.clone());
                    for (ItemStack drop : left.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    }
                    broadcastWin(player, "free", "&f" + ruName);
                }));
            }
            return pool;
        }

        if ("donate".equals(cleanType)) {
            ConfigurationSection sec = plugin.getConfig().getConfigurationSection("cases.donate.rewards");
            List> durations = plugin.getConfig().getMapList("donate-durations");
            if (sec != null && !durations.isEmpty()) {
                for (String key : sec.getKeys(false)) {
                    String group = sec.getString(key + ".group", key).toLowerCase(Locale.ROOT);
                    String display = sec.getString(key + ".display", key);
                    double chance = sec.getDouble(key + ".chance", 10.0);
                    Material mat = Material.matchMaterial(sec.getString(key + ".material", "NETHER_STAR"));
                    if (mat == null) mat = Material.NETHER_STAR;

                    ItemStack icon = createIcon(mat, display);
                    pool.add(new RewardEntry(display, icon, chance, () -> {
                        int currentRank = getPlayerRankIndex(player);
                        int wonRank = groupHierarchy.indexOf(group);

                        if (currentRank != -1 && wonRank != -1 && wonRank <= currentRank) {
                            int compAmount = plugin.getConfig().getInt("settings.donate-compensation", 100);
                            String compCmd = plugin.getConfig()
                                    .getString("settings.compensation-command", "p give %player% %amount%")
                                    .replace("%player%", player.getName())
                                    .replace("%amount%", String.valueOf(compAmount));
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), compCmd);
                            player.sendMessage(TextUtil.color("&#FFAA00▶ &fУ вас уже есть эта привилегия или выше! Начислено &#55AAFF" + compAmount + " &fмагмустиков."));
                            broadcastWin(player, "donate", display + " &7(компенсация " + compAmount + ")");
                        } else {
                            Map<?, ?> chosenDur = pickRandomDuration(durations);
                            String durName = String.valueOf(chosenDur.get("name"));
                            String cmd = String.valueOf(chosenDur.get("command"))
                                    .replace("%player%", player.getName())
                                    .replace("%group%", group);
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                            broadcastWin(player, "donate", display + " &f(" + durName + ")");
                        }
                    }));
                }
            }
            return pool;
        }

        if ("magmustik".equals(cleanType)) {
            String baseCmd = plugin.getConfig().getString("cases.magmustik.command", "p give %player% %amount%");
            ConfigurationSection sec = plugin.getConfig().getConfigurationSection("cases.magmustik.rewards");
            if (sec != null) {
                for (String key : sec.getKeys(false)) {
                    int amount = sec.getInt(key + ".amount", 10);
                    String display = sec.getString(key + ".display", String.valueOf(amount));
                    double chance = sec.getDouble(key + ".chance", 10.0);
                    ItemStack icon = createIcon(Material.MAGMA_CREAM, display);

                    pool.add(new RewardEntry(display, icon, chance, () -> {
                        String cmd = baseCmd.replace("%player%", player.getName())
                                .replace("%amount%", String.valueOf(amount));
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                        broadcastWin(player, "magmustik", display);
                    }));
                }
            } else {
                List> list = plugin.getConfig().getMapList("cases.magmustik.rewards");
                for (Map<?, ?> map : list) {
                    int amount = parseIntSafe(map.get("amount"), 10);
                    String display = String.valueOf(map.get("display"));
                    double chance = parseDoubleSafe(map.get("chance"), 10.0);
                    ItemStack icon = createIcon(Material.MAGMA_CREAM, display);

                    pool.add(new RewardEntry(display, icon, chance, () -> {
                        String cmd = baseCmd.replace("%player%", player.getName())
                                .replace("%amount%", String.valueOf(amount));
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                        broadcastWin(player, "magmustik", display);
                    }));
                }
            }
            return pool;
        }

        if ("titles".equals(cleanType)) {
            for (DataManager.TitleData title : plugin.getDataManager().getTitles().values()) {
                ItemStack icon = createIcon(Material.NAME_TAG, title.display());
                pool.add(new RewardEntry(title.display(), icon, title.chance(), () -> {
                    boolean alreadyHad = plugin.getDataManager().hasTitle(player.getUniqueId(), title.id());
                    plugin.getDataManager().unlockTitle(player.getUniqueId(), title.id());
                    if (alreadyHad) {
                        int compAmount = plugin.getConfig().getInt("settings.duplicate-title-compensation", 50);
                        if (compAmount > 0) {
                            String compCmd = plugin.getConfig()
                                    .getString("settings.compensation-command", "p give %player% %amount%")
                                    .replace("%player%", player.getName())
                                    .replace("%amount%", String.valueOf(compAmount));
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), compCmd);
                            player.sendMessage(TextUtil.color("&#FFAA00▶ &fПовторный титул " + title.display() + "&f! Начислена компенсация: &#55AAFF" + compAmount + " &fмагмустиков."));
                        }
                        broadcastWin(player, "titles", title.display() + " &7(повтор)");
                    } else {
                        broadcastWin(player, "titles", title.display());
                    }
                }));
            }
        }

        return pool;
    }

    private int parseIntSafe(Object raw, int def) {
        if (raw == null) return def;
        try {
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private double parseDoubleSafe(Object raw, double def) {
        if (raw == null) return def;
        try {
            return Double.parseDouble(String.valueOf(raw).trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private int getPlayerRankIndex(Player player) {
        for (int i = groupHierarchy.size() - 1; i >= 0; i--) {
            if (player.hasPermission("group." + groupHierarchy.get(i))) {
                return i;
            }
        }
        return -1;
    }

    public RewardEntry pickWeighted(List<RewardEntry> pool) {
        double totalWeight = 0;
        for (RewardEntry entry : pool) {
            totalWeight += entry.weight();
        }
        if (totalWeight <= 0) return pool.get(0);
        double r = ThreadLocalRandom.current().nextDouble(totalWeight);
        double current = 0;
        for (RewardEntry entry : pool) {
            current += entry.weight();
            if (r <= current) return entry;
        }
        return pool.get(pool.size() - 1);
    }

    private Map<?, ?> pickRandomDuration(List> durations) {
        double total = 0;
        for (Map<?, ?> d : durations) {
            total += parseDoubleSafe(d.get("weight"), 1.0);
        }
        double r = ThreadLocalRandom.current().nextDouble(total);
        double cur = 0;
        for (Map<?, ?> d : durations) {
            cur += parseDoubleSafe(d.get("weight"), 1.0);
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
