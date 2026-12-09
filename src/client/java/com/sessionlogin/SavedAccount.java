package com.sessionlogin;

public final class SavedAccount {
    public String name;
    public String uuid;
    public String token;
    public String refresh;
    public long expiry;
    public int used;
    public long lastUsed;
    public transient boolean remoteValid = true;

    public SavedAccount() {
    }

    public SavedAccount(String name, String uuid, String token, long expiry) {
        this.name = name;
        this.uuid = uuid;
        this.token = token;
        this.expiry = expiry;
    }

    public SavedAccount(String name, String uuid, String token, String refresh, long expiry) {
        this.name = name;
        this.uuid = uuid;
        this.token = token;
        this.refresh = refresh;
        this.expiry = expiry;
    }

    public boolean expired() {
        return expiry > 0 && expiry <= System.currentTimeMillis() / 1000L;
    }

    public boolean hasRefresh() {
        return refresh != null && !refresh.isEmpty();
    }

    public String maskedToken() {
        if (token == null || token.length() <= 4) {
            return "****";
        }
        return "..." + token.substring(token.length() - 4);
    }

    public String maskedRefresh() {
        if (refresh == null || refresh.length() <= 4) {
            return "****";
        }
        return "..." + refresh.substring(refresh.length() - 4);
    }
}
