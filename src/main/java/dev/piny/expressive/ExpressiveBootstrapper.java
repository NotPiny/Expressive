package dev.piny.expressive;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.jspecify.annotations.NonNull;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@SuppressWarnings("UnstableApiUsage")
public class ExpressiveBootstrapper implements PluginBootstrap {
    @Override
    public void bootstrap(@NonNull BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY.newHandler(
                event -> {
                    try {
                        URI uri = this.getClass().getResource("/expressive_dp").toURI();
                        event.registrar().discoverPack(uri, "provided");
                    } catch (URISyntaxException | IOException e) {
                        throw new RuntimeException(e);
                    }
                }
        ));

        // Ensure the BetterModel players directory exists
        context.getDataDirectory().getParent().resolve("BetterModel").resolve("players").toFile().mkdirs();

        // Ensure the plugin's own data directory exists
        context.getDataDirectory().toFile().mkdirs();

        // Copy expressive.bbmodel from plugin folder to BetterModel's players directory
        try {
            Path pluginModelFile = context.getDataDirectory().resolve("expressive.bbmodel");
            Path betterModelTarget = context.getDataDirectory().getParent().resolve("BetterModel/players/expressive.bbmodel");

            // If the plugin folder model doesn't exist yet, copy from resources
            if (!Files.exists(pluginModelFile)) {
                try (var inputStream = this.getClass().getResourceAsStream("/expressive.bbmodel")) {
                    if (inputStream == null) {
                        throw new RuntimeException("Could not find expressive.bbmodel resource");
                    }
                    Files.copy(inputStream, pluginModelFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }

            // Now copy from plugin folder to BetterModel
            Files.copy(pluginModelFile, betterModelTarget, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
