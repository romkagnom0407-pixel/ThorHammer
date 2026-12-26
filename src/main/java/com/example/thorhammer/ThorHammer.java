package com.example.thorhammer;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public class ThorHammer extends JavaPlugin implements Listener {

    private final Set<UUID> thors = new HashSet<>();
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();
    private final String HAMMER_NAME = ChatColor.GOLD + "" + ChatColor.BOLD + "Молот Тора";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadThorsFromConfig();

        Bukkit.getPluginManager().registerEvents(this, this);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isThor(player)) {
                setupThorStats(player);
            }
        }

        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (isThor(player) && isThorHammer(player.getInventory().getItemInMainHand())) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.FAST_DIGGING, 40, 24, true, false));
                }
            }
        }, 0L, 20L);
    }

    private void loadThorsFromConfig() {
        thors.clear();
        List<String> uuidStrings = getConfig().getStringList("thors");
        for (String str : uuidStrings) {
            try {
                thors.add(UUID.fromString(str));
            } catch (IllegalArgumentException ignored) {}
        }
    }

    private void saveThorsToConfig() {
        List<String> uuidStrings = new ArrayList<>();
        for (UUID uuid : thors) {
            uuidStrings.add(uuid.toString());
        }
        getConfig().set("thors", uuidStrings);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("thor")) {
            if (args.length != 1) {
                sender.sendMessage(ChatColor.RED + "Использование: /thor <ник>");
                return true;
            }
            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Игрок должен быть онлайн для выдачи молота.");
                return true;
            }

            thors.add(target.getUniqueId());
            saveThorsToConfig();

            setupThorStats(target);
            target.getInventory().addItem(createThorHammer());
            target.sendMessage(ChatColor.AQUA + "Вы стали Тором! Молот и силы выданы навсегда.");
            sender.sendMessage(ChatColor.GREEN + "Игрок " + target.getName() + " назначен Тором.");
            return true;
        }

        if (command.getName().equalsIgnoreCase("unthor")) {
            if (args.length != 1) {
                sender.sendMessage(ChatColor.RED + "Использование: /unthor <ник>");
                return true;
            }

            @SuppressWarnings("deprecation")
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
            UUID targetUUID = target.getUniqueId();

            if (!thors.contains(targetUUID)) {
                sender.sendMessage(ChatColor.RED + "Этот игрок не является Тором.");
                return true;
            }

            thors.remove(targetUUID);
            saveThorsToConfig();

            if (target.isOnline() && target.getPlayer() != null) {
                removeThorStats(target.getPlayer());
                target.getPlayer().sendMessage(ChatColor.RED + "Вы были лишены силы Тора!");
            }

            sender.sendMessage(ChatColor.YELLOW + "Игрок " + args[0] + " лишен прав и статуса Тора.");
            return true;
        }

        return false;
    }

    private void setupThorStats(Player player) {
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(30.0);
        if (player.getHealth() > 20.0) {
            player.setHealth(30.0);
        }

        player.setAllowFlight(true);
        player.setFlySpeed(0.3f);

        if (!attachments.containsKey(player.getUniqueId())) {
            PermissionAttachment attachment = player.addAttachment(this);
            attachment.setPermission("minecraft.command.weather", true);
            attachments.put(player.getUniqueId(), attachment);
        }
    }

    private void removeThorStats(Player player) {
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(20.0);
        if (player.getHealth() > 20.0) {
            player.setHealth(20.0);
        }

        player.setFlySpeed(0.1f);
        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setAllowFlight(false);
            player.setFlying(false);
        }

        PermissionAttachment attachment = attachments.remove(player.getUniqueId());
        if (attachment != null) {
            player.removeAttachment(attachment);
        }

        for (ItemStack item : player.getInventory().getContents()) {
            if (isThorHammer(item)) {
                player.getInventory().remove(item);
            }
        }
        if (isThorHammer(player.getInventory().getItemInOffHand())) {
            player.getInventory().setItemInOffHand(null);
        }
    }

    private ItemStack createThorHammer() {
        ItemStack hammer = new ItemStack(Material.DIAMOND_AXE);
        ItemMeta meta = hammer.getItemMeta();

        meta.setDisplayName(HAMMER_NAME);
        meta.setLore(Collections.singletonList(ChatColor.GRAY + "Поднять сие оружие сможет лишь достойный."));
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

        meta.addUnsafeEnchantment(Enchantment.DAMAGE_ALL, 100);
        meta.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 10);
        meta.addUnsafeEnchantment(Enchantment.LOOT_BONUS_MOBS, 6);
        meta.addUnsafeEnchantment(Enchantment.DIG_SPEED, 10);

        hammer.setItemMeta(meta);
        return hammer;
    }

    private boolean isThor(Player player) {
        return thors.contains(player.getUniqueId());
    }

    private boolean isThorHammer(ItemStack item) {
        if (item == null || item.getType() != Material.DIAMOND_AXE || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta.hasDisplayName() && meta.getDisplayName().equals(HAMMER_NAME);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (isThor(player)) {
            setupThorStats(player);
        } else {
            removeThorStats(player);
        }
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!isThor(player)) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!isThorHammer(player.getInventory().getItemInMainHand())) return;

        Block targetBlock = player.getTargetBlock(null, 100);
        if (targetBlock != null && targetBlock.getType() != Material.AIR) {
            targetBlock.getWorld().strikeLightning(targetBlock.getLocation());
        }
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();

        if (isThorHammer(event.getItem().getItemStack()) && !isThor(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();

        if (isThorHammer(event.getCurrentItem()) || isThorHammer(event.getCursor())) {
            if (!isThor(player)) {
                event.setCancelled(true);
            }
            if (event.getClickedInventory() != null && event.getClickedInventory() != player.getInventory()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (isThorHammer(event.getItemDrop().getItemStack()) && !isThor(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
