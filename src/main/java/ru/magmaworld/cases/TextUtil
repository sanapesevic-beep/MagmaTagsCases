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
    private final List<ItemStack> freeRewards = new ArrayList<>();
    private final Map<String, TitleData> titles = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> unlockedTitles = new HashMap<>();
    private final Map<UUID, String> activeTitles = new HashMap<>();

    public record TitleData(String id, String display, double chance) {}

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

        // 1. Загрузка блоков кейсов
        caseBlocks.clear();
        ConfigurationSection blocksSec = dataConfig.getConfigurationSection("blocks");
        if (blocksSec != null) {
            for (String type : blocksSec.getKeys(false)) {
                String worldName = blocksSec.getString(type + ".world");
                World world = worldName != null ? Bukkit.getWorld(worldName) : null;
                if (world != null) {
                    double x = blocksSec.getDouble(type + ".x");
                    double y = blocksSec.getDouble(type + ".y");
                    double z = blocksSec.getDouble(type + ".z");
                    caseBlocks.put(type.toLowerCase(), new Location(world, x, y, z));
                }
            }
        }

        // 2. Загрузка лута для Free-кейса
        freeRewards.clear();
        List<?> rawItems = dataConfig.getList("free-rewards");
        if (rawItems != null) {
            for (Object obj : rawItems) {
                if (obj instanceof ItemStack item) {
                    freeRewards.add(item);
                }
            }
        }

        // 3. Загрузка титулов
        titles.clear();
        ConfigurationSection titlesSec = dataConfig.getConfigurationSection("titles");
        if (titlesSec != null) {
            for (String id : titlesSec.getKeys(false)) {
                String display = titlesSec.getString(id + ".display", id);
                double chance = titlesSec.getDouble(id + ".chance", 10.0);
                titles.put(id.toLowerCase(), new TitleData(id.toLowerCase(), display, chance));
            }
        }

        // 4. Загрузка открытых и активных титулов игроков
        unlockedTitles.clear();
        activeTitles.clear();
        ConfigurationSection playersSec = dataConfig.getConfigurationSection("players");
        if (playersSec != null) {
            for (String uuidStr : playersSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    List<String> list = playersSec.getStringList(uuidStr + ".unlocked");
                    unlockedTitles.put(uuid, new HashSet<>(list));
                    String active = playersSec.getString(uuidStr + ".active");
                    if (active != null && !active.isEmpty()) {
                        activeTitles.put(uuid, active);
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

        dataConfig.set("free-rewards", freeRewards);

        dataConfig.set("titles", null);
        for (TitleData title : titles.values()) {
            String path = "titles." + title.id();
            dataConfig.set(path + ".display", title.display());
            dataConfig.set(path + ".chance", title.chance());
        }

        dataConfig.set("players", null);
        Set<UUID> allPlayers = new HashSet<>(unlockedTitles.keySet());
        allPlayers.addAll(activeTitles.keySet());
        for (UUID uuid : allPlayers) {
            String path = "players." + uuid;
            Set<String> unlocked = unlockedTitles.getOrDefault(uuid, Collections.emptySet());
            dataConfig.set(path + ".unlocked", new ArrayList<>(unlocked));
            if (activeTitles.containsKey(uuid)) {
                dataConfig.set(path + ".active", activeTitles.get(uuid));
            }
        }

        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void setCaseBlock(String type, Location loc) {
        caseBlocks.put(type.toLowerCase(), loc.getBlock().getLocation());
        save();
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
        return caseBlocks.get(type.toLowerCase());
    }

    public List<ItemStack> getFreeRewards() {
        return freeRewards;
    }

    public void setFreeRewards(List<ItemStack> items) {
        freeRewards.clear();
        freeRewards.addAll(items);
        save();
    }

    public Map<String, TitleData> getTitles() {
        return titles;
    }

    public void addTitle(String id, String display, double chance) {
        titles.put(id.toLowerCase(), new TitleData(id.toLowerCase(), display, chance));
        save();
    }

    public boolean removeTitle(String id) {
        boolean removed = titles.remove(id.toLowerCase()) != null;
        if (removed) save();
        return removed;
    }

    public boolean hasTitle(UUID uuid, String titleId) {
        return unlockedTitles.getOrDefault(uuid, Collections.emptySet()).contains(titleId.toLowerCase());
    }

    public void unlockTitle(UUID uuid, String titleId) {
        unlockedTitles.computeIfAbsent(uuid, k -> new HashSet<>()).add(titleId.toLowerCase());
        save();
    }

    public String getActiveTitleId(UUID uuid) {
        return activeTitles.get(uuid);
    }

    public void setActiveTitle(UUID uuid, String titleId) {
        if (titleId == null) {
            activeTitles.remove(uuid);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    "lp user " + Bukkit.getOfflinePlayer(uuid).getName() + " meta clearsuffix");
        } else {
            String cleanId = titleId.toLowerCase();
            activeTitles.put(uuid, cleanId);
            TitleData data = titles.get(cleanId);
            if (data != null && Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
                String playerName = Bukkit.getOfflinePlayer(uuid).getName();
                String suffix = TextUtil.toLegacy(" " + data.display());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "lp user " + playerName + " meta setsuffix 100 \"" + suffix + "\"");
            }
        }
        save();
    }
}
