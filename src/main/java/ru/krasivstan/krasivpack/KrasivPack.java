package ru.krasivstan.krasivpack;

import com.viaversion.viaversion.api.Via;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class KrasivPack extends JavaPlugin implements Listener {
    // ViaVersion protocol IDs. Some releases intentionally share one protocol.
    private static final Map<Integer, String> PROTOCOL_TO_CONFIG_VERSION = new HashMap<>();
    static {
        PROTOCOL_TO_CONFIG_VERSION.put(763, "1.20.1");
        PROTOCOL_TO_CONFIG_VERSION.put(764, "1.20.2");
        PROTOCOL_TO_CONFIG_VERSION.put(765, "1.20.4"); // also 1.20.3
        PROTOCOL_TO_CONFIG_VERSION.put(766, "1.20.6"); // also 1.20.5
        PROTOCOL_TO_CONFIG_VERSION.put(767, "1.21.1"); // also 1.21
        PROTOCOL_TO_CONFIG_VERSION.put(768, "1.21.3"); // also 1.21.2
        PROTOCOL_TO_CONFIG_VERSION.put(769, "1.21.4");
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (Bukkit.getPluginManager().getPlugin("ViaVersion") == null) {
            getLogger().severe("ViaVersion is required. KrasivPack will disable itself.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("KrasivPack enabled. Configure links in plugins/KrasivPack/config.yml.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        long delay = Math.max(0L, getConfig().getLong("settings.delay-ticks", 40L));
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null && player.isOnline()) sendPack(player);
        }, delay);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("krasivpack")) return false;
        if (!sender.hasPermission("krasivpack.admin")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage("§aKrasivPack: config.yml перезагружен.");
            return true;
        }
        sender.sendMessage("§eИспользование: /krasivpack reload");
        return true;
    }

    private void sendPack(Player player) {
        try {
            int protocol = Via.getAPI().getPlayerVersion(player.getUniqueId());
            String versionKey = PROTOCOL_TO_CONFIG_VERSION.get(protocol);

            if (versionKey == null) {
                getLogger().warning("Unknown ViaVersion protocol " + protocol + " for "
                        + player.getName() + ". Configure/update protocol mapping in plugin.");
                return;
            }

            String path = "packs." + versionKey;
            if (!getConfig().isConfigurationSection(path)) {
                versionKey = getConfig().getString("settings.fallback-version", "").trim();
                path = "packs." + versionKey;
                if (versionKey.isEmpty() || !getConfig().isConfigurationSection(path)) {
                    getLogger().warning("No pack configured for " + player.getName()
                            + " (detected protocol " + protocol + ", mapped version "
                            + PROTOCOL_TO_CONFIG_VERSION.get(protocol) + ").");
                    return;
                }
                getLogger().info("Using fallback pack " + versionKey + " for " + player.getName());
            }

            String url = getConfig().getString(path + ".url", "").trim();
            String sha1 = getConfig().getString(path + ".sha1", "").trim().toLowerCase(Locale.ROOT);
            if (url.isEmpty() || !sha1.matches("[0-9a-f]{40}")) {
                getLogger().warning("Invalid URL or SHA-1 in " + path + "; skipped " + player.getName());
                return;
            }

            player.setResourcePack(url, sha1, getConfig().getBoolean("settings.required", false));
            getLogger().info("Sent pack " + versionKey + " to " + player.getName()
                    + " (protocol " + protocol + ").");
        } catch (Throwable ex) {
            getLogger().log(Level.SEVERE, "Could not send resource pack to " + player.getName(), ex);
        }
    }
}
