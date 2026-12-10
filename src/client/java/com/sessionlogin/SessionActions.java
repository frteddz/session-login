package com.sessionlogin;

import com.sessionlogin.mixin.MinecraftMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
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
                Resolved resolved = resolveToken(pastedToken);
                String token = resolved.minecraftToken();
                MojangProfile profile = MojangAuth.profile(token);
                String uuid = MojangAuth.dashedId(profile.id);
                UUID.fromString(uuid);
                SavedAccount account = new SavedAccount(profile.name, uuid, token, resolved.refreshToken(),
                        TokenInfo.expiry(token));
                account.remoteValid = true;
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
            return "This token is expired. Refresh it or add a fresh one.";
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

    public static void refreshToken(SavedAccount account, Consumer<SavedAccount> success, Consumer<String> failure) {
        if (!account.hasRefresh()) {
            failure.accept("This account has no refresh token.");
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                SavedAccount refreshed = refreshAccount(account);
                Minecraft.getInstance().execute(() -> success.accept(refreshed));
            } catch (MsaAuth.MsaException e) {
                Minecraft.getInstance().execute(() -> failure.accept(e.getMessage()));
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> failure.accept(LOOKUP_FAILED));
            }
        }, "session-login-refresh");
        thread.setDaemon(true);
        thread.start();
    }

    public static void refreshAll(List<SavedAccount> accounts, Consumer<Integer> done, Consumer<String> failure) {
        Thread thread = new Thread(() -> {
            int refreshed = 0;
            for (SavedAccount account : accounts) {
                if (!account.hasRefresh()) {
                    continue;
                }
                try {
                    SavedAccount next = refreshAccount(account);
                    account.name = next.name;
                    account.uuid = next.uuid;
                    account.token = next.token;
                    account.refresh = next.refresh;
                    account.expiry = next.expiry;
                    account.remoteValid = true;
                    refreshed++;
                } catch (Exception e) {
                    account.remoteValid = false;
                }
            }
            AccountStore.save(accounts);
            final int count = refreshed;
            Minecraft.getInstance().execute(() -> done.accept(count));
        }, "session-login-refresh-all");
        thread.setDaemon(true);
        thread.start();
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

    private static Resolved resolveToken(String pastedToken) throws MsaAuth.MsaException, IOException, InterruptedException {
        if (MsaAuth.isRefreshToken(pastedToken)) {
            MsaAuth.MsaResult result = MsaAuth.refresh(pastedToken);
            return new Resolved(MsaAuth.exchange(result.accessToken(), true), result.refreshToken());
        }
        if (MsaAuth.isEncryptedAccessToken(pastedToken)) {
            return new Resolved(MsaAuth.exchange(pastedToken, true), null);
        }
        return new Resolved(pastedToken, null);
    }

    private static SavedAccount refreshAccount(SavedAccount account)
            throws MsaAuth.MsaException, IOException, InterruptedException {
        MsaAuth.MsaResult result = MsaAuth.refresh(account.refresh);
        String token = MsaAuth.exchange(result.accessToken(), true);
        MojangProfile profile = MojangAuth.profile(token);
        String uuid = MojangAuth.dashedId(profile.id);
        UUID.fromString(uuid);
        return new SavedAccount(profile.name, uuid, token, result.refreshToken(), TokenInfo.expiry(token));
    }

    private record Resolved(String minecraftToken, String refreshToken) {
    }
}
