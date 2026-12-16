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
        if (modes.isEmpty()) modes = List.of("WORLD_CIRCLE", "WORLD_JUMP");
        String chosen = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));

        rollingPlayers.add(player.getUniqueId());
        busyBlocks.add(blockLoc.getBlock().getLocation());
        setDecentHologramVisible(type, false);

        if ("WORLD_JUMP".equalsIgnoreCase(chosen)) {
            playWorldJump(player, type, blockLoc, pool, winner);
        } else {
            playWorldCircle(player, type, blockLoc, pool, winner);
        }
    }

    private void playWorldCircle(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.25, 0.5);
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

                    winner.action().run();

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            removeStand(winStand);
                            finishRoll(player, type, blockLoc);
                        }
                    }.runTaskLater(plugin, 40L);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
                        }
        private void playWorldJump(Player player, String type, Location blockLoc,
                               List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.getBlock().getLocation().add(0.5, 1.15, 0.5);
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
                    winner.action().run();

                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            removeStand(stand);
                            finishRoll(player, type, blockLoc);
                        }
                    }.runTaskLater(plugin, 40L);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void finishRoll(Player player, String type, Location blockLoc) {
        rollingPlayers.remove(player.getUniqueId());
        if (blockLoc != null) {
            busyBlocks.remove(blockLoc.getBlock().getLocation());
        }
        setDecentHologramVisible(type, true);
    }

    private void setDecentHologramVisible(String type, boolean visible) {
        if (!Bukkit.getPluginManager().isPluginEnabled("DecentHolograms")) return;
        String holoName = plugin.getConfig().getString("cases." + type.toLowerCase() + ".hologram-name", type.toLowerCase());
        try {
            Class<?> dhApi = Class.forName("eu.decentsoftware.holograms.api.DHAPI");
            Method getHolo = dhApi.getMethod("getHologram", String.class);
            Object holo = getHolo.invoke(null, holoName);
            if (holo != null) {
                if (visible) {
                    holo.getClass().getMethod("showAll").invoke(holo);
                } else {
                    holo.getClass().getMethod("hideAll").invoke(holo);
                }
            }
        } catch (Exception ignored) {}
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

                                   
