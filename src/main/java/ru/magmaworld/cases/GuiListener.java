package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class GuiListener implements Listener {

    private final MagmaCases plugin;

    public GuiListener(MagmaCases plugin) {
        this.plugin = plugin;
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
        List<ItemStack> items = plugin.getDataManager().getFreeRewards();
        for (int i = 0; i < Math.min(items.size(), 54); i++) {
            inv.setItem(i, items.get(i));
        }
        player.openInventory(inv);
    }

    public void openTitlesMenu(Player player) {
        Inventory inv = Bukkit.createInventory(new TitlesMenuHolder(), 54, TextUtil.color("&8Титулы"));
        ItemStack border = new ItemStack(Material.ORANGE_STAINED_GLASS_PANE);
        ItemMeta bMeta = border.getItemMeta();
        if (bMeta != null) {
            bMeta.displayName(TextUtil.color(" "));
            border.setItemMeta(bMeta);
        }

        int[] borderSlots = {0,1,2,3,4,5,6,7,8, 9,17, 18,26, 27,35, 36,44, 45,46,47,48,50,51,52,53};
        for (int s : borderSlots) inv.setItem(s, border);

        ItemStack reset = new ItemStack(Material.BARRIER);
        ItemMeta rMeta = reset.getItemMeta();
        if (rMeta != null) {
            rMeta.displayName(TextUtil.color("&#FF4444Снять текущий титул"));
            reset.setItemMeta(rMeta);
        }
        inv.setItem(49, reset);

        String activeId = plugin.getDataManager().getActiveTitleId(player.getUniqueId());
        int slot = 10;
        for (DataManager.TitleData title : plugin.getDataManager().getTitles().values()) {
            while (slot < 44 && (slot % 9 == 0 || slot % 9 == 8)) slot++;
            if (slot >= 44) break;

            boolean unlocked = plugin.getDataManager().hasTitle(player.getUniqueId(), title.id())
                    || player.hasPermission("magmacases.admin");
            boolean isEquipped = title.id().equalsIgnoreCase(activeId);

            ItemStack icon = new ItemStack(unlocked ? Material.PAPER : Material.GRAY_DYE);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.displayName(TextUtil.color(title.display()));
                List<String> lore = new ArrayList<>();
                lore.add("");
                if (isEquipped) {
                    lore.add("&#55FF55✔ Установлен сейчас");
                } else if (unlocked) {
                    lore.add("&#FFAA00▶ Нажмите, чтобы установить этот титул");
                } else {
                    lore.add("&#FF4444✖ Не открыт");
                    lore.add("&7Можно выбить в Кейсе с титулами!");
                }
                meta.lore(TextUtil.colorList(lore));
                if (isEquipped) {
                    meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                }
                icon.setItemMeta(meta);
            }
            inv.setItem(slot++, icon);
        }

        player.openInventory(inv);
              }
      @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        InventoryHolder holder = event.getInventory().getHolder();

        if (event.getView().title().equals(TextUtil.color("&8Открытие кейса..."))) {
            event.setCancelled(true);
            return;
        }

        if (holder instanceof CaseMenuHolder caseHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() != 22) return;

            String type = caseHolder.type();
            Location loc = caseHolder.blockLoc();

            if (plugin.getAnimationManager().isPlayerRolling(player.getUniqueId())) return;
            if (plugin.getAnimationManager().isBlockBusy(loc)) {
                player.closeInventory();
                player.sendMessage(TextUtil.color(plugin.getConfig().getString("messages.case-busy", "")));
                return;
            }

            List<CaseManager.RewardEntry> pool = plugin.getCaseManager().buildPool(player, type);
            if (pool.isEmpty()) {
                player.closeInventory();
                player.sendMessage(TextUtil.color("&#FF4444▶ &fВ этом кейсе пока нет настроенных наград!"));
                return;
            }

            if (!plugin.consumePlayerKey(player, type)) {
                player.closeInventory();
                String url = plugin.getConfig().getString("settings.shop-url", "https://magmaworld.su");
                String msg = plugin.getConfig().getString("messages.no-keys", "").replace("%url%", url);
                player.sendMessage(TextUtil.color(msg));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                return;
            }

            player.closeInventory();
            CaseManager.RewardEntry winner = plugin.getCaseManager().pickWeighted(pool);
            plugin.getAnimationManager().startRandomAnimation(player, type, loc, pool, winner);
            return;
        }

        if (holder instanceof TitlesMenuHolder) {
            event.setCancelled(true);
            int slot = event.getRawSlot();
            if (slot == 49) {
                plugin.getDataManager().setActiveTitle(player.getUniqueId(), null);
                player.sendMessage(TextUtil.color(plugin.getConfig().getString("messages.title-removed", "")));
                openTitlesMenu(player);
                return;
            }

            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() != Material.PAPER || !clicked.hasItemMeta()) return;

            String clickedName = TextUtil.toLegacy(clicked.getItemMeta().getDisplayName());
            for (DataManager.TitleData title : plugin.getDataManager().getTitles().values()) {
                if (TextUtil.toLegacy(title.display()).equals(clickedName)) {
                    plugin.getDataManager().setActiveTitle(player.getUniqueId(), title.id());
                    String msg = plugin.getConfig().getString("messages.title-equipped", "")
                            .replace("%title%", title.display());
                    player.sendMessage(TextUtil.color(msg));
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                    openTitlesMenu(player);
                    break;
                }
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof FreeEditorHolder) {
            List<ItemStack> saved = new ArrayList<>();
            for (ItemStack item : event.getInventory().getContents()) {
                if (item != null && item.getType() != Material.AIR) {
                    saved.add(item.clone());
                }
            }
            plugin.getDataManager().setFreeRewards(saved);
            event.getPlayer().sendMessage(TextUtil.color("&#55FF55▶ &fЛут бесплатного кейса сохранен! Всего предметов: &e" + saved.size()));
        }
    }
}
