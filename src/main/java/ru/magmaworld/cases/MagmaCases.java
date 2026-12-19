package ru.magmaworld.cases;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class MagmaCases extends JavaPlugin {

    private static MagmaCases instance;
    private DataManager dataManager;
    private CaseManager caseManager;
    private AnimationManager animationManager;
    private NamespacedKey keyTypeTag;
    private NamespacedKey titleIdTag;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.keyTypeTag = new NamespacedKey(this, "case_key_type");
        this.titleIdTag = new NamespacedKey(this, "gui_title_id");
        this.dataManager = new DataManager(this);
        this.animationManager = new AnimationManager(this);
        this.caseManager = new CaseManager(this);

        GuiListener guiListener = new GuiListener(this);
        getServer().getPluginManager().registerEvents(guiListener, this);

        CaseCommand commandExecutor = new CaseCommand(this, guiListener);
        if (getCommand("case") != null) {
            getCommand("case").setExecutor(commandExecutor);
            getCommand("case").setTabCompleter(commandExecutor);
        }
        if (getCommand("titles") != null) {
            getCommand("titles").setExecutor(commandExecutor);
            getCommand("titles").setTabCompleter(commandExecutor);
        }

        getServer().getScheduler().runTaskLater(this, () -> {
            dataManager.load();
            refreshCaseHolograms();
        }, 40L);
        getLogger().info("MagmaCases успешно запущен!");
    }

    @Override
    public void onDisable() {
        if (animationManager != null) {
            animationManager.cleanupAll();
        }
        if (dataManager != null) {
            dataManager.save();
        }
    }

    public void refreshCaseHolograms() {
        if (animationManager == null || dataManager == null) return;
        animationManager.clearCaseHolograms();
        dataManager.getCaseBlocks().forEach((type, loc) ->
                animationManager.spawnOrUpdateCaseHologram(type, loc));
    }

    public ItemStack createPhysicalKey(String type, int amount) {
        String cleanType = type.toLowerCase();
        String matName = getConfig().getString("cases." + cleanType + ".key-material", "TRIAL_KEY");
        Material mat = Material.matchMaterial(matName);
        if (mat == null) mat = Material.TRIAL_KEY;

        ItemStack item = new ItemStack(mat, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String rawName = getConfig().getString("cases." + cleanType + ".key-name", "&eКлюч от кейса");
            meta.displayName(TextUtil.color(rawName));
            meta.lore(TextUtil.colorList(List.of(
                    "&7Используйте на блоке кейса",
                    "&7на спавне, чтобы открыть!"
            )));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            meta.getPersistentDataContainer().set(keyTypeTag, PersistentDataType.STRING, cleanType);
            item.setItemMeta(meta);
        }
        return item;
    }

    public int countPlayerKeys(Player player, String type) {
        String cleanType = type.toLowerCase();
        int count = dataManager.getVirtualKeys(player.getUniqueId(), cleanType);
        for (ItemStack item : player.getInventory().getContents()) {
            if (isValidKey(item, cleanType)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    public boolean consumePlayerKey(Player player, String type) {
        String cleanType = type.toLowerCase();
        if (dataManager.consumeVirtualKey(player.getUniqueId(), cleanType)) {
            return true;
        }
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (isValidKey(item, cleanType)) {
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    public boolean isValidKey(ItemStack item, String expectedType) {
        if (item == null || !item.hasItemMeta()) return false;
        String storedType = item.getItemMeta().getPersistentDataContainer().get(keyTypeTag, PersistentDataType.STRING);
        return expectedType.equalsIgnoreCase(storedType);
    }

    public NamespacedKey getTitleIdTag() { return titleIdTag; }
    public static MagmaCases getInstance() { return instance; }
    public DataManager getDataManager() { return dataManager; }
    public CaseManager getCaseManager() { return caseManager; }
    public AnimationManager getAnimationManager() { return animationManager; }
}
