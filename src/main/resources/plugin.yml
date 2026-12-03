package ru.crystalsmp.crystalwebapi;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Base64;

public class CrystalWebAPI extends JavaPlugin {

    private final HttpClient http = HttpClient.newHttpClient();

    @Override
    public void onEnable() {
        saveDefaultConfig();

        long interval = getConfig().getLong(
                "stats.update-interval-seconds", 300
        );

        if (interval < 60) {
            interval = 60;
        }

        getLogger().info("CrystalWebAPI включён.");

        getServer().getScheduler().runTaskTimerAsynchronously(
                this,
                this::publishStats,
                40L,
                interval * 20L
        );
    }

    private void publishStats() {
        try {
            String json = readStats();
            uploadToGitHub(json);
            getLogger().info("Статистика успешно отправлена в GitHub.");
        } catch (Exception e) {
            getLogger().warning(
                    "Не удалось обновить статистику: " + e.getMessage()
            );
        }
    }

    private String readStats() throws Exception {
        String database = getConfig().getString(
                "stats.database",
                "plugins/StatsPlugin/stats.db"
        );

        Path dbPath = Path.of(database).toAbsolutePath();

        if (!dbPath.toFile().exists()) {
            throw new IOException("База StatsPlugin не найдена: " + dbPath);
        }

        StringBuilder json = new StringBuilder();
        json.append("{\"players\":[");

        boolean first = true;

        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + dbPath
        )) {
            connection.setReadOnly(true);

            String sql = """
                    SELECT name, kills, deaths, playtimeTicks,
                           joins, blocksPlaced, blocksBroken
                    FROM stats
                    WHERE hidden = 0 AND name IS NOT NULL
                    ORDER BY name COLLATE NOCASE
                    """;

            try (PreparedStatement statement =
                         connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    if (!first) {
                        json.append(",");
                    }
                    first = false;

                    String name = result.getString("name");
                    double ticks = result.getDouble("playtimeTicks");

                    json.append("{")
                            .append("\"name\":\"").append(escape(name)).append("\",")
                            .append("\"kills\":").append(result.getLong("kills")).append(",")
                            .append("\"deaths\":").append(result.getLong("deaths")).append(",")
                            .append("\"playtimeSeconds\":").append((long) (ticks / 20)).append(",")
                            .append("\"joins\":").append(result.getLong("joins")).append(",")
                            .append("\"blocksPlaced\":").append(result.getLong("blocksPlaced")).append(",")
                            .append("\"blocksBroken\":").append(result.getLong("blocksBroken"))
                            .append("}");
                }
            }
        }

        json.append("],\"updatedAt\":\"")
                .append(java.time.Instant.now())
                .append("\"}");

        return json.toString();
    }

    private void uploadToGitHub(String json) throws Exception {
        String owner = required("github.owner");
        String repository = required("github.repository");
        String branch = getConfig().getString("github.branch", "main");
        String token = required("github.token");
        String file = getConfig().getString("github.file", "stats.json");

        String apiUrl = "https://api.github.com/repos/"
                + owner + "/" + repository + "/contents/" + file;

        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl + "?ref=" + branch))
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer " + token)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .GET()
                .build();

        HttpResponse<String> getResponse = http.send(
                getRequest, HttpResponse.BodyHandlers.ofString()
        );

        String sha = null;

        if (getResponse.statusCode() == 200) {
            sha = findJsonString(getResponse.body(), "sha");
        } else if (getResponse.statusCode() != 404) {
            throw new IOException(
                    "GitHub GET вернул HTTP " + getResponse.statusCode()
            );
        }

        String encoded = Base64.getEncoder().encodeToString(
                json.getBytes(StandardCharsets.UTF_8)
        );

        StringBuilder body = new StringBuilder();
        body.append("{")
                .append("\"message\":\"Update CRYSTAL SMP player statistics\",")
                .append("\"content\":\"").append(encoded).append("\",")
                .append("\"branch\":\"").append(escape(branch)).append("\"");

        if (sha != null) {
            body.append(",\"sha\":\"").append(escape(sha)).append("\"");
        }

        body.append("}");

        HttpRequest putRequest = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer " + token)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();

        HttpResponse<String> putResponse = http.send(
                putRequest, HttpResponse.BodyHandlers.ofString()
        );

        if (putResponse.statusCode() != 200
                && putResponse.statusCode() != 201) {
            throw new IOException(
                    "GitHub PUT вернул HTTP " + putResponse.statusCode()
            );
        }
    }

    private String required(String path) throws IOException {
        String value = getConfig().getString(path, "").trim();

        if (value.isEmpty()
                || value.equals("ВСТАВЬ_СЮДА_СВОЙ_ТОКЕН")) {
            throw new IOException("Не заполнено поле " + path);
        }

        return value;
    }

    private String findJsonString(String json, String key) {
        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile(
                        "\"" + key + "\"\\s*:\\s*\"([^\"]+)\""
                ).matcher(json);

        return matcher.find() ? matcher.group(1) : null;
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
