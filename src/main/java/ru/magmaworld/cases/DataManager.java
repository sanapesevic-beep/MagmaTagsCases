package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class DataManager {

    private final MagmaCases plugin;
    private File dataFile;
    private FileConfiguration dataConfig;

    private final Map<String, Location> caseBlocks = new HashMap<>();
    private final List<FreeRewardItem> freeRewards = new ArrayList<>();
    private final Map<String, TitleData> titles = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> unlockedTitles = new HashMap<>();
    private final Map<UUID, String> activeTitles = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> virtualKeys = new HashMap<>();

    public record TitleData(String id, String display, double chance) {}
    public record FreeRewardItem(ItemStack item, double chance) {}

    public DataManager(MagmaCases plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                plugin.getDataFolder().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        caseBlocks.clear();
        ConfigurationSection blocksSec = dataConfig.getConfigurationSection("blocks");
        if (blocksSec != null) {
            for (String type : blocksSec.getKeys(false)) {
                String worldName = blocksSec.getString(type + ".world");
                World world = worldName != null ? Bukkit.getWorld(worldName) : null;
                if (world != null) {
                    caseBlocks.put(type.toLowerCase(Locale.ROOT), new Location(world,
                            blocksSec.getDouble(type + ".x"),
                            blocksSec.getDouble(type + ".y"),
                            blocksSec.getDouble(type + ".z")));
                }
            }
        }

        freeRewards.clear();
        ConfigurationSection freeSec = dataConfig.getConfigurationSection("free-rewards");
        if (freeSec != null) {
            for (String key : freeSec.getKeys(false)) {
                ItemStack item = freeSec.getItemStack(key + ".item");
                double chance = freeSec.getDouble(key + ".chance", 10.0);
                if (item != null) {
                    freeRewards.add(new FreeRewardItem(item, chance));
                }
            }
        }

        titles.clear();
        ConfigurationSection titlesSec = dataConfig.getConfigurationSection("titles");
        if (titlesSec != null) {
            for (String id : titlesSec.getKeys(false)) {
                String display = titlesSec.getString(id + ".display", id);
                double chance = titlesSec.getDouble(id + ".chance", 10.0);
                titles.put(id.toLowerCase(Locale.ROOT), new TitleData(id.toLowerCase(Locale.ROOT), display, chance));
            }
        }

        unlockedTitles.clear();
        activeTitles.clear();
        virtualKeys.clear();
        ConfigurationSection playersSec = dataConfig.getConfigurationSection("players");
        if (playersSec != null) {
            for (String uuidStr : playersSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    unlockedTitles.put(uuid, new HashSet<>(playersSec.getStringList(uuidStr + ".unlocked")));
                    String active = playersSec.getString(uuidStr + ".active");
                    if (active != null && !active.isEmpty()) {
                        activeTitles.put(uuid, active.toLowerCase(Locale.ROOT));
                    }
                    ConfigurationSection keysSec = playersSec.getConfigurationSection(uuidStr + ".keys");
                    if (keysSec != null) {
                        Map<String, Integer> map = new HashMap<>();
                        for (String kType : keysSec.getKeys(false)) {
                            map.put(kType.toLowerCase(Locale.ROOT), keysSec.getInt(kType));
                        }
                        virtualKeys.put(uuid, map);
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        dataConfig.set("blocks", null);
        for (Map.Entry<String, Location> entry : caseBlocks.entrySet()) {
            Location loc = entry.getValue();
            if (loc.getWorld() != null) {
                String path = "blocks." + entry.getKey();
                dataConfig.set(path + ".world", loc.getWorld().getName());
                dataConfig.set(path + ".x", loc.getBlockX());
                dataConfig.set(path + ".y", loc.getBlockY());
                dataConfig.set(path + ".z", loc.getBlockZ());
            }
        }

        dataConfig.set("free-rewards", null);
        for (int i = 0; i < freeRewards.size(); i++) {
            FreeRewardItem fri = freeRewards.get(i);
            dataConfig.set("free-rewards." + i + ".item", fri.item());
            dataConfig.set("free-rewards." + i + ".chance", fri.chance());
        }

        dataConfig.set("titles", null);
        for (TitleData title : titles.values()) {
            String path = "titles." + title.id();
            dataConfig.set(path + ".display", title.display());
            dataConfig.set(path + ".chance", title.chance());
        }

        dataConfig.set("players", null);
        Set<UUID> allPlayers = new HashSet<>(unlockedTitles.keySet());
        allPlayers.addAll(activeTitles.keySet());
        allPlayers.addAll(virtualKeys.keySet());
        for (UUID uuid : allPlayers) {
            String path = "players." + uuid;
            Set<String> unlocked = unlockedTitles.getOrDefault(uuid, Collections.emptySet());
            dataConfig.set(path + ".unlocked", new ArrayList<>(unlocked));
            if (activeTitles.containsKey(uuid)) {
                dataConfig.set(path + ".active", activeTitles.get(uuid));
            }
            Map<String, Integer> keysMap = virtualKeys.get(uuid);
            if (keysMap != null) {
                for (Map.Entry<String, Integer> kEntry : keysMap.entrySet()) {
                    if (kEntry.getValue() > 0) {
                        dataConfig.set(path + ".keys." + kEntry.getKey(), kEntry.getValue());
                    }
                }
            }
        }

        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public Map<String, Location> getCaseBlocks() {
        return Collections.unmodifiableMap(caseBlocks);
    }

    public void setCaseBlock(String type, Location loc) {
        Location blockLoc = loc.getBlock().getLocation();
        String cleanType = type.toLowerCase(Locale.ROOT);
        caseBlocks.put(cleanType, blockLoc);
        save();
        if (plugin.getAnimationManager() != null) {
            plugin.getAnimationManager().spawnOrUpdateCaseHologram(cleanType, blockLoc);
        }
    }

    public String getCaseTypeByLocation(Location loc) {
        Location blockLoc = loc.getBlock().getLocation();
        for (Map.Entry<String, Location> entry : caseBlocks.entrySet()) {
            if (entry.getValue().equals(blockLoc)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public Location getCaseLocation(String type) {
        return caseBlocks.get(type.toLowerCase(Locale.ROOT));
    }

    public List<FreeRewardItem> getFreeRewards() {
        return freeRewards;
    }

    public void setFreeRewards(List<FreeRewardItem> items) {
        freeRewards.clear();
        freeRewards.addAll(items);
        save();
    }

    public int getVirtualKeys(UUID uuid, String type) {
        return virtualKeys.getOrDefault(uuid, Collections.emptyMap()).getOrDefault(type.toLowerCase(Locale.ROOT), 0);
    }

    public void addVirtualKeys(UUID uuid, String type, int amount) {
        String cleanType = type.toLowerCase(Locale.ROOT);
        Map<String, Integer> map = virtualKeys.computeIfAbsent(uuid, k -> new HashMap<>());
        map.put(cleanType, Math.max(0, map.getOrDefault(cleanType, 0) + amount));
        save();
    }

    public boolean consumeVirtualKey(UUID uuid, String type) {
        String cleanType = type.toLowerCase(Locale.ROOT);
        int current = getVirtualKeys(uuid, cleanType);
        if (current <= 0) return false;
        virtualKeys.get(uuid).put(cleanType, current - 1);
        save();
        return true;
    }

    public Map<String, TitleData> getTitles() {
        return titles;
    }

    public void addTitle(String id, String display, double chance) {
        titles.put(id.toLowerCase(Locale.ROOT), new TitleData(id.toLowerCase(Locale.ROOT), display, chance));
        save();
    }

    public boolean setTitleChance(String id, double chance) {
        String cleanId = id.toLowerCase(Locale.ROOT);
        TitleData old = titles.get(cleanId);
        if (old == null) return false;
        double clamped = Math.max(0.0, Math.min(100.0, chance));
        titles.put(cleanId, new TitleData(old.id(), old.display(), clamped));
        save();
        return true;
    }

    public boolean removeTitle(String id) {
        String cleanId = id.toLowerCase(Locale.ROOT);
        boolean removed = titles.remove(cleanId) != null;
        if (removed) {
            for (UUID uuid : unlockedTitles.keySet()) {
                unlockedTitles.get(uuid).remove(cleanId);
            }
            for (UUID uuid : new HashSet<>(activeTitles.keySet())) {
                if (cleanId.equals(activeTitles.get(uuid))) {
                    setActiveTitle(uuid, null);
                }
            }
            save();
        }
        return removed;
    }

    public boolean hasTitle(UUID uuid, String titleId) {
        return unlockedTitles.getOrDefault(uuid, Collections.emptySet()).contains(titleId.toLowerCase(Locale.ROOT));
    }

    public void unlockTitle(UUID uuid, String titleId) {
        unlockedTitles.computeIfAbsent(uuid, k -> new HashSet<>()).add(titleId.toLowerCase(Locale.ROOT));
        save();
    }

    public boolean takeTitle(UUID uuid, String titleId) {
        String cleanId = titleId.toLowerCase(Locale.ROOT);
        Set<String> set = unlockedTitles.get(uuid);
        boolean had = set != null && set.remove(cleanId);
        if (cleanId.equals(activeTitles.get(uuid))) {
            setActiveTitle(uuid, null);
        }
        if (had) save();
        return had;
    }

    public String getActiveTitleId(UUID uuid) {
        return activeTitles.get(uuid);
    }

    public void setActiveTitle(UUID uuid, String titleId) {
        String playerName = Bukkit.getOfflinePlayer(uuid).getName();
        boolean lpEnabled = Bukkit.getPluginManager().isPluginEnabled("LuckPerms");

        if (titleId == null) {
            activeTitles.remove(uuid);
            if (playerName != null && lpEnabled) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + playerName + " meta removesuffix 100");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + playerName + " meta clearsuffix");
            }
        } else {
            String cleanId = titleId.toLowerCase(Locale.ROOT);
            activeTitles.put(uuid, cleanId);
            TitleData data = titles.get(cleanId);
            if (data != null && playerName != null && lpEnabled) {
                String lpSuffix = TextUtil.toLegacy(" " + data.display()).replace('§', '&');
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "lp user " + playerName + " meta removesuffix 100");
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "lp user " + playerName + " meta setsuffix 100 \"" + lpSuffix + "\"");
            }
        }
        save();
    }
}
