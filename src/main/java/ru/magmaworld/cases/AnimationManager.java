package ru.magmaworld.cases;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class AnimationManager {

    private final MagmaCases plugin;
    private final Set<Location> busyBlocks = new HashSet<>();
    private final Set<UUID> activeEntities = new HashSet<>();
    private final Set<UUID> rollingPlayers = new HashSet<>();

    public AnimationManager(MagmaCases plugin) {
        this.plugin = plugin;
    }

    public boolean isBlockBusy(Location loc) {
        return loc != null && busyBlocks.contains(loc.getBlock().getLocation());
    }

    public boolean isPlayerRolling(UUID uuid) {
        return rollingPlayers.contains(uuid);
    }

    public void startRandomAnimation(Player player, String type, Location blockLoc,
                                     List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        List<String> modes = plugin.getConfig().getStringList("settings.animations");
        if (modes.isEmpty()) modes = List.of("GUI_ROULETTE");
        String chosen = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));

        rollingPlayers.add(player.getUniqueId());
        if (blockLoc != null && !chosen.equals("GUI_ROULETTE")) {
            busyBlocks.add(blockLoc.getBlock().getLocation());
        }

        switch (chosen.toUpperCase()) {
            case "WORLD_CIRCLE" -> {
                if (blockLoc != null) playWorldCircle(player, type, blockLoc, pool, winner);
                else playGuiRoulette(player, type, pool, winner);
            }
            case "WORLD_JUMP" -> {
                if (blockLoc != null) playWorldJump(player, type, blockLoc, pool, winner);
                else playGuiRoulette(player, type, pool, winner);
            }
            default -> playGuiRoulette(player, type, pool, winner);
        }
    }

    private void playGuiRoulette(Player player, String type,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Inventory inv = Bukkit.createInventory(null, 27, TextUtil.color("&8Открытие кейса..."));
        ItemStack glass = createGlass(Material.ORANGE_STAINED_GLASS_PANE, " ");
        ItemStack pointer = createGlass(Material.HOPPER, "&#FFAA00▼ Ваш приз ▼");

        for (int i = 0; i < 27; i++) {
            if (i < 9 || i >= 18) inv.setItem(i, glass);
        }
        inv.setItem(4, pointer);
        player.openInventory(inv);

        List<CaseManager.RewardEntry> tape = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            tape.add(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
        }
        tape.set(36, winner);

        new BukkitRunnable() {
            int index = 0;
            int ticks = 0;
            int delay = 1;

            @Override
            public void run() {
                ticks++;
                if (ticks < delay) return;
                ticks = 0;

                for (int slot = 9; slot < 18; slot++) {
                    int itemIdx = index + (slot - 9);
                    if (itemIdx < tape.size()) {
                        inv.setItem(slot, tape.get(itemIdx).icon());
                    }
                }

                if (player.isOnline()) {
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.4f);
                }

                index++;
                if (index > 20) delay = 2;
                if (index > 27) delay = 4;
                if (index > 30) delay = 6;

                if (index > 32) {
                    cancel();
                    finishRoll(player, type, null, winner);
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            if (player.isOnline() && player.getOpenInventory().getTopInventory().equals(inv)) {
                                player.closeInventory();
                            }
                        }
                    }.runTaskLater(plugin, 30L);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
                                                    }
      private void playWorldCircle(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.2, 0.5);
        World world = center.getWorld();
        if (world == null) return;

        int count = Math.min(8, Math.max(4, pool.size()));
        List<ArmorStand> stands = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            CaseManager.RewardEntry entry = (i == 0) ? winner : pool.get(i % pool.size());
            ArmorStand stand = spawnHologramStand(center, entry.display(), entry.icon());
            stands.add(stand);
        }

        new BukkitRunnable() {
            double angle = 0;
            double speed = 0.28;
            int step = 0;

            @Override
            public void run() {
                step++;
                angle += speed;
                if (step > 40) speed *= 0.94;

                double radius = 1.35;
                for (int i = 0; i < stands.size(); i++) {
                    double currentAngle = angle + (2 * Math.PI * i / stands.size());
                    double x = center.getX() + radius * Math.cos(currentAngle);
                    double z = center.getZ() + radius * Math.sin(currentAngle);
                    Location loc = new Location(world, x, center.getY(), z);
                    stands.get(i).teleport(loc);
                }

                if (step % 3 == 0) {
                    world.spawnParticle(Particle.FLAME, center, 6, 0.4, 0.4, 0.4, 0.02);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1.5f);
                }

                if (step >= 85) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) {
                        removeStand(stands.get(i));
                    }
                    ArmorStand winStand = stands.get(0);
                    winStand.teleport(center.clone().add(0, 0.4, 0));
                    world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 30, 0.3, 0.3, 0.3, 0.2);
                    world.playSound(center, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);

                    finishRoll(player, type, blockLoc, winner);

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            removeStand(winStand);
                        }
                    }.runTaskLater(plugin, 40L);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldJump(Player player, String type, Location blockLoc,
                               List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.1, 0.5);
        World world = center.getWorld();
        if (world == null) return;

        ArmorStand stand = spawnHologramStand(center, pool.get(0).display(), pool.get(0).icon());

        new BukkitRunnable() {
            int ticks = 0;
            int step = 0;
            int delay = 2;

            @Override
            public void run() {
                ticks++;
                if (ticks < delay) return;
                ticks = 0;
                step++;

                CaseManager.RewardEntry current = (step >= 25)
                        ? winner
                        : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));

                stand.customName(TextUtil.color(current.display()));
                if (stand.getEquipment() != null) {
                    stand.getEquipment().setHelmet(current.icon());
                }

                world.playSound(center, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.0f + (step * 0.03f));
                world.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.5, 0), 4, 0.2, 0.2, 0.2, 0.01);

                if (step > 12) delay = 4;
                if (step > 19) delay = 7;

                if (step >= 25) {
                    cancel();
                    world.spawnParticle(Particle.FIREWORK, center.clone().add(0, 0.6, 0), 25, 0.3, 0.3, 0.3, 0.15);
                    world.playSound(center, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0f, 1.0f);
                    finishRoll(player, type, blockLoc, winner);

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            removeStand(stand);
                        }
                    }.runTaskLater(plugin, 40L);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void finishRoll(Player player, String type, Location blockLoc, CaseManager.RewardEntry winner) {
        rollingPlayers.remove(player.getUniqueId());
        if (blockLoc != null) {
            busyBlocks.remove(blockLoc.getBlock().getLocation());
        }
        winner.action().run();
        if (type.equalsIgnoreCase("free") && player.isOnline()) {
            player.sendMessage(TextUtil.color("&#55FF55▶ &fВы получили из бесплатного кейса: &e" + winner.display()));
        }
    }

    private ArmorStand spawnHologramStand(Location loc, String text, ItemStack helmet) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setMarker(true);
        stand.setSmall(true);
        stand.customName(TextUtil.color(text));
        stand.setCustomNameVisible(true);
        if (stand.getEquipment() != null && helmet != null) {
            stand.getEquipment().setHelmet(helmet);
        }
        activeEntities.add(stand.getUniqueId());
        return stand;
    }

    private void removeStand(ArmorStand stand) {
        if (stand != null && !stand.isDead()) {
            activeEntities.remove(stand.getUniqueId());
            stand.remove();
        }
    }

    private ItemStack createGlass(Material mat, String name) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name));
            item.setItemMeta(meta);
        }
        return item;
    }

    public void cleanupAll() {
        for (UUID uuid : new HashSet<>(activeEntities)) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) entity.remove();
        }
        activeEntities.clear();
        busyBlocks.clear();
        rollingPlayers.clear();
    }
}
