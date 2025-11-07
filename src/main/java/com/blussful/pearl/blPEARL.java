package com.blussful.pearl;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class blPEARL extends JavaPlugin implements Listener {

    private double bounceSpeed;
    private List<Material> bounceBlocks;
    private boolean allowPhaseThrough;

    @Override
    public void onEnable() {
        File pluginFolder = new File(getDataFolder(), "");
        if (!pluginFolder.exists()) {
            pluginFolder.mkdirs();
            getLogger().info("Папка плагина создана: " + pluginFolder.getPath());
        }

        saveDefaultConfig();
        loadConfig();

        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("blPEARL загружен!");
    }

    @Override
    public void onDisable() {
        getLogger().info("blPEARL выгружен!");
    }

    private void loadConfig() {
        bounceSpeed = getConfig().getDouble("bounce-speed", 0.8);
        bounceBlocks = new ArrayList<>();
        List<String> blockNames = getConfig().getStringList("bounce-blocks");
        for (String blockName : blockNames) {
            try {
                bounceBlocks.add(Material.valueOf(blockName.toUpperCase()));
            } catch (IllegalArgumentException e) {
                getLogger().warning("Неизвестный блок в конфиге: " + blockName);
            }
        }
        allowPhaseThrough = getConfig().getBoolean("allow-phase-through", false);
    }

    // === Рикошет пёрла ===
    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof EnderPearl)) return;

        EnderPearl pearl = (EnderPearl) event.getEntity();
        Block hitBlock = event.getHitBlock();
        if (hitBlock == null) return;

        // если блок не в списке рикошета — ничего
        if (!bounceBlocks.contains(hitBlock.getType())) return;

        event.setCancelled(true);

        Vector velocity = pearl.getVelocity();
        Location loc = pearl.getLocation();
        Vector normal = getNormal(event.getHitBlockFace());
        double dotProduct = velocity.dot(normal);
        Vector reflection = velocity.subtract(normal.multiply(2 * dotProduct)).multiply(bounceSpeed);

        pearl.remove();

        EnderPearl newPearl = loc.getWorld().spawn(loc, EnderPearl.class);
        newPearl.setShooter(pearl.getShooter());
        newPearl.setVelocity(reflection);
    }

    // === Телепортация игрока ===
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (allowPhaseThrough) return;
        if (event.getCause() != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return;

        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();

        // Проверяем место назначения — нельзя в блок
        if (isInsideBlock(to)) {
            event.setCancelled(true);
            player.sendMessage("§cНельзя телепортироваться в блок!");
            return;
        }

        // Через 2 секунды проверяем, не застрял ли игрок
        Location safeLoc = from.clone();
        getServer().getScheduler().runTaskLater(this, () -> {
            if (isInsideBlock(player.getLocation())) {
                player.teleport(safeLoc);
                player.sendMessage("§cТы застрял — возвращаю обратно!");
            }
        }, 40L); // 2 секунды (40 тиков)
    }

    // === Проверка, застрял ли игрок в блоке ===
    private boolean isInsideBlock(Location loc) {
        World world = loc.getWorld();
        if (world == null) return true;

        double minX = loc.getX() - 0.3;
        double maxX = loc.getX() + 0.3;
        double minY = loc.getY();
        double maxY = loc.getY() + 1.8;
        double minZ = loc.getZ() - 0.3;
        double maxZ = loc.getZ() + 0.3;

        for (double x = minX; x <= maxX; x += 0.3) {
            for (double y = minY; y <= maxY; y += 0.3) {
                for (double z = minZ; z <= maxZ; z += 0.3) {
                    Block b = world.getBlockAt(new Location(world, x, y, z));
                    if (b.getType().isSolid()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // === Нормаль поверхности ===
    private Vector getNormal(org.bukkit.block.BlockFace face) {
        if (face == null) return new Vector(0, 1, 0);
        switch (face) {
            case UP: return new Vector(0, 1, 0);
            case DOWN: return new Vector(0, -1, 0);
            case NORTH: return new Vector(0, 0, -1);
            case SOUTH: return new Vector(0, 0, 1);
            case EAST: return new Vector(1, 0, 0);
            case WEST: return new Vector(-1, 0, 0);
            default: return new Vector(0, 1, 0);
        }
    }

    // === Команда для перезагрузки ===
    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("blpearl-reload")) {
            if (!sender.hasPermission("blpearl.reload")) {
                sender.sendMessage("§cУ вас нет прав!");
                return true;
            }
            reloadConfig();
            loadConfig();
            sender.sendMessage("§aКонфиг перезагружен!");
            return true;
        }
        return false;
    }
}
