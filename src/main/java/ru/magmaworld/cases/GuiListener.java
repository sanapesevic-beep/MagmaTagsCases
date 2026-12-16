package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class GuiListener implements Listener {

    private final MagmaCases plugin;
    private final NamespacedKey chanceTag;
    private final List<Double> chanceSteps = List.of(1.0, 5.0, 10.0, 20.0, 30.0, 40.0, 50.0, 75.0, 100.0);

    public GuiListener(MagmaCases plugin) {
        this.plugin = plugin;
        this.chanceTag = new NamespacedKey(plugin, "free_item_chance");
    }

    public record CaseMenuHolder(String type, Location blockLoc) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record FreeEditorHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record TitlesMenuHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null) return;

        String caseType = plugin.getDataManager().getCaseTypeByLocation(block.getLocation());
        if (caseType == null) return;

        event.setCancelled(true);
        openCaseMenu(event.getPlayer(), caseType, block.getLocation());
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        String caseType = plugin.getDataManager().getCaseTypeByLocation(event.getBlock().getLocation());
        if (caseType != null) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(TextUtil.color("&#FF4444▶ &fНельзя сломать блок кейса!"));
        }
    }

    public void openCaseMenu(Player player, String type, Location blockLoc) {
        String cleanType = type.toLowerCase();
        String title = plugin.getConfig().getString("cases." + cleanType + ".title", "Кейс");
        Inventory inv = Bukkit.createInventory(new CaseMenuHolder(cleanType, blockLoc), 45, TextUtil.color("&8" + title));

        String panelName = plugin.getConfig().getString("cases." + cleanType + ".panel-color", "ORANGE_STAINED_GLASS_PANE");
        Material panelMat = Material.matchMaterial(panelName);
        if (panelMat == null) panelMat = Material.ORANGE_STAINED_GLASS_PANE;

        ItemStack colorPane = createPane(panelMat);
        ItemStack grayPane = createPane(Material.GRAY_STAINED_GLASS_PANE);

        int[] colorSlots = {0, 1, 7, 8, 9, 17, 27, 35, 36, 37, 43, 44};
        int[] graySlots = {2, 3, 4, 5, 6, 38, 39, 40, 41, 42};
        for (int s : colorSlots) inv.setItem(s, colorPane);
        for (int s : graySlots) inv.setItem(s, grayPane);

        int keys = plugin.countPlayerKeys(player, cleanType);
        String url = plugin.getConfig().getString("settings.shop-url", "https://magmaworld.su");
        String matName = plugin.getConfig().getString("cases." + cleanType + ".key-material", "TRIAL_KEY");
        Material mat = Material.matchMaterial(matName);
        if (mat == null) mat = Material.TRIAL_KEY;

        ItemStack keyItem = new ItemStack(mat);
        ItemMeta meta = keyItem.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.color("&#FFAA00▶ &fОткрыть кейс"));
            List<String> rawLore = plugin.getConfig().getStringList("cases." + cleanType + ".lore");
            List<String> formattedLore = new ArrayList<>();
            formattedLore.add("");
            for (String line : rawLore) {
                formattedLore.add(line
                        .replace("%keys%", String.valueOf(keys))
                        .replace("%url%", url));
            }
            meta.lore(TextUtil.colorList(formattedLore));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            keyItem.setItemMeta(meta);
        }

        inv.setItem(22, keyItem);
        player.openInventory(inv);
    }

    public void openFreeEditor(Player player) {
        Inventory inv = Bukkit.createInventory(new FreeEditorHolder(), 54, TextUtil.color("&8Редактор Бесплатного кейса"));
        List<DataManager.FreeRewardItem> items = plugin.getDataManager().getFreeRewards();
        for (int i = 0; i < Math.min(items.size(), 54); i++) {
            DataManager.FreeRewardItem fri = items.get(i);
            inv.setItem(i, attachChanceLore(fri.item().clone(), fri.chance()));
        }
        player.openInventory(inv);
    }
        @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof FreeEditorHolder) {
            List<DataManager.FreeRewardItem> saved = new ArrayList<>();
            for (ItemStack item : event.getInventory().getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    double chance = 10.0;
                    if (item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(chanceTag, PersistentDataType.DOUBLE)) {
                        chance = item.getItemMeta().getPersistentDataContainer().get(chanceTag, PersistentDataType.DOUBLE);
                    }
                    saved.add(new DataManager.FreeRewardItem(stripEditorLore(item), chance));
                }
            }
            plugin.getDataManager().setFreeRewards(saved);
            event.getPlayer().sendMessage(TextUtil.color("&#55FF55▶ &fЛут бесплатного кейса сохранен! Всего предметов: &e" + saved.size()));
        }
    }

    private ItemStack createPane(Material mat) {
        ItemStack pane = new ItemStack(mat);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.color(" "));
            pane.setItemMeta(meta);
        }
        return pane;
    }
}
