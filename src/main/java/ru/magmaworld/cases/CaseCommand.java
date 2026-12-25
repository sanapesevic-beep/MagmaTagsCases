package ru.magmaworld.cases;

import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class CaseCommand implements CommandExecutor, TabCompleter {

    private final MagmaCases plugin;
    private final GuiListener guiListener;
    private final List<String> caseTypes = List.of("free", "donate", "magmustik", "titles");
    private final List<String> editableTypes = List.of("free", "donate", "magmustik");

    public CaseCommand(MagmaCases plugin, GuiListener guiListener) {
        this.plugin = plugin;
        this.guiListener = guiListener;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("titles")) {
            if (args.length == 0) {
                if (sender instanceof Player player) {
                    guiListener.openTitlesMenu(player);
                }
                return true;
            }
            if (!sender.hasPermission("magmacases.admin")) {
                sender.sendMessage(TextUtil.color("&#FF4444▶ &fУ вас нет прав на управление титулами."));
                return true;
            }
            return handleTitlesCommand(sender, args);
        }

        if (!sender.hasPermission("magmacases.admin")) {
            sender.sendMessage(TextUtil.color("&#FF4444▶ &fУ вас нет прав на эту команду."));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "setblock" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 2 || !caseTypes.contains(args[1].toLowerCase(Locale.ROOT))) {
                    player.sendMessage(TextUtil.color("&#FF4444▶ &fУкажите тип: free, donate, magmustik, titles"));
                    return true;
                }
                Block target = player.getTargetBlockExact(6);
                if (target == null) {
                    player.sendMessage(TextUtil.color("&#FF4444▶ &fПосмотрите на блок (не дальше 6 блоков)!"));
                    return true;
                }
                plugin.getDataManager().setCaseBlock(args[1].toLowerCase(Locale.ROOT), target.getLocation());
                player.sendMessage(TextUtil.color("&#55FF55▶ &fБлок успешно привязан к кейсу: &e" + args[1].toLowerCase(Locale.ROOT)));
            }
            case "edit" -> {
                if (!(sender instanceof Player player)) return true;
                String sub = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "free";
                switch (sub) {
                    case "free" -> guiListener.openFreeEditor(player);
                    case "donate", "magmustik" -> guiListener.openRewardChanceEditor(player, sub);
                    default -> player.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case edit <free|donate|magmustik>"));
                }
            }
            case "give" -> {
                if (args.length < 4) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case give <игрок> <тип> <кол-во>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИгрок не в сети!"));
                    return true;
                }
                String type = args[2].toLowerCase(Locale.ROOT);
                if (!caseTypes.contains(type)) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fНеверный тип кейса!"));
                    return true;
                }
                int amount;
                try {
                    amount = Math.max(1, Integer.parseInt(args[3]));
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fУкажите число!"));
                    return true;
                }
                plugin.getDataManager().addVirtualKeys(target.getUniqueId(), type, amount);
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fВыдано &e" + amount + " &fвиртуальных ключей (&e" + type + "&f) игроку &e" + target.getName()));
            }
            case "givekey" -> {
                if (args.length < 4) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case givekey <игрок> <тип> <кол-во>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИгрок не в сети!"));
                    return true;
                }
                String type = args[2].toLowerCase(Locale.ROOT);
                if (!caseTypes.contains(type)) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fНеверный тип кейса!"));
                    return true;
                }
                int amount;
                try {
                    amount = Math.max(1, Integer.parseInt(args[3]));
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fУкажите число!"));
                    return true;
                }
                ItemStack key = plugin.createPhysicalKey(type, amount);
                target.getInventory().addItem(key).values()
                        .forEach(drop -> target.getWorld().dropItemNaturally(target.getLocation(), drop));
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fВыдано &e" + amount + " &fключей-предметов (&e" + type + "&f) игроку &e" + target.getName()));
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getDataManager().load();
                plugin.refreshCaseHolograms();
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fКонфигурация и данные MagmaCases перезагружены!"));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private boolean handleTitlesCommand(CommandSender sender, String[] args) {
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "add" -> {
                if (args.length < 4) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /titles add <id> <текст> <шанс>"));
                    return true;
                }
                String id = args[1].toLowerCase(Locale.ROOT);
                double chance;
                try {
                    chance = Double.parseDouble(args[args.length - 1].replace(',', '.'));
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fПоследний аргумент должен быть числом (шанс)!"));
                    return true;
                }
                String display = String.join(" ", Arrays.copyOfRange(args, 2, args.length - 1));
                plugin.getDataManager().addTitle(id, display, chance);
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + id + " &f(" + display + "&f) добавлен с шансом &e" + chance));
            }
            case "chance" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /titles chance <id> <шанс>"));
                    return true;
                }
                double chance;
                try {
                    chance = Double.parseDouble(args[2].replace(',', '.'));
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fШанс должен быть числом!"));
                    return true;
                }
                if (plugin.getDataManager().setTitleChance(args[1], chance)) {
                    sender.sendMessage(TextUtil.color("&#55FF55▶ &fШанс титула &e" + args[1].toLowerCase(Locale.ROOT) + " &fобновлён: &e" + chance + "%"));
                } else {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fТитул с таким ID не найден."));
                }
            }
            case "del" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /titles del <id>"));
                    return true;
                }
                if (plugin.getDataManager().removeTitle(args[1])) {
                    sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + args[1] + " &fудален с сервера."));
                } else {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fТитул с таким ID не найден."));
                }
            }
            case "list" -> {
                sender.sendMessage(TextUtil.color("&#FFAA00▶ &fСписок всех титулов:"));
                if (plugin.getDataManager().getTitles().isEmpty()) {
                    sender.sendMessage(TextUtil.color("&7Список пуст. Добавьте через /titles add"));
                } else {
                    for (DataManager.TitleData t : plugin.getDataManager().getTitles().values()) {
                        sender.sendMessage(TextUtil.color("&8• &fID: &e" + t.id() + " &8| &fВид: " + t.display() + " &8| &fШанс: &a" + t.chance()));
                    }
                }
            }
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /titles give <игрок> <id>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИгрок не в сети!"));
                    return true;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                if (!plugin.getDataManager().getTitles().containsKey(id)) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fТитул не найден!"));
                    return true;
                }
                plugin.getDataManager().unlockTitle(target.getUniqueId(), id);
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + id + " &fвыдан игроку &e" + target.getName()));
            }
            case "take" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /titles take <игрок> <id>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИгрок не в сети!"));
                    return true;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                if (plugin.getDataManager().takeTitle(target.getUniqueId(), id)) {
                    sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + id + " &fудален у игрока &e" + target.getName()));
                } else {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fУ игрока нет такого титула."));
                }
            }
            default -> {
                sender.sendMessage(TextUtil.color("&#FF8800▶ &fКоманды титулов:"));
                sender.sendMessage(TextUtil.color("&7/titles &8- &fоткрыть меню титулов"));
                sender.sendMessage(TextUtil.color("&7/titles add <id> <текст> <шанс> &8- &fсоздать титул"));
                sender.sendMessage(TextUtil.color("&7/titles chance <id> <шанс> &8- &fизменить шанс титула"));
                sender.sendMessage(TextUtil.color("&7/titles del <id> &8- &fудалить титул с сервера"));
                sender.sendMessage(TextUtil.color("&7/titles list &8- &fсписок титулов"));
                sender.sendMessage(TextUtil.color("&7/titles give <игрок> <id> &8- &fвыдать титул игроку"));
                sender.sendMessage(TextUtil.color("&7/titles take <игрок> <id> &8- &fзабрать титул у игрока"));
            }
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.color("&#FF8800▶ &fКоманды &eMagmaCases&f:"));
        sender.sendMessage(TextUtil.color("&7/case setblock <free|donate|magmustik|titles> &8- &fпривязать блок"));
        sender.sendMessage(TextUtil.color("&7/case edit <free|donate|magmustik> &8- &fредактор вещей и шансов"));
        sender.sendMessage(TextUtil.color("&7/case give <игрок> <тип> <кол-во> &8- &fвыдать виртуальные ключи"));
        sender.sendMessage(TextUtil.color("&7/case givekey <игрок> <тип> <кол-во> &8- &fвыдать ключи-предметы"));
        sender.sendMessage(TextUtil.color("&7/case reload &8- &fперезагрузить плагин"));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("magmacases.admin")) return List.of();
        if (command.getName().equalsIgnoreCase("titles")) {
            if (args.length == 1) return List.of("add", "chance", "del", "list", "give", "take");
            if (args.length == 2) {
                if (args[0].equalsIgnoreCase("del") || args[0].equalsIgnoreCase("chance")) {
                    return new ArrayList<>(plugin.getDataManager().getTitles().keySet());
                }
                if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take")) {
                    return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                }
            }
            if (args.length == 3 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take"))) {
                return new ArrayList<>(plugin.getDataManager().getTitles().keySet());
            }
            return List.of();
        }

        if (args.length == 1) return List.of("setblock", "edit", "give", "givekey", "reload");
        if (args.length == 2) {
            return switch (args[0].toLowerCase(Locale.ROOT)) {
                case "setblock" -> caseTypes;
                case "edit" -> editableTypes;
                case "give", "givekey" -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                default -> List.of();
            };
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("givekey"))) {
            return caseTypes;
        }
        return List.of();
    }
}
