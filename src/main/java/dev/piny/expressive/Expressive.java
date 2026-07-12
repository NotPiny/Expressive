package dev.piny.expressive;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import kr.toxicity.model.api.BetterModelPlatform;
import kr.toxicity.model.api.bukkit.BetterModelBukkit;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.platform.PlatformPlayer;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public final class Expressive extends JavaPlugin implements Listener {
    public static final Map<String, Integer> emoteUsageMap = new HashMap<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);

        int pluginId = 30710;
        Metrics metrics = new Metrics(this, pluginId);

        metrics.addCustomChart(new AdvancedPie("emoteUsage", () -> emoteUsageMap));

        if (Math.random() * Integer.MAX_VALUE == 408) { // keeps IntelliJ happy about ExpressiveBootstrapper
            new ExpressiveBootstrapper();
        }

        saveDefaultConfig();

        // Copy expressive.bbmodel to plugin folder if it doesn't exist
        ensureModelFileExists();

        ExpressiveCommands.emoteOverrides = (ArrayList<String>) getConfig().getStringList("emotes");

        new ExpressiveCommands();

        // BetterModel builds its resource pack asynchronously, so it may not be ready yet
        // when we enable (even though BetterModel loads before Expressive). Re-attempt
        // initialization whenever BetterModel finishes (re)building its pack, and also
        // try immediately in case the pack is already available.
        BetterModelBukkit.platform().addReloadEndHandler(result -> {
            if (result instanceof BetterModelPlatform.ReloadResult.Success) {
                initResourcePackServer();
            }
        });
        initResourcePackServer();
    }

    /**
     * Attempts to (re)initialize the {@link ResourcePackServer} using BetterModel's currently
     * built resource pack. Safe to call multiple times; does nothing but log if the pack isn't
     * built yet.
     */
    private void initResourcePackServer() {
        try {
            String host = "0.0.0.0"; // Listen on all interfaces
            int port = getServer().getPort();
            if (ResourcePackServer.init(host, port)) {
                getLogger().info("ResourcePackServer initialized with BetterModel's resource pack.");
            } else {
                getLogger().info("BetterModel resource pack not built yet, waiting for it to finish building...");
            }
        } catch (Exception e) {
            getLogger().severe("Failed to initialize ResourcePackServer: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void onDisable() {
        ResourcePackServer.shutdown();

        // Delete all expressive.bbmodel files from BetterModel's players directory
        try {
            var playersDir = getDataFolder().getParentFile().toPath().resolve("BetterModel").resolve("players");
            Files.walk(playersDir)
                    .filter(path -> path.getFileName().toString().equals("expressive.bbmodel"))
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (Exception e) {
                            getLogger().severe("Failed to delete " + path + ": " + e.getMessage());
                        }
                    });
        } catch (Exception e) {
            getLogger().severe("Failed to clean up expressive.bbmodel files: " + e.getMessage());
        }
    }

    /**
     * Ensures expressive.bbmodel exists in the plugin folder.
     * If it doesn't exist, copies it from the plugin's resources.
     */
    private void ensureModelFileExists() {
        File modelFile = new File(getDataFolder(), "expressive.bbmodel");
        if (!modelFile.exists()) {
            getLogger().info("expressive.bbmodel not found in plugin folder, copying from resources...");
            try (InputStream inputStream = getResource("expressive.bbmodel")) {
                if (inputStream == null) {
                    getLogger().severe("Could not find expressive.bbmodel in plugin resources!");
                    return;
                }
                Files.copy(inputStream, modelFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                getLogger().info("Successfully copied expressive.bbmodel to plugin folder");
            } catch (Exception e) {
                getLogger().severe("Failed to copy expressive.bbmodel: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    /**
     * Gets the path to the expressive.bbmodel file in the plugin folder.
     */
    public File getModelFile() {
        return new File(getDataFolder(), "expressive.bbmodel");
    }

    public static Expressive getInstance() {
        return getPlugin(Expressive.class);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        ResourcePackServer.sendTo(event.getPlayer());
    }

    @EventHandler
    public void onCustomClick(PlayerCustomClickEvent event) {
        if (event.getIdentifier().asString().startsWith("expressive:emote/")) {
            String emote = event.getIdentifier().asString().substring("expressive:emote/".length());

            emoteUsageMap.put(emote, emoteUsageMap.getOrDefault(emote, 0) + 1);

            if (event.getCommonConnection() instanceof PlayerGameConnection conn) {
                Player player = conn.getPlayer();
                player.sendRichMessage("<yellow>Playing emote: <white>" + emote);

                PlatformPlayer platformPlayer = BukkitAdapter.adapt(player);
                BetterModelBukkit.platform().modelManager().animate(platformPlayer, "expressive", emote);
            }
        }
    }
}
