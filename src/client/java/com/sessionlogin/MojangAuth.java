package com.sessionlogin;

import com.google.gson.Gson;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class MojangAuth {
    private static final String PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";
    private static final Gson GSON = new Gson();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    public static MojangProfile profile(String token) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(PROFILE_URL))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("Profile endpoint returned " + response.statusCode());
        }
        MojangProfile profile = GSON.fromJson(response.body(), MojangProfile.class);
        if (profile == null || profile.id == null || profile.name == null) {
            throw new IOException("Profile endpoint returned an incomplete profile");
        }
        return profile;
    }

    public static String dashedId(String id) {
        if (id == null || id.length() != 32) {
            return id;
        }
        return id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16)
                + "-" + id.substring(16, 20) + "-" + id.substring(20);
    }
}
