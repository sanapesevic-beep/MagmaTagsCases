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
            lines = List.of("&6КЕЙС " + cleanType.toUpperCase(Locale.ROOT), "&7Нажми чтобы открыть");
        }

        double yOffset = plugin.getConfig().getDouble("cases." + cleanType + ".hologram-y", 1.70);
        Location holoLoc = key.clone().add(0.5, yOffset, 0.5);

        TextDisplay display = (TextDisplay) key.getWorld().spawnEntity(holoLoc, EntityType.TEXT_DISPLAY);
        display.setBillboard(Display.Billboard.CENTER);
        display.setSeeThrough(true);
        display.setShadowed(true);
        display.setAlignment(TextDisplay.TextAlignment.CENTER);
        display.setDefaultBackground(false);
        display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f),
                new AxisAngle4f(),
                new Vector3f(1.25f, 1.25f, 1.25f),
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

        List<CaseManager.RewardEntry> safePool = (pool == null || pool.isEmpty())
                ? List.of(winner)
                : pool;

        List<String> modes = plugin.getConfig().getStringList("settings.animations");
        if (modes.isEmpty()) {
            modes = List.of(
                    "WORLD_CIRCLE", "WORLD_JUMP", "WORLD_SPIRAL", "WORLD_WHEEL",
                    "WORLD_HELIX", "WORLD_BURST", "WORLD_ORBIT_WAVE", "WORLD_VORTEX"
            );
        }
        String chosen = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));

        rollingPlayers.add(player.getUniqueId());
        busyBlocks.add(key);
        hideCaseHologramForAnimation(type, key);

        switch (chosen.toUpperCase(Locale.ROOT)) {
            case "WORLD_JUMP" -> playWorldJump(player, type, key, safePool, winner);
            case "WORLD_SPIRAL" -> playWorldSpiral(player, type, key, safePool, winner);
            case "WORLD_WHEEL" -> playWorldWheel(player, type, key, safePool, winner);
            case "WORLD_HELIX" -> playWorldHelix(player, type, key, safePool, winner);
            case "WORLD_BURST" -> playWorldBurst(player, type, key, safePool, winner);
            case "WORLD_ORBIT_WAVE" -> playWorldOrbitWave(player, type, key, safePool, winner);
            case "WORLD_VORTEX" -> playWorldVortex(player, type, key, safePool, winner);
            default -> playWorldCircle(player, type, key, safePool, winner);
        }
    }

    private void playWorldCircle(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.00, 0.5);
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
            double speed = 0.30;
            int step = 0;

            @Override
            public void run() {
                step++;
                angle += speed;
                if (step > 42) speed *= 0.94;

                double radius = 1.4;
                double waveY = Math.sin(step * 0.16) * 0.18;
                for (int i = 0; i < stands.size(); i++) {
                    double currentAngle = angle + (2 * Math.PI * i / stands.size());
                    double x = center.getX() + radius * Math.cos(currentAngle);
                    double z = center.getZ() + radius * Math.sin(currentAngle);
                    Location itemLoc = new Location(world, x, center.getY() + waveY, z);
                    stands.get(i).teleport(itemLoc);
                    if (step % 4 == 0) {
                        world.spawnParticle(Particle.END_ROD, itemLoc.clone().add(0, 0.45, 0), 1, 0, 0, 0, 0.01);
                    }
                }

                if (step % 2 == 0) {
                    spawnRingParticles(world, center.clone().add(0, -0.35, 0), 1.35, 12, Particle.FLAME);
                }
                if (step % 3 == 0) {
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.85f, 1.3f + (step * 0.005f));
                }

                if (step >= 88) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) removeStand(stands.get(i));
                    elevateWinner(player, type, blockLoc, center, stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldWheel(Player player, String type, Location blockLoc,
                                List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.25, 0.5);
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
            double speed = 0.28;
            int step = 0;

            @Override
            public void run() {
                step++;
                angle += speed;
                if (step > 42) speed *= 0.94;

                double radius = 1.05;
                for (int i = 0; i < stands.size(); i++) {
                    double curAngle = angle + (2 * Math.PI * i / stands.size());
                    double horiz = radius * Math.cos(curAngle);
                    double vert = radius * Math.sin(curAngle) * 0.55;
                    Location loc = new Location(world,
                            center.getX() + dirX * horiz,
                            center.getY() + vert,
                            center.getZ() + dirZ * horiz);
                    stands.get(i).teleport(loc);
                }

                if (step % 3 == 0) {
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 10, 0.45, 0.3, 0.45, 0.03);
                    world.spawnParticle(Particle.ELECTRIC_SPARK, center, 6, 0.5, 0.35, 0.5, 0.04);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_BELL, 0.75f, 1.35f);
                }

                if (step >= 88) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) removeStand(stands.get(i));
                    elevateWinner(player, type, blockLoc, center, stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldSpiral(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location base = blockLoc.clone().add(0.5, 0.65, 0.5);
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
                double progress = step / 68.0;
                double angle = step * 0.38;
                double radius = (1.0 - progress) * 1.15;
                double yOffset = Math.min(0.55, progress * 0.75);

                Location loc = new Location(world,
                        base.getX() + radius * Math.cos(angle),
                        base.getY() + yOffset,
                        base.getZ() + radius * Math.sin(angle));
                stand.teleport(loc);

                for (int k = 0; k < 2; k++) {
                    double pAngle = angle + k * Math.PI;
                    Location pLoc = new Location(world,
                            base.getX() + (radius + 0.25) * Math.cos(pAngle),
                            base.getY() + yOffset + 0.30,
                            base.getZ() + (radius + 0.25) * Math.sin(pAngle));
                    world.spawnParticle(Particle.WITCH, pLoc, 2, 0.04, 0.04, 0.04, 0.01);
                }

                if (step % 4 == 0) {
                    CaseManager.RewardEntry rand = (step >= 62) ? winner : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    stand.customName(TextUtil.color(rand.display()));
                    if (stand.getEquipment() != null) stand.getEquipment().setHelmet(rand.icon());
                    world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.85f, 0.8f + (float) progress);
                }

                if (step >= 68) {
                    cancel();
                    elevateWinner(player, type, blockLoc, base.clone().add(0, 0.55, 0), stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldJump(Player player, String type, Location blockLoc,
                               List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 0.95, 0.5);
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

                CaseManager.RewardEntry current = (step >= 26)
                        ? winner
                        : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));

                double hop = Math.abs(Math.sin(step * 0.65)) * 0.35;
                stand.teleport(center.clone().add(0, hop, 0));
                stand.customName(TextUtil.color(current.display()));
                if (stand.getEquipment() != null) stand.getEquipment().setHelmet(current.icon());

                world.playSound(center, Sound.BLOCK_NOTE_BLOCK_PLING, 0.85f, 1.0f + (step * 0.03f));
                spawnRingParticles(world, center.clone().add(0, -0.2, 0), 0.9, 10, Particle.END_ROD);

                if (step > 12) delay = 4;
                if (step > 19) delay = 7;

                if (step >= 26) {
                    cancel();
                    elevateWinner(player, type, blockLoc, center, stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
        private void playWorldHelix(Player player, String type, Location blockLoc,
                                List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location base = blockLoc.clone().add(0.5, 0.80, 0.5);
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
                double t = step * 0.25;
                double y = Math.sin(step * 0.12) * 0.25 + 0.25;
                stand.teleport(base.clone().add(0, y, 0));

                for (int i = 0; i < 3; i++) {
                    double a = t + (2 * Math.PI * i / 3.0);
                    Location p = base.clone().add(Math.cos(a) * 1.15, y + 0.20, Math.sin(a) * 1.15);
                    world.spawnParticle(Particle.PORTAL, p, 2, 0.02, 0.02, 0.02, 0.01);
                }

                if (step % 5 == 0) {
                    CaseManager.RewardEntry cur = (step >= 65) ? winner : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    stand.customName(TextUtil.color(cur.display()));
                    if (stand.getEquipment() != null) stand.getEquipment().setHelmet(cur.icon());
                    world.playSound(base, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.0f + (step * 0.008f));
                }

                if (step >= 72) {
                    cancel();
                    elevateWinner(player, type, blockLoc, base.clone().add(0, 0.35, 0), stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldBurst(Player player, String type, Location blockLoc,
                                List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.05, 0.5);
        World world = center.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

        ArmorStand stand = spawnHologramStand(center, pool.get(0).display(), pool.get(0).icon(), true);

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                double pulse = 0.7 + Math.sin(step * 0.35) * 0.55;
                spawnRingParticles(world, center.clone().add(0, -0.25, 0), pulse, 14, Particle.FIREWORK);

                if (step % 4 == 0) {
                    CaseManager.RewardEntry cur = (step >= 50) ? winner : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    stand.customName(TextUtil.color(cur.display()));
                    if (stand.getEquipment() != null) stand.getEquipment().setHelmet(cur.icon());
                    world.playSound(center, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 0.9f + (step * 0.015f));
                }

                if (step >= 56) {
                    cancel();
                    elevateWinner(player, type, blockLoc, center, stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldOrbitWave(Player player, String type, Location blockLoc,
                                    List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.05, 0.5);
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

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                double baseAngle = step * 0.19;
                for (int i = 0; i < stands.size(); i++) {
                    double a = baseAngle + (2 * Math.PI * i / stands.size());
                    double radius = 1.25 + Math.sin(step * 0.15 + i) * 0.35;
                    double y = Math.cos(step * 0.22 + i * 1.1) * 0.35;
                    Location loc = new Location(world,
                            center.getX() + Math.cos(a) * radius,
                            center.getY() + y,
                            center.getZ() + Math.sin(a) * radius);
                    stands.get(i).teleport(loc);
                }

                if (step % 4 == 0) {
                    world.spawnParticle(Particle.DRAGON_BREATH, center.clone().add(0, 0.2, 0), 5, 0.5, 0.2, 0.5, 0.01);
                    world.playSound(center, Sound.BLOCK_NOTE_BLOCK_HARP, 0.8f, 1.0f + (step * 0.008f));
                }

                if (step >= 82) {
                    cancel();
                    for (int i = 1; i < stands.size(); i++) removeStand(stands.get(i));
                    elevateWinner(player, type, blockLoc, center, stands.get(0), winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void playWorldVortex(Player player, String type, Location blockLoc,
                                 List<CaseManager.RewardEntry> pool, CaseManager.RewardEntry winner) {
        Location center = blockLoc.clone().add(0.5, 1.10, 0.5);
        World world = center.getWorld();
        if (world == null) {
            releaseAnimationLock(player, blockLoc);
            return;
        }

        ArmorStand stand = spawnHologramStand(center, pool.get(0).display(), pool.get(0).icon(), true);

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                step++;
                double t = step / 74.0;
                double radius = (1.0 - t) * 1.8;
                double angle = step * 0.45;
                double y = (1.0 - t) * 0.9;

                Location loc = new Location(world,
                        center.getX() + Math.cos(angle) * radius,
                        center.getY() + y,
                        center.getZ() + Math.sin(angle) * radius);
                stand.teleport(loc);

                if (step % 3 == 0) {
                    CaseManager.RewardEntry cur = (step >= 68) ? winner : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                    stand.customName(TextUtil.color(cur.display()));
                    if (stand.getEquipment() != null) stand.getEquipment().setHelmet(cur.icon());
                    world.spawnParticle(Particle.REVERSE_PORTAL, loc, 6, 0.25, 0.25, 0.25, 0.03);
                    world.playSound(center, Sound.ENTITY_ENDERMAN_TELEPORT, 0.35f, 1.4f);
                }

                if (step >= 74) {
                    cancel();
                    elevateWinner(player, type, blockLoc, center, stand, winner);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void elevateWinner(Player player, String type, Location blockLoc, Location center,
                               ArmorStand winStand, CaseManager.RewardEntry winner) {
        World world = center.getWorld();
        Location winLoc = blockLoc.clone().add(0.5, 1.20, 0.5);

        winStand.setSmall(false);
        winStand.customName(TextUtil.color("&#FFAA00★ " + winner.display() + " &#FFAA00★"));
        if (winStand.getEquipment() != null) winStand.getEquipment().setHelmet(winner.icon());
        winStand.teleport(winLoc);

        if (world != null) {
            spawnRingParticles(world, winLoc.clone().add(0, 0.15, 0), 0.85, 18, Particle.TOTEM_OF_UNDYING);
            world.spawnParticle(Particle.FIREWORK, winLoc.clone().add(0, 0.40, 0), 22, 0.35, 0.25, 0.35, 0.08);
            world.playSound(winLoc, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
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

    private void spawnRingParticles(World world, Location center, double radius, int points, Particle particle) {
        for (int i = 0; i < points; i++) {
            double angle = (2 * Math.PI * i) / points;
            Location loc = new Location(world,
                    center.getX() + radius * Math.cos(angle),
                    center.getY(),
                    center.getZ() + radius * Math.sin(angle));
            world.spawnParticle(particle, loc, 1, 0, 0, 0, 0.01);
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
