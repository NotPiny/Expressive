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

        ensureModelFileExists();

        ExpressiveCommands.emoteOverrides = (ArrayList<String>) getConfig().getStringList("emotes");

        new ExpressiveCommands();

        // BetterModel builds its pack asynchronously, so also refresh whenever it finishes (re)building
        BetterModelBukkit.platform().addReloadEndHandler(result -> {
            if (result instanceof BetterModelPlatform.ReloadResult.Success) {
                ResourcePackHost.refresh();
            }
        });
        ResourcePackHost.refresh();
    }

    @Override
    public void onDisable() {
        ResourcePackHost.shutdown();

        try {
            var playersDir = getDataFolder().getParentFile().toPath().resolve("BetterModel").resolve("players");
            Files.walk(playersDir) // WTFISTRYWITHRESOURCES - AND WHY TF DOESN'T MY IDEA ALLOW ME TO HIT SPACE WHILE HOLDING SHIFT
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
    // Why tf did I make this, I'm not gonna delete it as it doesn't violate the whole "no JD on private methods" rule I made up but it's still annoying.
    public File getModelFile() {
        return new File(getDataFolder(), "expressive.bbmodel");
    }

    public static Expressive getInstance() {
        return getPlugin(Expressive.class);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        ResourcePackHost.sendTo(event.getPlayer());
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
