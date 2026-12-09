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
    private static final int ROW_HEIGHT = 32;
    private static final int LIST_TOP = 58;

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
        int inputTop = height - 92;

        tokenField = new EditBox(font, left, inputTop, right - left - 96, 20, Component.literal("Token"));
        tokenField.setMaxLength(2048);
        tokenField.setHint(Component.literal("Minecraft access token or Microsoft token"));
        addRenderableWidget(tokenField);

        refreshField = new EditBox(font, left, inputTop + 28, right - left - 96, 20, Component.literal("Refresh token"));
        refreshField.setMaxLength(2048);
        refreshField.setHint(Component.literal("Microsoft refresh token, optional"));
        addRenderableWidget(refreshField);

        addRenderableWidget(Button.builder(Component.literal("Add account"), button -> addToken())
                .bounds(right - 90, inputTop, 90, 48)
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
            int y = LIST_TOP + i * ROW_HEIGHT;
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
                addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> refreshAccount(account))
                        .bounds(right - 134, y, 72, 20)
                        .build());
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
        int left = contentLeft();
        User current = Minecraft.getInstance().getUser();

        graphics.drawString(font, "Session Login", left, 10, 0xFFFFFF);
        graphics.drawString(font, "Current: " + current.getName() + "  " + current.getProfileId(), left, 24, 0xAAAAAA);
        if (!message.isEmpty()) {
            graphics.drawString(font, message, left, 38, messageGood ? 0x55FF55 : 0xFF6666);
        }
        graphics.drawString(font, "Saved accounts", left, 48, 0x808080);

        int rows = rowCount();
        int start = page * rows;
        if (accounts.isEmpty()) {
            graphics.drawString(font, "None yet. Paste a token below and click Add account.", left + 4, LIST_TOP, 0x808080);
        }
        for (int i = 0; i < rows && start + i < accounts.size(); i++) {
            SavedAccount account = accounts.get(start + i);
            int y = LIST_TOP + i * ROW_HEIGHT;
            boolean blocked = account.expired() || !account.remoteValid;
            String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
            graphics.drawString(font, status + "  " + account.name, left + 4, y, blocked ? 0x808080 : 0xFFFFFF);
            graphics.drawString(font, TokenInfo.date(account.expiry) + "  " + TokenInfo.remaining(account.expiry),
                    left + 4, y + 11, blocked ? 0x606060 : 0xAAAAAA);
            if (account.hasRefresh()) {
                graphics.drawString(font, "refresh token saved  " + account.maskedRefresh(), left + 4, y + 21, 0x55AA55);
            }
        }

        graphics.drawString(font, "1. Access token or Microsoft token", left, height - 104, 0xAAAAAA);
        graphics.drawString(font, "2. Microsoft refresh token, optional", left, height - 76, 0xAAAAAA);
    }

    private void addToken() {
        final String token = tokenField.getValue().trim();
        final String refresh = refreshField.getValue().trim();
        if (token.isEmpty()) {
            say("Paste a token into the first box.", false);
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
        return Math.max(1, Math.min(6, (height - 170) / ROW_HEIGHT));
    }

    private int contentLeft() {
        return Math.max(10, width / 2 - 220);
    }

    private int contentRight() {
        return Math.min(width - 10, width / 2 + 220);
    }
}
