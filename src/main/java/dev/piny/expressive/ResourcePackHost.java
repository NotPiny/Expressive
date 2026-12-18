package dev.piny.expressive;

import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

// As stated in McPacksUploader, this is heavily ~~copied~~ inspired by Write's codebase.
public final class ResourcePackHost {
    private static final UUID PACK_UUID = UUID.fromString("e5af6ef4-be76-4d43-879e-c72a9e32456a");
    private static final Component PROMPT = Component.text("This server uses Expressive for emotes. You need to download the resource pack to see them.");
    private static final Object LOCK = new Object();

    private static volatile ResourcePackInfo current;
    private static volatile String uploadedSourceHash;

    private ResourcePackHost() {}

    public static void refresh() {
        Expressive plugin = Expressive.getInstance();
        if (!plugin.isEnabled()) return;

        Bukkit.getScheduler().runTaskAsynchronously(plugin, ResourcePackHost::uploadIfChanged);
    }

    public static void sendTo(Player player) {
        ResourcePackInfo info = current;
        if (info == null) return;

        player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                .packs(info)
                .prompt(PROMPT)
                .required(true)
                .build());
    }

    public static void shutdown() {
        current = null;
        uploadedSourceHash = null;
    }

    private static void uploadIfChanged() {
        Expressive plugin = Expressive.getInstance();

        synchronized (LOCK) {
            Path packFile = plugin.getDataFolder().getParentFile().toPath().resolve("BetterModel").resolve("build.zip");
            if (!Files.isRegularFile(packFile)) {
                plugin.getLogger().info("BetterModel resource pack not built yet, waiting for it to finish building...");
                return;
            }

            try {
                String hash = sha1(packFile);
                if (hash.equals(uploadedSourceHash)) return;

                plugin.getLogger().info("Uploading resource pack to mcpacks.dev...");
                McPacksUploader.PackData data = McPacksUploader.upload(packFile).data;

                String packHash = data.sha1 != null ? data.sha1 : hash;
                current = ResourcePackInfo.resourcePackInfo(PACK_UUID, URI.create(data.downloadUrl), packHash);
                uploadedSourceHash = hash;

                plugin.getLogger().info("Resource pack hosted at " + data.downloadUrl + " (SHA1: " + packHash + ")");

                if (plugin.isEnabled()) {
                    Bukkit.getScheduler().runTask(plugin, () -> Bukkit.getOnlinePlayers().forEach(ResourcePackHost::sendTo));
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to host resource pack: " + e.getMessage());
            }
        }
    }

    private static String sha1(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        } catch (IOException e) {
            throw new IOException("Failed to hash " + file + ": " + e.getMessage(), e);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}