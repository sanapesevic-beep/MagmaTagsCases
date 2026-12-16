package ru.magmaworld.cases;

import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.lang.reflect.Method;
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
        if (blockLoc == null) return;

        List<String> modes = plugin.getConfig().getStringList("settings.animations");
        if (modes.isEmpty()) {
            modes = List.of("WORLD_CIRCLE", "WORLD_JUMP", "WORLD_SPIRAL", "WORLD_WHEEL");
        }
        String chosen = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));

        rollingPlayers.add(player.getUniqueId());
        busyBlocks.add(blockLoc.getBlock().getLocation());
        setDecentHologramVisible(type, false);

        switch (chosen.toUpperCase()) {
            case "WORLD_JUMP" -> playWorldJump(player, type, blockLoc, pool, winner);
            case "WORLD_SPIRAL" -> playWorldSpiral(player, type, blockLoc, pool, winner);
            case "WORLD_WHEEL" -> playWorldWheel(player, type, blockLoc, pool, winner);
            default -> playWorldCircle(player, type, blockLoc, pool, winner);
        }
    }

    // 1. Горизонтальный круг (как на HolyWorld) с взлётом победителя в самый верх
    private void playWorldCircle(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.15, 0.5);
        World world = center.getWorld();
        if (world == null) return;

        int count = Math.min(8, Math.max(4, pool.size()));
        List<ArmorStand> stands = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            CaseManager.RewardEntry entry = (i == 0) ? winner : pool.get(i % pool.size());
            stands.add(spawnHologramStand(center, entry.display(), entry.icon(), true));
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
                    stands.get(i).teleport(new Location(world, x, center.getY(), z));
                }

                if (step % 3 == 0) {
                    world.spawnParticle(Particle.FLAME, center, 6, 0.4, 0.4, 0.4, 0.02);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1.5f);
                }

                if (step >= 85) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) removeStand(stands.get(i));
                    elevateWinner(player, type, blockLoc, center, stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 2. Вертикальное колесо перед игроком с остановкой победителя в самой верхней точке
    private void playWorldWheel(Player player, String type, Location blockLoc,
                                List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.8, 0.5);
        World world = center.getWorld();
        if (world == null) return;

        int count = Math.min(6, Math.max(4, pool.size()));
        List<ArmorStand> stands = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CaseManager.RewardEntry entry = (i == 0) ? winner : pool.get(i % pool.size());
            stands.add(spawnHologramStand(center, entry.display(), entry.icon(), true));
        }

        double yawRad = Math.toRadians(player.getLocation().getYaw() + 90);
        double dirX = Math.cos(yawRad);
        double dirZ = Math.sin(yawRad);

        new BukkitRunnable() {
            double angle = 0;
            double speed = 0.25;
            int step = 0;

            @Override
            public void run() {
                step++;
                angle += speed;
                if (step > 40) speed *= 0.94;

                double radius = 1.1;
                for (int i = 0; i < stands.size(); i++) {
                    double curAngle = angle + (2 * Math.PI * i / stands.size());
                    double horiz = radius * Math.cos(curAngle);
                    double vert = radius * Math.sin(curAngle);
                    Location loc = new Location(world,
                            center.getX() + dirX * horiz,
                            center.getY() + vert,
                            center.getZ() + dirZ * horiz);
                    stands.get(i).teleport(loc);
                }

                if (step % 3 == 0) {
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 5, 0.3, 0.3, 0.3, 0.02);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.4f);
                }

                if (step >= 85) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) removeStand(stands.get(i));
                    elevateWinner(player, type, blockLoc, blockLoc.getBlock().getLocation().add(0.5, 1.15, 0.5), stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // 3. Спираль вверх из блока кейса
    private void playWorldSpiral(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location base = blockLoc.getBlock().getLocation().add(0.5, 0.8, 0.5);
        World world = base.getWorld();
        if (world == null) return;

        ArmorStand stand = spawnHologramStand(base, pool.get(0).display(), pool.get(0).icon(), true);

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                double progress = step / 60.0;
                double angle = step * 0.35;
                double radius = (1.0 - progress) * 0.9;
                double yOffset = progress * 1.4;

                Location loc = new Location(world,
                        base.getX() + radius * Math.cos(angle),
                        base.getY() + yOffset,
                        base.getZ() + radius * Math.sin(angle));
                stand.teleport(loc);

                if (step % 4 == 0) {
                    CaseManager.RewardEntry rand = (step >= 56) ? winner : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    stand.customName(TextUtil.color(rand.display()));
                    if (stand.getEquipment() != null) stand.getEquipment().setHelmet(rand.icon());
                    world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 0.8f + (float) progress);
                }
                world.spawnParticle(Particle.WITCH, loc.clone().add(0, 0.4, 0), 3, 0.1, 0.1, 0.1, 0.01);

                if (step >= 60) {
                    cancel();
                    elevateWinner(player, type, blockLoc, base.clone().add(0, 0.35, 0), stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
                                    }
                        // 4. Быстрая смена призов над кейсом с фейерверком
    private void playWorldJump(Player player, String type, Location blockLoc,
                               List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.15, 0.5);
        World world = center.getWorld();
        if (world == null) return;

        ArmorStand stand = spawnHologramStand(center, pool.get(0).display(), pool.get(0).icon(), true);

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
                if (stand.getEquipment() != null) stand.getEquipment().setHelmet(current.icon());

                world.playSound(center, Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.0f + (step * 0.03f));
                world.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.5, 0), 4, 0.2, 0.2, 0.2, 0.01);

                if (step > 12) delay = 4;
                if (step > 19) delay = 7;

                if (step >= 25) {
                    cancel();
                    elevateWinner(player, type, blockLoc, center, stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // Финальный показ победителя в самом верху над кейсом (как на HolyWorld)
    private void elevateWinner(Player player, String type, Location blockLoc, Location center,
                               ArmorStand winStand, CaseManager.RewardEntry winner) {
        World world = center.getWorld();
        Location topLoc = center.clone().add(0, 0.95, 0);

        winStand.setSmall(false);
        winStand.customName(TextUtil.color("&#FFAA00★ " + winner.display() + " &#FFAA00★"));
        if (winStand.getEquipment() != null) winStand.getEquipment().setHelmet(winner.icon());
        winStand.teleport(topLoc);

        if (world != null) {
            world.spawnParticle(Particle.TOTEM_OF_UNDYING, topLoc.clone().add(0, 0.8, 0), 35, 0.3, 0.3, 0.3, 0.2);
            world.spawnParticle(Particle.FIREWORK, topLoc.clone().add(0, 0.8, 0), 20, 0.25, 0.25, 0.25, 0.12);
            world.playSound(topLoc, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        }

        winner.action().run();

        new BukkitRunnable() {
            @Override
            public void run() {
                removeStand(winStand);
                rollingPlayers.remove(player.getUniqueId());
                if (blockLoc != null) busyBlocks.remove(blockLoc.getBlock().getLocation());
                setDecentHologramVisible(type, true);
            }
        }.runTaskLater(plugin, 45L);
    }

    private void setDecentHologramVisible(String type, boolean visible) {
        if (!Bukkit.getPluginManager().isPluginEnabled("DecentHolograms")) return;
        String holoName = plugin.getConfig().getString("cases." + type.toLowerCase() + ".hologram-name", type.toLowerCase());
        try {
            Class<?> dhApi = Class.forName("eu.decentsoftware.holograms.api.DHAPI");
            Method getHolo = dhApi.getMethod("getHologram", String.class);
            Object holo = getHolo.invoke(null, holoName);
            if (holo != null) {
                Method getLoc = holo.getClass().getMethod("getLocation");
                Location loc = (Location) getLoc.invoke(holo);
                if (loc != null) {
                    Location target = visible ? loc.clone().add(0, 500, 0) : loc.clone().subtract(0, 500, 0);
                    Method moveHolo = dhApi.getMethod("moveHologram", String.class, Location.class);
                    moveHolo.invoke(null, holoName, target);
                }
            }
        } catch (Exception ignored) {}
    }

    private ArmorStand spawnHologramStand(Location loc, String text, ItemStack helmet, boolean small) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setMarker(true);
        stand.setSmall(small);
        stand.customName(TextUtil.color(text));
        stand.setCustomNameVisible(true);
        if (stand.getEquipment() != null && helmet != null) stand.getEquipment().setHelmet(helmet);
        activeEntities.add(stand.getUniqueId());
        return stand;
    }

    private void removeStand(ArmorStand stand) {
        if (stand != null && !stand.isDead()) {
            activeEntities.remove(stand.getUniqueId());
            stand.remove();
        }
    }

    public void cleanupAll() {
        for (UUID uuid : new HashSet<>(activeEntities)) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) entity.remove();
        }
        for (String type : List.of("free", "donate", "magmustik", "titles")) {
            setDecentHologramVisible(type, true);
        }
        activeEntities.clear();
        busyBlocks.clear();
        rollingPlayers.clear();
    }
}
