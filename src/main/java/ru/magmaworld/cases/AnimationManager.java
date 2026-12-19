package ru.magmaworld.cases;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class AnimationManager {

    private final MagmaCases plugin;
    private final Set<Location> busyBlocks = new HashSet<>();
    private final Set<UUID> activeEntities = new HashSet<>();
    private final Set<UUID> rollingPlayers = new HashSet<>();

    // Встроенные голограммы по нормализованной координате блока кейса
    private final Map<Location, TextDisplay> caseHolograms = new ConcurrentHashMap<>();
    private final Map<Location, String> hiddenHologramTypes = new ConcurrentHashMap<>();

    public AnimationManager(MagmaCases plugin) {
        this.plugin = plugin;
    }

    public boolean isBlockBusy(Location loc) {
        return loc != null && busyBlocks.contains(normalizeBlockLoc(loc));
    }

    public boolean isPlayerRolling(UUID uuid) {
        return rollingPlayers.contains(uuid);
    }

    private Location normalizeBlockLoc(Location loc) {
        Block b = loc.getBlock();
        return new Location(b.getWorld(), b.getX(), b.getY(), b.getZ());
    }

    public void spawnOrUpdateCaseHologram(String type, Location blockLoc) {
        if (blockLoc == null || blockLoc.getWorld() == null) return;
        Location key = normalizeBlockLoc(blockLoc);
        String cleanType = type.toLowerCase(Locale.ROOT);

        removeCaseHologram(key);

        List<String> lines = plugin.getConfig().getStringList("cases." + cleanType + ".hologram");
        if (lines.isEmpty()) {
            lines = List.of("&6КЕЙС " + cleanType.toUpperCase(Locale.ROOT), "&7Нажми, чтобы открыть");
        }

        double yOffset = plugin.getConfig().getDouble("cases." + cleanType + ".hologram-y", 1.45);
        Location holoLoc = key.clone().add(0.5, yOffset, 0.5);

        TextDisplay display = (TextDisplay) key.getWorld().spawnEntity(holoLoc, EntityType.TEXT_DISPLAY);
        display.setBillboard(Display.Billboard.CENTER);
        display.setSeeThrough(false);
        display.setShadowed(true);
        display.setAlignment(TextDisplay.TextAlignment.CENTER);
        display.setBackgroundColor(Color.fromARGB(110, 15, 15, 20));
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(),
                new Vector3f(1.05f, 1.05f, 1.05f),
                new AxisAngle4f()
        ));
        display.text(TextUtil.colorMultiline(lines));

        caseHolograms.put(key, display);
        activeEntities.add(display.getUniqueId());
    }

    public void removeCaseHologram(Location blockLoc) {
        if (blockLoc == null) return;
        Location key = normalizeBlockLoc(blockLoc);
        TextDisplay existing = caseHolograms.remove(key);
        if (existing != null && !existing.isDead()) {
            activeEntities.remove(existing.getUniqueId());
            existing.remove();
        }
    }

    public void clearCaseHolograms() {
        for (Location loc : new ArrayList<>(caseHolograms.keySet())) {
            removeCaseHologram(loc);
        }
        hiddenHologramTypes.clear();
    }

    private void hideCaseHologramForAnimation(String type, Location blockLoc) {
        if (blockLoc == null) return;
        Location key = normalizeBlockLoc(blockLoc);
        hiddenHologramTypes.put(key, type.toLowerCase(Locale.ROOT));
        removeCaseHologram(key);
    }

    private void restoreCaseHologramAfterAnimation(Location blockLoc) {
        if (blockLoc == null) return;
        Location key = normalizeBlockLoc(blockLoc);
        String type = hiddenHologramTypes.remove(key);
        if (type == null) return;
        spawnOrUpdateCaseHologram(type, key);
    }

    public void startRandomAnimation(Player player, String type, Location blockLoc,
                                     List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        if (blockLoc == null) return;
        Location key = normalizeBlockLoc(blockLoc);

        List<String> modes = plugin.getConfig().getStringList("settings.animations");
        if (modes.isEmpty()) {
            modes = List.of("WORLD_CIRCLE", "WORLD_JUMP", "WORLD_SPIRAL", "WORLD_WHEEL");
        }
        String chosen = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));

        rollingPlayers.add(player.getUniqueId());
        busyBlocks.add(key);
        hideCaseHologramForAnimation(type, key);

        switch (chosen.toUpperCase(Locale.ROOT)) {
            case "WORLD_JUMP" -> playWorldJump(player, type, key, pool, winner);
            case "WORLD_SPIRAL" -> playWorldSpiral(player, type, key, pool, winner);
            case "WORLD_WHEEL" -> playWorldWheel(player, type, key, pool, winner);
            default -> playWorldCircle(player, type, key, pool, winner);
        }
    }

    private void playWorldCircle(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.15, 0.5);
        World world = center.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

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

    private void playWorldWheel(Player player, String type, Location blockLoc,
                                List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.8, 0.5);
        World world = center.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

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
                    elevateWinner(player, type, blockLoc, blockLoc.clone().add(0.5, 1.15, 0.5), stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldSpiral(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location base = blockLoc.clone().add(0.5, 0.8, 0.5);
        World world = base.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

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

    private void playWorldJump(Player player, String type, Location blockLoc,
                               List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.15, 0.5);
        World world = center.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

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

        try {
            winner.action().run();
        } finally {
            new BukkitRunnable() {
                @Override
                public void run() {
                    removeStand(winStand);
                    releaseAnimationLock(player, blockLoc);
                }
            }.runTaskLater(plugin, 45L);
        }
    }

    private void releaseAnimationLock(Player player, Location blockLoc) {
        rollingPlayers.remove(player.getUniqueId());
        if (blockLoc != null) {
            Location key = normalizeBlockLoc(blockLoc);
            busyBlocks.remove(key);
            restoreCaseHologramAfterAnimation(key);
        }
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
        caseHolograms.clear();
        hiddenHologramTypes.clear();
        activeEntities.clear();
        busyBlocks.clear();
        rollingPlayers.clear();
    }
}
