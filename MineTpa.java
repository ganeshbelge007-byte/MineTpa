package com.minetpa;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public final class MineTpa extends JavaPlugin implements Listener, CommandExecutor {
    private final Map<UUID, UUID> incoming = new HashMap<>();
    private final Map<UUID, UUID> outgoing = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, BukkitTask> expiries = new HashMap<>();
    private final String MENU = "§8✦ §b§lMINE TPA §8✦";

    @Override public void onEnable() {
        saveDefaultConfig();
        for (String cmd : List.of("tpa", "tpaccept", "tpdeny", "tpacancel")) {
            Objects.requireNonNull(getCommand(cmd)).setExecutor(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("MineTpa enabled.");
    }

    @Override public void onDisable() {
        expiries.values().forEach(BukkitTask::cancel);
        incoming.clear(); outgoing.clear(); expiries.clear();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        if (!p.hasPermission("minetpa.use")) { p.sendMessage("§cNo permission."); return true; }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "tpa" -> {
                if (args.length > 0) {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) msg(p, "offline");
                    else sendRequest(p, target);
                } else openMenu(p);
            }
            case "tpaccept" -> accept(p);
            case "tpdeny" -> deny(p);
            case "tpacancel" -> cancel(p);
        }
        return true;
    }

    private void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, MENU);
        ItemStack pane = item(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i=0;i<27;i++) inv.setItem(i, pane);
        inv.setItem(10, item(Material.ENDER_PEARL, "§b§lSend TPA", "§7Choose a player", "§8Click to select"));
        inv.setItem(13, item(Material.LIME_DYE, "§a§lAccept Request", "§7Accept your latest incoming request"));
        inv.setItem(15, item(Material.RED_DYE, "§c§lDeny Request", "§7Deny your latest incoming request"));
        inv.setItem(22, item(Material.BARRIER, "§cCancel outgoing request"));
        p.openInventory(inv);
    }

    private void openPlayers(Player p) {
        List<Player> targets = Bukkit.getOnlinePlayers().stream().filter(t -> !t.equals(p))
                .sorted(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER)).toList();
        int size = Math.max(27, Math.min(54, ((targets.size()+8)/9)*9));
        Inventory inv = Bukkit.createInventory(null, size, "§8Select a player");
        for (int i=0;i<targets.size() && i<size;i++) {
            Player t=targets.get(i);
            inv.setItem(i, item(Material.PLAYER_HEAD, "§b§l"+t.getName(), "§7Click to send a request"));
        }
        p.openInventory(inv);
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title=e.getView().getTitle();
        if (!title.equals(MENU) && !title.equals("§8Select a player")) return;
        e.setCancelled(true);
        if (e.getCurrentItem()==null || !e.getCurrentItem().hasItemMeta()) return;
        String name=ChatColor.stripColor(e.getCurrentItem().getItemMeta().getDisplayName());
        if (title.equals(MENU)) {
            switch (e.getSlot()) {
                case 10 -> openPlayers(p);
                case 13 -> accept(p);
                case 15 -> deny(p);
                case 22 -> cancel(p);
            }
        } else {
            Player target=Bukkit.getPlayerExact(name);
            if (target!=null && !target.equals(p)) { sendRequest(p,target); p.closeInventory(); }
        }
    }

    private void sendRequest(Player from, Player to) {
        if (from.equals(to)) { msg(from,"self"); return; }
        long now=System.currentTimeMillis(), until=cooldowns.getOrDefault(from.getUniqueId(),0L);
        if (until>now) { from.sendMessage(color(getConfig().getString("messages.cooldown")).replace("%seconds%", String.valueOf((until-now+999)/1000))); return; }
        UUID old=outgoing.get(from.getUniqueId());
        if(old!=null) clearRequest(from.getUniqueId(), old);
        incoming.put(to.getUniqueId(), from.getUniqueId());
        outgoing.put(from.getUniqueId(), to.getUniqueId());
        msg(from,"sent", "%player%",to.getName());
        msg(to,"received", "%player%",from.getName());
        int expiry=Math.max(5,getConfig().getInt("request-expiry-seconds",60));
        BukkitTask task=Bukkit.getScheduler().runTaskLater(this, () -> {
            if (Objects.equals(incoming.get(to.getUniqueId()),from.getUniqueId())) {
                clearRequest(from.getUniqueId(),to.getUniqueId());
                if(from.isOnline()) msg(from,"expired");
                if(to.isOnline()) msg(to,"expired");
            }
        }, expiry*20L);
        expiries.put(from.getUniqueId(),task);
        cooldowns.put(from.getUniqueId(), now + Math.max(0,getConfig().getInt("cooldown-seconds",5))*1000L);
    }

    private void accept(Player target) {
        UUID fromId=incoming.get(target.getUniqueId());
        if(fromId==null) { msg(target,"no-request"); return; }
        Player from=Bukkit.getPlayer(fromId);
        if(from==null) { clearRequest(fromId,target.getUniqueId()); msg(target,"offline"); return; }
        clearRequest(fromId,target.getUniqueId());
        msg(target,"accepted"); msg(from,"accepted");
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if(from.isOnline() && target.isOnline() && from.getWorld().equals(target.getWorld()))
                from.teleportAsync(target.getLocation());
            else if(from.isOnline() && target.isOnline()) from.teleportAsync(target.getLocation());
        }, 40L);
        from.playSound(from.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT,1f,1f);
    }

    private void deny(Player target) {
        UUID from=incoming.get(target.getUniqueId());
        if(from==null) { msg(target,"no-request"); return; }
        Player sender=Bukkit.getPlayer(from);
        clearRequest(from,target.getUniqueId());
        msg(target,"denied");
        if(sender!=null) msg(sender,"denied");
    }

    private void cancel(Player from) {
        UUID to=outgoing.get(from.getUniqueId());
        if(to==null) { msg(from,"no-request"); return; }
        Player target=Bukkit.getPlayer(to);
        clearRequest(from.getUniqueId(),to);
        msg(from,"cancelled");
        if(target!=null) msg(target,"cancelled");
    }

    private void clearRequest(UUID from, UUID to) {
        if(Objects.equals(outgoing.get(from),to)) outgoing.remove(from);
        if(Objects.equals(incoming.get(to),from)) incoming.remove(to);
        BukkitTask task=expiries.remove(from); if(task!=null) task.cancel();
    }

    private ItemStack item(Material material, String name, String... lore) {
        ItemStack stack=new ItemStack(material); ItemMeta meta=stack.getItemMeta();
        meta.setDisplayName(name); meta.setLore(Arrays.asList(lore)); stack.setItemMeta(meta); return stack;
    }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s==null?"":s); }
    private void msg(Player p,String key,String... replace) {
        String s=color(getConfig().getString("messages."+key));
        for(int i=0;i+1<replace.length;i+=2) s=s.replace(replace[i],replace[i+1]);
        p.sendMessage(s);
    }
}
