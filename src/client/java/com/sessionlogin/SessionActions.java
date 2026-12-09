package com.sessionlogin;

import com.sessionlogin.mixin.MinecraftMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class SessionActions {
    private static final String LOOKUP_FAILED = "Lookup failed. Check the connection and the token.";

    private SessionActions() {
    }

    public static void resolve(String pastedToken, Consumer<SavedAccount> success, Consumer<String> failure) {
        Thread thread = new Thread(() -> {
            try {
                String token = MsaAuth.isMicrosoftToken(pastedToken) ? MsaAuth.exchange(pastedToken) : pastedToken;
                MojangProfile profile = MojangAuth.profile(token);
                String uuid = MojangAuth.dashedId(profile.id);
                UUID.fromString(uuid);
                long expiry = TokenInfo.expiry(token);
                SavedAccount account = new SavedAccount(profile.name, uuid, token, expiry);
                Minecraft.getInstance().execute(() -> success.accept(account));
            } catch (MsaAuth.MsaException e) {
                Minecraft.getInstance().execute(() -> failure.accept(e.getMessage()));
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> failure.accept(LOOKUP_FAILED));
            }
        }, "session-login-resolve");
        thread.setDaemon(true);
        thread.start();
    }

    public static String login(SavedAccount account, Screen back) {
        if (account.expired()) {
            return "This token is expired. Add a fresh one.";
        }
        if (!account.remoteValid) {
            return "The last check rejected this token. Try Recheck.";
        }
        try {
            UUID uuid = UUID.fromString(account.uuid);
            User user = new User(account.name, uuid, account.token, Optional.empty(), Optional.empty());
            Minecraft client = Minecraft.getInstance();
            ((MinecraftMixin) (Object) client).setUser(user);
            client.setScreen(back);
            return "";
        } catch (RuntimeException e) {
            return "Could not switch accounts. The saved UUID looks wrong.";
        }
    }

    public static void recheckAll(List<SavedAccount> accounts, Consumer<String> done) {
        Thread thread = new Thread(() -> {
            int valid = 0;
            for (SavedAccount account : accounts) {
                try {
                    MojangProfile profile = MojangAuth.profile(account.token);
                    account.name = profile.name;
                    account.uuid = MojangAuth.dashedId(profile.id);
                    account.remoteValid = true;
                    valid++;
                } catch (Exception e) {
                    account.remoteValid = false;
                }
            }
            AccountStore.save(accounts);
            final int validCount = valid;
            final int total = accounts.size();
            Minecraft.getInstance().execute(() -> done.accept("Checked " + validCount + " of " + total + " tokens"));
        }, "session-login-recheck");
        thread.setDaemon(true);
        thread.start();
    }

    public static void refreshToken(SavedAccount account, Consumer<SavedAccount> success, Consumer<String> failure) {
        Thread thread = new Thread(() -> {
            try {
                String newToken = MsaAuth.exchange(account.token, account.refresh);
                MojangProfile profile = MojangAuth.profile(newToken);
                String uuid = MojangAuth.dashedId(profile.id);
                long expiry = TokenInfo.expiry(newToken);
                SavedAccount refreshed = new SavedAccount(profile.name, uuid, newToken, account.refresh, expiry);
                refreshed.remoteValid = true;
                Minecraft.getInstance().execute(() -> success.accept(refreshed));
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> failure.accept(e.getMessage()));
            }
        }, "session-login-refresh");
        thread.setDaemon(true);
        thread.start();
    }

    public static void refreshAll(List<SavedAccount> accounts, Consumer<Integer> done, Consumer<String> failure) {
        Thread thread = new Thread(() -> {
            int refreshed = 0;
            for (SavedAccount account : accounts) {
                if (!account.hasRefresh()) continue;
                try {
                    String newToken = MsaAuth.exchange(account.token, account.refresh);
                    MojangProfile profile = MojangAuth.profile(newToken);
                    account.token = newToken;
                    account.name = profile.name;
                    account.uuid = MojangAuth.dashedId(profile.id);
                    account.expiry = TokenInfo.expiry(newToken);
                    account.remoteValid = true;
                    refreshed++;
                } catch (Exception e) {
                    // Skip failed refreshes
                }
            }
            AccountStore.save(accounts);
            final int count = refreshed;
            Minecraft.getInstance().execute(() -> done.accept(count));
        }, "session-login-refresh-all");
        thread.setDaemon(true);
        thread.start();
    }
}
