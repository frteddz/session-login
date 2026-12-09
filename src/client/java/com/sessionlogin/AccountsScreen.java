package com.sessionlogin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class AccountsScreen extends Screen {
    private static final int ROW_HEIGHT = 30;

    private final Screen back;
    private List<SavedAccount> accounts;
    private EditBox tokenField;
    private EditBox refreshField;
    private String message = "";
    private boolean messageGood;
    private int page;

    public AccountsScreen(Screen back) {
        super(Component.literal("Session Login"));
        this.back = back;
        this.accounts = AccountStore.load();
    }

    @Override
    protected void init() {
        int left = contentLeft();
        int right = contentRight();

        tokenField = new EditBox(font, left, height - 78, right - left - 90, 20, Component.literal("Access token"));
        tokenField.setMaxLength(2048);
        addRenderableWidget(tokenField);

        refreshField = new EditBox(font, left, height - 54, right - left - 90, 20, Component.literal("Refresh token (optional)"));
        refreshField.setMaxLength(2048);
        addRenderableWidget(refreshField);

        addRenderableWidget(Button.builder(Component.literal("Add"), button -> addToken())
                .bounds(right - 84, height - 54, 84, 20)
                .build());

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> minecraft.setScreen(back))
                .bounds(left, height - 30, 60, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Recheck"), button -> recheck())
                .bounds(left + 70, height - 30, 80, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Refresh All"), button -> refreshAllTokens())
                .bounds(right - 100, height - 30, 100, 20)
                .build());

        int rows = rowCount();
        int pages = Math.max(1, (accounts.size() + rows - 1) / rows);
        if (page >= pages) {
            page = pages - 1;
        }
        int start = page * rows;
        for (int i = 0; i < rows && start + i < accounts.size(); i++) {
            SavedAccount account = accounts.get(start + i);
            int y = 62 + i * ROW_HEIGHT;
            boolean blocked = account.expired() || !account.remoteValid;
            Button login = Button.builder(Component.literal("Login"), button -> {
                String error = SessionActions.login(account, back);
                if (!error.isEmpty()) {
                    say(error, false);
                }
            }).bounds(right - 210, y, 72, 20).build();
            login.active = !blocked;
            addRenderableWidget(login);
            if (account.hasRefresh()) {
                addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> {
                    refreshAccount(account);
                }).bounds(right - 134, y, 72, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Remove"), button -> {
                accounts.remove(account);
                AccountStore.save(accounts);
                say("Removed " + account.name, true);
                rebuildWidgets();
            }).bounds(right - 56, y, 56, 20).build());
        }

        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), button -> flipPage(-1, pages))
                    .bounds(width / 2 - 40, height - 30, 20, 20)
                    .build());
            addRenderableWidget(Button.builder(Component.literal(">"), button -> flipPage(1, pages))
                    .bounds(width / 2 + 20, height - 30, 20, 20)
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        User current = Minecraft.getInstance().getUser();
        graphics.drawString(font, "Current: " + current.getName() + "  " + current.getProfileId(),
                contentLeft(), 10, 0xFFFFFF);
        if (!message.isEmpty()) {
            graphics.drawString(font, message, contentLeft(), 26, messageGood ? 0x55FF55 : 0xFF6666);
        }

        int left = contentLeft();
        int right = contentRight();
        int rows = rowCount();
        int start = page * rows;
        for (int i = 0; i < rows && start + i < accounts.size(); i++) {
            SavedAccount account = accounts.get(start + i);
            int y = 62 + i * ROW_HEIGHT;
            boolean blocked = account.expired() || !account.remoteValid;
            String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
            int color = blocked ? 0x808080 : 0xFFFFFF;
            graphics.drawString(font, status + "  " + account.name, left + 4, y + 1, color);
            graphics.drawString(font, TokenInfo.date(account.expiry) + "  " + TokenInfo.remaining(account.expiry),
                    left + 4, y + 11, blocked ? 0x606060 : 0xAAAAAA);
            graphics.drawString(font, "token " + account.maskedToken(), right - 250, y + 1, 0x707070);
            if (account.hasRefresh()) {
                graphics.drawString(font, "refresh " + account.maskedRefresh(), right - 250, y + 11, 0x55AA55);
            }
        }

        graphics.drawString(font, "Paste a Minecraft or Microsoft token", left, height - 72, 0xAAAAAA);
    }

    private void addToken() {
        final String token = tokenField.getValue().trim();
        final String refresh = refreshField.getValue().trim();
        if (token.isEmpty()) {
            say("Paste an access token first.", false);
            return;
        }
        if (token.chars().filter(character -> character == '.').count() < 2) {
            say("That does not look like an access token.", false);
            return;
        }
        say("Looking up the account...", true);
        SessionActions.resolve(token, account -> {
            // Update with refresh token if provided
            if (!refresh.isEmpty()) {
                account.refresh = refresh;
            }
            accounts.add(account);
            AccountStore.save(accounts);
            tokenField.setValue("");
            refreshField.setValue("");
            say("Added " + account.name + (account.hasRefresh() ? " with refresh token" : ""), true);
            page = Math.max(0, (accounts.size() - 1) / rowCount());
            rebuildWidgets();
        }, error -> say(error, false));
    }

    private void refreshAccount(SavedAccount account) {
        if (!account.hasRefresh()) {
            say(account.name + " has no refresh token", false);
            return;
        }
        say("Refreshing " + account.name + "...", true);
        SessionActions.refreshToken(account, refreshed -> {
            accounts.remove(account);
            accounts.add(refreshed);
            AccountStore.save(accounts);
            say("Refreshed " + refreshed.name, true);
            rebuildWidgets();
        }, error -> say("Failed: " + error, false));
    }

    private void refreshAllTokens() {
        int count = 0;
        for (SavedAccount account : accounts) {
            if (account.hasRefresh()) {
                count++;
            }
        }
        if (count == 0) {
            say("No accounts with refresh tokens", false);
            return;
        }
        say("Refreshing " + count + " accounts...", true);
        SessionActions.refreshAll(accounts, refreshedCount -> {
            say("Refreshed " + refreshedCount + " accounts", true);
            rebuildWidgets();
        }, error -> say("Failed: " + error, false));
    }

    private void recheck() {
        say("Checking tokens with Mojang...", true);
        SessionActions.recheckAll(accounts, result -> {
            say(result, true);
            rebuildWidgets();
        });
    }

    private void flipPage(int delta, int pages) {
        page = Math.max(0, Math.min(pages - 1, page + delta));
        rebuildWidgets();
    }

    private void say(String text, boolean good) {
        message = text;
        messageGood = good;
    }

    private int rowCount() {
        return Math.max(1, Math.min(6, (height - 140) / ROW_HEIGHT));
    }

    private int contentLeft() {
        return Math.max(10, width / 2 - 220);
    }

    private int contentRight() {
        return Math.min(width - 10, width / 2 + 220);
    }
}
