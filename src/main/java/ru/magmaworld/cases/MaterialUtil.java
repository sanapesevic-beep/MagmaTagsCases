package ru.magmaworld.cases;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class MaterialUtil {

    private static final Map<Material, String> RU_NAMES = new HashMap<>();

    static {
        RU_NAMES.put(Material.GOLDEN_APPLE, "Золотое яблоко");
        RU_NAMES.put(Material.ENCHANTED_GOLDEN_APPLE, "Зачарованное золотое яблоко");
        RU_NAMES.put(Material.DIAMOND, "Алмаз");
        RU_NAMES.put(Material.DIAMOND_BLOCK, "Алмазный блок");
        RU_NAMES.put(Material.EMERALD, "Изумруд");
        RU_NAMES.put(Material.EMERALD_BLOCK, "Изумрудный блок");
        RU_NAMES.put(Material.NETHERITE_INGOT, "Незеритовый слиток");
        RU_NAMES.put(Material.NETHERITE_SCRAP, "Незеритовый лом");
        RU_NAMES.put(Material.NETHERITE_BLOCK, "Незеритовый блок");
        RU_NAMES.put(Material.GOLD_INGOT, "Золотой слиток");
        RU_NAMES.put(Material.IRON_INGOT, "Железный слиток");
        RU_NAMES.put(Material.NETHERITE_HELMET, "Незеритовый шлем");
        RU_NAMES.put(Material.NETHERITE_CHESTPLATE, "Незеритовый нагрудник");
        RU_NAMES.put(Material.NETHERITE_LEGGINGS, "Незеритовые поножи");
        RU_NAMES.put(Material.NETHERITE_BOOTS, "Незеритовые ботинки");
        RU_NAMES.put(Material.NETHERITE_SWORD, "Незеритовый меч");
        RU_NAMES.put(Material.NETHERITE_PICKAXE, "Незеритовая кирка");
        RU_NAMES.put(Material.NETHERITE_AXE, "Незеритовый топор");
        RU_NAMES.put(Material.DIAMOND_HELMET, "Алмазный шлем");
        RU_NAMES.put(Material.DIAMOND_CHESTPLATE, "Алмазный нагрудник");
        RU_NAMES.put(Material.DIAMOND_LEGGINGS, "Алмазные поножи");
        RU_NAMES.put(Material.DIAMOND_BOOTS, "Алмазные ботинки");
        RU_NAMES.put(Material.DIAMOND_SWORD, "Алмазный меч");
        RU_NAMES.put(Material.DIAMOND_PICKAXE, "Алмазная кирка");
        RU_NAMES.put(Material.DIAMOND_AXE, "Алмазный топор");
        RU_NAMES.put(Material.TOTEM_OF_UNDYING, "Тотем бессмертия");
        RU_NAMES.put(Material.ELYTRA, "Элитры");
        RU_NAMES.put(Material.ENDER_PEARL, "Эндер-жемчуг");
        RU_NAMES.put(Material.EXPERIENCE_BOTTLE, "Пузырёк опыта");
        RU_NAMES.put(Material.OBSIDIAN, "Обсидиан");
        RU_NAMES.put(Material.CRYING_OBSIDIAN, "Плачущий обсидиан");
        RU_NAMES.put(Material.END_CRYSTAL, "Кристалл Энда");
        RU_NAMES.put(Material.RESPAWN_ANCHOR, "Якорь возрождения");
        RU_NAMES.put(Material.GLOWSTONE, "Светокамень");
        RU_NAMES.put(Material.TNT, "Динамит");
        RU_NAMES.put(Material.BEACON, "Маяк");
        RU_NAMES.put(Material.SHULKER_BOX, "Шалкеровый ящик");
        RU_NAMES.put(Material.TRIDENT, "Трезубец");
        RU_NAMES.put(Material.MACE, "Булава");
        RU_NAMES.put(Material.WIND_CHARGE, "Заряд ветра");
        RU_NAMES.put(Material.GOLDEN_CARROT, "Золотая морковь");
        RU_NAMES.put(Material.COOKED_BEEF, "Стейк");
        RU_NAMES.put(Material.ARROW, "Стрела");
        RU_NAMES.put(Material.SPECTRAL_ARROW, "Спектральная стрела");
        RU_NAMES.put(Material.TIPPED_ARROW, "Стрела с эффектом");
        RU_NAMES.put(Material.POTION, "Зелье");
        RU_NAMES.put(Material.SPLASH_POTION, "Взрывное зелье");
        RU_NAMES.put(Material.ENCHANTED_BOOK, "Зачарованная книга");
        RU_NAMES.put(Material.FIREWORK_ROCKET, "Фейерверк");
        RU_NAMES.put(Material.TRIAL_KEY, "Ключ испытаний");
        RU_NAMES.put(Material.OMINOUS_TRIAL_KEY, "Зловещий ключ испытаний");
    }

    public static String getRussianName(ItemStack item) {
        if (item == null) return "Предмет";
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return TextUtil.toLegacy(item.getItemMeta().getDisplayName());
        }
        String name = RU_NAMES.get(item.getType());
        if (name == null) {
            String raw = item.getType().name().toLowerCase().replace('_', ' ');
            name = raw.substring(0, 1).toUpperCase() + raw.substring(1);
        }
        return item.getAmount() > 1 ? name + " x" + item.getAmount() : name;
    }
}
