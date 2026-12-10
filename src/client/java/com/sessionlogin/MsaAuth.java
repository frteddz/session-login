package com.sessionlogin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class MsaAuth {
    private static final String LEGACY_CLIENT_ID = "00000000402b5328";
    private static final String LEGACY_TOKEN_URL = "https://login.live.com/oauth20_token.srf";
    private static final String LEGACY_SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
    private static final String XBL_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private MsaAuth() {
    }

    public static boolean isRefreshToken(String token) {
        return token.startsWith("M.C") && token.contains("MsaArtifacts");
    }

    public static boolean isEncryptedAccessToken(String token) {
        return token.split("\\.", -1).length == 5;
    }

    public static MsaResult refresh(String refreshToken) throws MsaException, IOException, InterruptedException {
        String body = "client_id=" + encode(LEGACY_CLIENT_ID)
                + "&refresh_token=" + encode(refreshToken)
                + "&grant_type=refresh_token"
                + "&scope=" + encode(LEGACY_SCOPE);
        HttpRequest request = HttpRequest.newBuilder(URI.create(LEGACY_TOKEN_URL))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new MsaException("Microsoft rejected that refresh token. Get a fresh one.");
        }
        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        String accessToken = required(json, "access_token", "Microsoft did not return an access token.");
        JsonElement rotated = json.get("refresh_token");
        String nextRefresh = rotated != null && rotated.isJsonPrimitive()
                ? rotated.getAsString()
                : refreshToken;
        return new MsaResult(accessToken, nextRefresh);
    }

    public static String exchange(String msaToken, boolean legacy) throws MsaException, IOException, InterruptedException {
        JsonObject xblProperties = new JsonObject();
        xblProperties.addProperty("AuthMethod", "RPS");
        xblProperties.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProperties.addProperty("RpsTicket", legacy ? msaToken : "d=" + msaToken);

        JsonObject xblBody = new JsonObject();
        xblBody.add("Properties", xblProperties);
        xblBody.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblBody.addProperty("TokenType", "JWT");

        JsonObject xbl = post(XBL_URL, xblBody, "Microsoft rejected that token. Get a fresh one.");
        String xblToken = required(xbl, "Token", "Xbox Live did not return a token.");

        JsonObject xstsProperties = new JsonObject();
        xstsProperties.addProperty("SandboxId", "RETAIL");
        JsonArray userTokens = new JsonArray();
        userTokens.add(xblToken);
        xstsProperties.add("UserTokens", userTokens);

        JsonObject xstsBody = new JsonObject();
        xstsBody.add("Properties", xstsProperties);
        xstsBody.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xstsBody.addProperty("TokenType", "JWT");

        JsonObject xsts = post(XSTS_URL, xstsBody, "Xbox Live did not issue a token for Minecraft.");
        String xstsToken = required(xsts, "Token", "Xbox Live did not issue a token for Minecraft.");
        String uhs = userHash(xsts);

        JsonObject loginBody = new JsonObject();
        loginBody.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + xstsToken);

        JsonObject login = post(MINECRAFT_URL, loginBody, "Minecraft rejected the Xbox token.");
        return required(login, "access_token", "Minecraft did not return an access token.");
    }

    private static JsonObject post(String url, JsonObject body, String errorMessage)
            throws IOException, InterruptedException, MsaException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new MsaException(errorMessage);
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static String required(JsonObject object, String field, String errorMessage) throws MsaException {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive()) {
            throw new MsaException(errorMessage);
        }
        return value.getAsString();
    }

    private static String userHash(JsonObject object) throws MsaException {
        try {
            return object.getAsJsonObject("DisplayClaims")
                    .getAsJsonArray("xui")
                    .get(0)
                    .getAsJsonObject()
                    .get("uhs")
                    .getAsString();
        } catch (RuntimeException e) {
            throw new MsaException("Xbox Live did not return a user hash.");
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record MsaResult(String accessToken, String refreshToken) {
    }

    public static final class MsaException extends Exception {
        public MsaException(String message) {
            super(message);
        }
    }
}
