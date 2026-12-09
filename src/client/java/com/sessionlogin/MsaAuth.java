package com.sessionlogin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

public final class MsaAuth {
    private static final String XBL_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private MsaAuth() {
    }

    public static boolean isMicrosoftToken(String token) {
        String[] parts = token.split("\\.", -1);
        if (parts.length == 5) {
            return true;
        }
        if (parts.length != 3) {
            return false;
        }
        try {
            JsonObject payload = JsonParser.parseString(decode(parts[1])).getAsJsonObject();
            return !payload.has("exp");
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static String exchange(String msaToken) throws MsaException, IOException, InterruptedException {
        return exchange(msaToken, null);
    }

    public static String exchange(String msaToken, String refreshToken) throws MsaException, IOException, InterruptedException {
        // If we have a refresh token and the access token might be expired, refresh it
        if (refreshToken != null && !refreshToken.isEmpty()) {
            try {
                msaToken = refreshAccessToken(refreshToken);
            } catch (MsaException e) {
                // Fall back to original token if refresh fails
            }
        }

        JsonObject xblProperties = new JsonObject();
        xblProperties.addProperty("AuthMethod", "RPS");
        xblProperties.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProperties.addProperty("RpsTicket", "d=" + msaToken);

        JsonObject xblBody = new JsonObject();
        xblBody.add("Properties", xblProperties);
        xblBody.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xblBody.addProperty("TokenType", "JWT");

        JsonObject xbl = post(XBL_URL, xblBody, "Microsoft rejected that token. Get a fresh Microsoft access token.");
        String xblToken = required(xbl, "Token", "Xbox Live did not return a token.");
        String uhs = userHash(xbl);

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
        String xstsUhs = userHash(xsts);

        JsonObject loginBody = new JsonObject();
        loginBody.addProperty("identityToken", "XBL3.0 x=" + xstsUhs + ";" + xstsToken);

        JsonObject login = post(MINECRAFT_URL, loginBody, "Minecraft rejected the Xbox token.");
        return required(login, "access_token", "Minecraft did not return an access token.");
    }

    public static String refreshAccessToken(String refreshToken) throws MsaException, IOException, InterruptedException {
        String body = "grant_type=refresh_token&refresh_token=" + java.net.URLEncoder.encode(refreshToken, StandardCharsets.UTF_8) +
                      "&client_id=00000000402b832f&client_info=1&scope=service::user.auth.xboxlive.com::MBI_SSL";
        
        HttpRequest request = HttpRequest.newBuilder(URI.create("https://login.live.com/oauth20_token.srf"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new MsaException("Microsoft failed to refresh the token: " + response.body());
        }
        
        JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonElement token = result.get("access_token");
        if (token == null || !token.isJsonPrimitive()) {
            throw new MsaException("Microsoft did not return a refreshed token.");
        }
        return token.getAsString();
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

    private static String decode(String segment) {
        int remainder = segment.length() % 4;
        String padded = remainder == 0 ? segment : segment + "=".repeat(4 - remainder);
        return new String(Base64.getUrlDecoder().decode(padded), StandardCharsets.UTF_8);
    }

    public static final class MsaException extends Exception {
        public MsaException(String message) {
            super(message);
        }
    }
}
