package com.sessionlogin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

public final class TokenInfo {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static long expiry(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) {
                return -1;
            }
            String payload = new String(Base64.getUrlDecoder().decode(pad(parts[1])), StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(payload).getAsJsonObject();
            JsonElement exp = json.get("exp");
            if (exp == null || !exp.isJsonPrimitive()) {
                return -1;
            }
            return exp.getAsLong();
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static String date(long expiry) {
        if (expiry <= 0) {
            return "expiry unknown";
        }
        return DATE.format(Instant.ofEpochSecond(expiry).atZone(ZoneId.systemDefault()));
    }

    public static String remaining(long expiry) {
        if (expiry <= 0) {
            return "no expiry in token";
        }
        long seconds = expiry - System.currentTimeMillis() / 1000L;
        if (seconds <= 0) {
            return "expired";
        }
        long days = seconds / 86400L;
        seconds %= 86400L;
        long hours = seconds / 3600L;
        seconds %= 3600L;
        long minutes = seconds / 60L;
        if (days > 0) {
            return days + "d " + hours + "h left";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m left";
        }
        return minutes + "m " + (seconds % 60L) + "s left";
    }

    private static String pad(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        return value + "=".repeat(4 - remainder);
    }
}
