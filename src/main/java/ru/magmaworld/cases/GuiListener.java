package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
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
import java.util.Locale;

public class GuiListener implements Listener {

    private final MagmaCases plugin;
    private final NamespacedKey chanceTag;
    private final NamespacedKey rewardKeyTag;
    private final List<Double> chanceSteps = List.of(1.0, 2.0, 5.0, 10.0, 15.0, 20.0, 30.0, 40.0, 50.0, 75.0, 100.0);

    public GuiListener(MagmaCases plugin) {
        this.plugin = plugin;
        this.chanceTag = new NamespacedKey(plugin, "free_item_chance");
        this.rewardKeyTag = new NamespacedKey(plugin, "reward_config_key");
    }

    public record CaseMenuHolder(String type, Location blockLoc) implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record FreeEditorHolder() implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public record RewardEditorHolder(String caseType) implements InventoryHolder {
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

        if (plugin.getAnimationManager().isBlockBusy(block.getLocation())) {
            String busyMsg = plugin.getConfig().getString("messages.case-busy", "");
            if (!busyMsg.isEmpty()) {
                event.getPlayer().sendMessage(TextUtil.color(busyMsg));
            }
            return;
        }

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
        String cleanType = type.toLowerCase(Locale.ROOT);
        String title = plugin.getConfig().getString("cases." + cleanType + ".title", "Кейс");
        Inventory inv = Bukkit.createInventory(new CaseMenuHolder(cleanType, blockLoc), 45, TextUtil.color("&8" + title));

        String panelName = plugin.getConfig().getString("cases." + cleanType + ".panel-color", "PURPLE_STAINED_GLASS_PANE");
        Material panelMat = Material.matchMaterial(panelName);
        if (panelMat == null) panelMat = Material.PURPLE_STAINED_GLASS_PANE;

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
            meta.displayName(TextUtil.color("&#C4B5FD▶ &fОткрыть кейс"));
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
            inv.setItem(i, attachChanceLore(fri.item().clone(), fri.chance(), true));
        }
        player.openInventory(inv);
    }

    public void openRewardChanceEditor(Player player, String caseType) {
        String cleanType = caseType.toLowerCase(Locale.ROOT);
        ConfigurationSection rewardsSec = plugin.getConfig().getConfigurationSection("cases." + cleanType + ".rewards");
        Inventory inv = Bukkit.createInventory(new RewardEditorHolder(cleanType), 54,
                TextUtil.color("&8Шансы: " + cleanType));

        if (rewardsSec != null) {
            int slot = 0;
            for (String key : rewardsSec.getKeys(false)) {
                if (slot >= 54) break;
                ConfigurationSection entry = rewardsSec.getConfigurationSection(key);
                if (entry == null) continue;

                String display = entry.getString("display", key);
                double chance = entry.getDouble("chance", 10.0);
                String matName = entry.getString("icon", entry.getString("material", "NETHER_STAR"));
                Material mat = Material.matchMaterial(matName);
                if (mat == null) mat = Material.NETHER_STAR;

                ItemStack item = new ItemStack(mat);
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    meta.displayName(TextUtil.color(display));
                    meta.getPersistentDataContainer().set(rewardKeyTag, PersistentDataType.STRING, key);
                    meta.getPersistentDataContainer().set(chanceTag, PersistentDataType.DOUBLE, chance);
                    List<String> lore = new ArrayList<>();
                    lore.add("");
                    lore.add("&#C4B5FD▶ &fШанс выпадения: &#55FF55" + formatChance(chance) + "%");
                    lore.add("&7ЛКМ: &f+ шаг | &7ПКМ: &f- шаг");
                    lore.add("&7Shift+ЛКМ: &f+5% | &7Shift+ПКМ: &f-5%");
                    meta.lore(TextUtil.colorList(lore));
                    item.setItemMeta(meta);
                }
                inv.setItem(slot++, item);
            }
        }
        player.openInventory(inv);
    }

    private ItemStack attachChanceLore(ItemStack item, double chance, boolean allowDelete) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(chanceTag, PersistentDataType.DOUBLE, chance);
            List<String> lore = new ArrayList<>();
            if (meta.hasLore() && meta.getLore() != null) {
                for (String line : meta.getLore()) {
                    if (!line.contains("Шанс выпадения:") && !line.contains("ЛКМ:") && !line.contains("Shift+ЛКМ:")) {
                        lore.add(line);
                    }
                }
            }
            lore.add("");
            lore.add("&#FFAA00▶ &fШанс выпадения: &#55FF55" + formatChance(chance) + "%");
            lore.add("&7ЛКМ: &fИзменить шанс (1% - 100%)");
            if (allowDelete) {
                lore.add("&7Shift+ЛКМ: &#FF4444Удалить предмет");
            }
            meta.lore(TextUtil.colorList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack stripEditorLore(ItemStack item) {
        ItemStack clean = item.clone();
        ItemMeta meta = clean.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().remove(chanceTag);
            if (meta.hasLore() && meta.getLore() != null) {
                List<String> cleanLore = new ArrayList<>();
                for (String line : meta.getLore()) {
                    if (!line.contains("Шанс выпадения:") && !line.contains("ЛКМ:") && !line.contains("Shift+ЛКМ:")) {
                        cleanLore.add(line);
                    }
                }
                while (!cleanLore.isEmpty() && cleanLore.get(cleanLore.size() - 1).isEmpty()) {
                    cleanLore.remove(cleanLore.size() - 1);
                }
                meta.lore(cleanLore.isEmpty() ? null : TextUtil.colorList(cleanLore));
            }
            clean.setItemMeta(meta);
        }
        return clean;
    }

    private String formatChance(double chance) {
        if (Math.abs(chance - Math.rint(chance)) < 0.001) {
            return String.valueOf((int) Math.rint(chance));
        }
        return String.format(Locale.US, "%.1f", chance);
    }
        public void openTitlesMenu(Player player) {
        Inventory inv = Bukkit.createInventory(new TitlesMenuHolder(), 54, TextUtil.color("&8Титулы"));
        ItemStack border = createPane(Material.PURPLE_STAINED_GLASS_PANE);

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
            boolean isEquipped = activeId != null && title.id().equalsIgnoreCase(activeId);

            ItemStack icon = new ItemStack(unlocked ? Material.PAPER : Material.GRAY_DYE);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.displayName(TextUtil.color(title.display()));
                meta.getPersistentDataContainer().set(plugin.getTitleIdTag(), PersistentDataType.STRING, title.id());
                List<String> lore = new ArrayList<>();
                lore.add("");
                if (isEquipped) {
                    lore.add("&#55FF55✔ Установлен сейчас");
                } else if (unlocked) {
                    lore.add("&#C4B5FD▶ Нажмите, чтобы установить этот титул");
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

        if (holder instanceof FreeEditorHolder) {
            int raw = event.getRawSlot();
            if (raw >= 0 && raw < 54) {
                ItemStack current = event.getCurrentItem();
                if (current != null && current.getType() != Material.AIR) {
                    event.setCancelled(true);
                    if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
                        event.getInventory().setItem(raw, null);
                        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.0f);
                    } else {
                        double curChance = 10.0;
                        if (current.hasItemMeta() && current.getItemMeta().getPersistentDataContainer().has(chanceTag, PersistentDataType.DOUBLE)) {
                            curChance = current.getItemMeta().getPersistentDataContainer().get(chanceTag, PersistentDataType.DOUBLE);
                        }
                        int idx = chanceSteps.indexOf(curChance);
                        double nextChance = chanceSteps.get((idx + 1) % chanceSteps.size());
                        event.getInventory().setItem(raw, attachChanceLore(current, nextChance, true));
                        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.3f);
                    }
                }
            }
            return;
        }

        if (holder instanceof RewardEditorHolder editor) {
            event.setCancelled(true);
            int raw = event.getRawSlot();
            if (raw < 0 || raw >= 54) return;
            ItemStack current = event.getCurrentItem();
            if (current == null || current.getType() == Material.AIR || !current.hasItemMeta()) return;

            String key = current.getItemMeta().getPersistentDataContainer().get(rewardKeyTag, PersistentDataType.STRING);
            if (key == null) return;

            double curChance = current.getItemMeta().getPersistentDataContainer()
                    .getOrDefault(chanceTag, PersistentDataType.DOUBLE, 10.0);

            ClickType click = event.getClick();
            double nextChance = curChance;
            if (click == ClickType.SHIFT_LEFT) {
                nextChance = Math.min(100.0, curChance + 5.0);
            } else if (click == ClickType.SHIFT_RIGHT) {
                nextChance = Math.max(0.0, curChance - 5.0);
            } else if (click == ClickType.LEFT) {
                int idx = chanceSteps.indexOf(curChance);
                nextChance = (idx >= 0) ? chanceSteps.get((idx + 1) % chanceSteps.size()) : Math.min(100.0, curChance + 5.0);
            } else if (click == ClickType.RIGHT) {
                int idx = chanceSteps.indexOf(curChance);
                nextChance = (idx > 0) ? chanceSteps.get(idx - 1) : Math.max(0.0, curChance - 5.0);
            }

            plugin.getConfig().set("cases." + editor.caseType() + ".rewards." + key + ".chance", nextChance);
            plugin.saveConfig();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.3f);
            openRewardChanceEditor(player, editor.caseType());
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
                String msg = plugin.getConfig().getString("messages.title-removed", "&#55FF55▶ &fВы сняли текущий титул.");
                if (!msg.isEmpty()) {
                    player.sendMessage(TextUtil.color(msg));
                }
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 0.9f);
                openTitlesMenu(player);
                return;
            }

            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() != Material.PAPER || !clicked.hasItemMeta()) return;

            String titleId = clicked.getItemMeta().getPersistentDataContainer().get(plugin.getTitleIdTag(), PersistentDataType.STRING);
            if (titleId != null && plugin.getDataManager().getTitles().containsKey(titleId)) {
                DataManager.TitleData title = plugin.getDataManager().getTitles().get(titleId);
                plugin.getDataManager().setActiveTitle(player.getUniqueId(), title.id());
                String msg = plugin.getConfig().getString("messages.title-equipped", "&#55FF55▶ &fВы установили титул: %title%")
                        .replace("%title%", title.display());
                player.sendMessage(TextUtil.color(msg));
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);
                openTitlesMenu(player);
            }
        }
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
