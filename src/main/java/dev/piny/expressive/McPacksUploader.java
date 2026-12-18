package dev.piny.expressive;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.annotations.SerializedName;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;


// Half of this AT LEAST is stolen from Write's codebase.
public final class McPacksUploader {
    private static final URI ENDPOINT = URI.create("https://mcpacks.dev/api/v1/packs");
    private static final Gson GSON = new Gson();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private McPacksUploader() {}

    public static UploadResponse upload(Path file) throws IOException, InterruptedException {
        String boundary = "----ExpressiveBoundary" + UUID.randomUUID();

        byte[] header = ("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + file.getFileName() + "\"\r\n"
                + "Content-Type: application/zip\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] footer = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(ENDPOINT)
                .timeout(Duration.ofMinutes(2))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(header, Files.readAllBytes(file), footer)))
                .build();

        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        UploadResponse parsed;
        try {
            parsed = GSON.fromJson(response.body(), UploadResponse.class);
        } catch (JsonSyntaxException e) {
            throw new IOException("Malformed response from mcpacks.dev (status " + response.statusCode() + ")", e);
        }

        if (parsed == null) {
            throw new IOException("Empty response from mcpacks.dev (status " + response.statusCode() + ")");
        }
        if (!parsed.success || parsed.data == null || parsed.data.downloadUrl == null) {
            throw new IOException("Upload failed (status " + response.statusCode() + "): " + response.body());
        }

        return parsed;
    }

    public static final class UploadResponse {
        public boolean success;
        public PackData data;
    }

    public static final class PackData {
        public String uuid;
        public String filename;
        public String sha1;

        @SerializedName("download_url")
        public String downloadUrl;

        @SerializedName("file_size")
        public long fileSize;
    }
}