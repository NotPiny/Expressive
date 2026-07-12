package dev.piny.expressive;

import dev.piny.pineLib.PineLib;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.UUID;

public class ResourcePackServer {

    private static final UUID PACK_UUID = UUID.fromString("e5af6ef4-be76-4d43-879e-c72a9e32456a");
    private static final String ENDPOINT_PATH = "/expressive/bettermodel/pack.zip";
    private static final PackHandler PACK_HANDLER = new PackHandler();

    private static volatile byte[] packData;
    private static volatile String packHash;
    private static volatile String packUrl;

    // -------------------------------------------------------------------------
    // Init / Shutdown
    // -------------------------------------------------------------------------

    /**
     * Attempts to (re)initialize the resource pack server from BetterModel's built pack.
     * <p>
     * BetterModel generates its {@code build.zip} asynchronously, so this may be called
     * before the file exists (e.g. right after {@code onEnable}). In that case this method
     * returns {@code false} without throwing, so the caller can retry later (for example via
     * BetterModel's reload-end handler).
     *
     * @return {@code true} if the pack was found and the server (re)initialized, {@code false}
     *         if the pack file doesn't exist yet.
     * @throws Exception if the pack exists but reading/hashing it fails.
     */
    public static boolean init(String host, int mcPort) throws Exception {
        Path packFile = Path.of("plugins/BetterModel/build.zip");
        if (!Files.exists(packFile)) {
            return false;
        }

        packData = Files.readAllBytes(packFile);
        packHash = sha1(packData);
        packUrl  = "http://" + host + ":" + mcPort + ENDPOINT_PATH;

        // Register with PineLib's HTTP server
        PineLib.HTTP_ROUTES.put(ENDPOINT_PATH, PACK_HANDLER);

        Expressive.getInstance().getLogger().info(
                "[ResourcePack] Registered HTTP endpoint – serving at " + packUrl + " (SHA1: " + packHash + ")");
        return true;
    }

    public static void shutdown() {
        // Unregister from PineLib's HTTP server
        PineLib.HTTP_ROUTES.remove(ENDPOINT_PATH);

        packData = null;
        packUrl  = null;
    }

    public static void sendTo(Player player) {
        if (packUrl == null) return;
        try {
            player.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                    .packs(ResourcePackInfo.resourcePackInfo()
                            .id(PACK_UUID)
                            .uri(new URI("http://" + player.getAddress().getAddress().getHostAddress() + ":" + Bukkit.getServer().getPort() + ENDPOINT_PATH))
                            .hash(packHash)
                            .build())
                    .required(true)
                    .build());
        } catch (Exception e) {
            Expressive.getInstance().getLogger().warning(
                    "[ResourcePack] Failed to send pack to " + player.getName() + ": " + e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // HTTP handler
    // -------------------------------------------------------------------------

    @ChannelHandler.Sharable
    private static class PackHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

        @Override
        protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest req) {
            byte[] data = packData;
            if (data == null) {
                FullHttpResponse resp = new DefaultFullHttpResponse(
                        HttpVersion.HTTP_1_1, HttpResponseStatus.NOT_FOUND);
                ctx.writeAndFlush(resp).addListener(ChannelFutureListener.CLOSE);
                return;
            }

            ByteBuf body = Unpooled.copiedBuffer(data);

            FullHttpResponse resp = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1, HttpResponseStatus.OK, body);
            resp.headers()
                    .set(HttpHeaderNames.CONTENT_TYPE,   "application/zip")
                    .set(HttpHeaderNames.CONTENT_LENGTH, data.length);
            ctx.writeAndFlush(resp).addListener(ChannelFutureListener.CLOSE);
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            ctx.close();
        }
    }

    // -------------------------------------------------------------------------
    // Utilities
    // -------------------------------------------------------------------------

    private static String sha1(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] digest = md.digest(data);
        StringBuilder sb = new StringBuilder(40);
        for (byte b : digest) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
