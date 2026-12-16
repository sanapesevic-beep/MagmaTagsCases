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

public class CaseCommand implements CommandExecutor, TabCompleter {

    private final MagmaCases plugin;
    private final GuiListener guiListener;
    private final List<String> caseTypes = List.of("free", "donate", "magmustik", "titles");

    public CaseCommand(MagmaCases plugin, GuiListener guiListener) {
        this.plugin = plugin;
        this.guiListener = guiListener;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (command.getName().equalsIgnoreCase("titles")) {
            if (sender instanceof Player player) {
                guiListener.openTitlesMenu(player);
            }
            return true;
        }

        if (!sender.hasPermission("magmacases.admin")) {
            sender.sendMessage(TextUtil.color("&#FF4444▶ &fУ вас нет прав на эту команду."));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "setblock" -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length < 2 || !caseTypes.contains(args[1].toLowerCase())) {
                    player.sendMessage(TextUtil.color("&#FF4444▶ &fУкажите тип: free, donate, magmustik, titles"));
                    return true;
                }
                Block target = player.getTargetBlockExact(6);
                if (target == null) {
                    player.sendMessage(TextUtil.color("&#FF4444▶ &fПосмотрите на блок (не дальше 6 блоков)!"));
                    return true;
                }
                plugin.getDataManager().setCaseBlock(args[1].toLowerCase(), target.getLocation());
                player.sendMessage(TextUtil.color("&#55FF55▶ &fБлок успешно привязан к кейсу: &e" + args[1].toLowerCase()));
            }
            case "edit" -> {
                if (!(sender instanceof Player player)) return true;
                guiListener.openFreeEditor(player);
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
                String type = args[2].toLowerCase();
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
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fВыдано &e" + amount + " &fключей (&e" + type + "&f) игроку &e" + target.getName()));
            }
                        case "addtitle" -> {
                if (args.length < 4) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case addtitle <id> <отображение> <шанс>"));
                    return true;
                }
                String id = args[1].toLowerCase();
                double chance;
                try {
                    chance = Double.parseDouble(args[args.length - 1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fПоследний аргумент должен быть числом (шанс)!"));
                    return true;
                }
                String display = String.join(" ", Arrays.copyOfRange(args, 2, args.length - 1));
                plugin.getDataManager().addTitle(id, display, chance);
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + id + " &f(" + display + "&f) добавлен с шансом &e" + chance));
            }
            case "deltitle" -> {
                if (args.length < 2) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case deltitle <id>"));
                    return true;
                }
                if (plugin.getDataManager().removeTitle(args[1])) {
                    sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + args[1] + " &fудален."));
                } else {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fТитул с таким ID не найден."));
                }
            }
            case "listtitles" -> {
                sender.sendMessage(TextUtil.color("&#FFAA00▶ &fСписок всех титулов:"));
                if (plugin.getDataManager().getTitles().isEmpty()) {
                    sender.sendMessage(TextUtil.color("&7Список пуст. Добавьте через /case addtitle"));
                } else {
                    for (DataManager.TitleData t : plugin.getDataManager().getTitles().values()) {
                        sender.sendMessage(TextUtil.color("&8• &fID: &e" + t.id() + " &8| &fВид: " + t.display() + " &8| &fШанс: &a" + t.chance()));
                    }
                }
            }
            case "givetitle" -> {
                if (args.length < 3) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИспользование: /case givetitle <игрок> <id>"));
                    return true;
                }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fИгрок не в сети!"));
                    return true;
                }
                String id = args[2].toLowerCase();
                if (!plugin.getDataManager().getTitles().containsKey(id)) {
                    sender.sendMessage(TextUtil.color("&#FF4444▶ &fТитул не найден!"));
                    return true;
                }
                plugin.getDataManager().unlockTitle(target.getUniqueId(), id);
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fТитул &e" + id + " &fвыдан игроку &e" + target.getName()));
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getDataManager().load();
                sender.sendMessage(TextUtil.color("&#55FF55▶ &fКонфигурация и данные MagmaCases перезагружены!"));
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(TextUtil.color("&#FF8800▶ &fКоманды &eMagmaCases&f:"));
        sender.sendMessage(TextUtil.color("&7/case setblock <free|donate|magmustik|titles> &8- &fпривязать блок"));
        sender.sendMessage(TextUtil.color("&7/case edit free &8- &fредактор вещей бесплатного кейса"));
        sender.sendMessage(TextUtil.color("&7/case givekey <игрок> <тип> <кол-во> &8- &fвыдать ключ"));
        sender.sendMessage(TextUtil.color("&7/case addtitle <id> <текст> <шанс> &8- &fсоздать титул"));
        sender.sendMessage(TextUtil.color("&7/case deltitle <id> &8- &fудалить титул"));
        sender.sendMessage(TextUtil.color("&7/case listtitles &8- &fсписок титулов"));
        sender.sendMessage(TextUtil.color("&7/case givetitle <игрок> <id> &8- &fвыдать титул игроку"));
        sender.sendMessage(TextUtil.color("&7/case reload &8- &fперезагрузить плагин"));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("magmacases.admin")) return List.of();
        if (args.length == 1) {
            return List.of("setblock", "edit", "givekey", "addtitle", "deltitle", "listtitles", "givetitle", "reload");
        }
        if (args.length == 2) {
            return switch (args[0].toLowerCase()) {
                case "setblock" -> caseTypes;
                case "edit" -> List.of("free");
                case "givekey", "givetitle" -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
                case "deltitle" -> new ArrayList<>(plugin.getDataManager().getTitles().keySet());
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if (args[0].equalsIgnoreCase("givekey")) return caseTypes;
            if (args[0].equalsIgnoreCase("givetitle")) return new ArrayList<>(plugin.getDataManager().getTitles().keySet());
        }
        return List.of();
    }
}
