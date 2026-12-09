package com.sessionlogin;

public final class SavedAccount {
    public String name;
    public String uuid;
    public String token;
    public long expiry;
    public transient boolean remoteValid = true;

    public SavedAccount() {
    }

    public SavedAccount(String name, String uuid, String token, long expiry) {
        this.name = name;
        this.uuid = uuid;
        this.token = token;
        this.expiry = expiry;
    }

    public boolean expired() {
        return expiry > 0 && expiry <= System.currentTimeMillis() / 1000L;
    }

    public String maskedToken() {
        if (token == null || token.length() <= 4) {
            return "****";
        }
        return "..." + token.substring(token.length() - 4);
    }
}
