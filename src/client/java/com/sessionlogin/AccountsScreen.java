package com.sessionlogin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AccountsScreen extends Screen {
    private final Screen back;
    private List<SavedAccount> accounts;
    private EditBox searchField;
    private EditBox tokenField;
    private EditBox refreshField;
    private AccountList list;
    private Button loginButton;
    private Button recheckButton;
    private Button refreshButton;
    private Button deleteButton;
    private String message = "";
    private boolean messageGood;
    private boolean showAdd;

    public AccountsScreen(Screen back) {
        super(Component.literal("Select an account"));
        this.back = back;
        this.accounts = AccountStore.load();
    }

    @Override
    protected void init() {
        int left = contentLeft();
        int right = contentRight();
        int contentWidth = right - left;
        int bottom = listBottom();

        searchField = new EditBox(font, width / 2 - 130, 16, 260, 20, Component.literal("Search"));
        searchField.setHint(Component.literal("Search accounts"));
        searchField.setResponder(value -> rebuildList());
        addRenderableWidget(searchField);

        list = new AccountList(minecraft, contentWidth, Math.max(40, bottom - 42), 42, bottom);
        list.setX(left);
        addRenderableWidget(list);
        rebuildList();

        if (showAdd) {
            int fieldTop = height - 142;
            tokenField = new EditBox(font, left, fieldTop, contentWidth - 96, 20, Component.literal("Token"));
            tokenField.setHint(Component.literal("Minecraft access token or Microsoft token"));
            tokenField.setMaxLength(2048);
            addRenderableWidget(tokenField);

            refreshField = new EditBox(font, left, fieldTop + 26, contentWidth - 96, 20, Component.literal("Refresh token"));
            refreshField.setHint(Component.literal("Microsoft refresh token, optional"));
            refreshField.setMaxLength(2048);
            addRenderableWidget(refreshField);

            addRenderableWidget(Button.builder(Component.literal("Add account"), button -> addToken())
                    .bounds(right - 90, fieldTop, 90, 46)
                    .build());
        }

        int buttonWidth = Math.max(60, contentWidth / 3 - 6);
        int rowOne = height - 86;
        int rowTwo = height - 58;

        loginButton = addRenderableWidget(Button.builder(Component.literal("Login"), button -> loginSelected())
                .bounds(left, rowOne, buttonWidth, 20)
                .build());
        recheckButton = addRenderableWidget(Button.builder(Component.literal("Recheck"), button -> recheck())
                .bounds(left + buttonWidth + 6, rowOne, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal(showAdd ? "Close add" : "Add account"), button -> {
            showAdd = !showAdd;
            rebuildWidgets();
        }).bounds(right - buttonWidth, rowOne, buttonWidth, 20).build());

        refreshButton = addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> refreshSelected())
                .bounds(left, rowTwo, buttonWidth, 20)
                .build());
        deleteButton = addRenderableWidget(Button.builder(Component.literal("Delete"), button -> deleteSelected())
                .bounds(left + buttonWidth + 6, rowTwo, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> minecraft.setScreen(back))
                .bounds(right - buttonWidth, rowTwo, buttonWidth, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int left = contentLeft();
        int right = contentRight();
        SavedAccount selected = selectedAccount();

        graphics.drawCenteredString(font, "Select an account", width / 2, 4, 0xFFFFFF);
        if (!message.isEmpty()) {
            graphics.drawString(font, message, left, 36, messageGood ? 0x55FF55 : 0xFF6666);
        }

        drawSkinPlaceholder(graphics, left + 10, 48);
        drawDetails(graphics, selected, right - 168, 48);

        boolean blocked = selected != null && (selected.expired() || !selected.remoteValid);
        loginButton.active = selected != null && !blocked;
        recheckButton.active = !accounts.isEmpty();
        refreshButton.active = selected != null && selected.hasRefresh();
        deleteButton.active = selected != null;
    }

    private void drawSkinPlaceholder(GuiGraphics graphics, int x, int y) {
        graphics.fill(x + 8, y, x + 48, y + 40, 0xFFC69A78);
        graphics.fill(x + 8, y, x + 48, y + 10, 0xFF4A3026);
        graphics.fill(x + 16, y + 20, x + 22, y + 26, 0xFF303030);
        graphics.fill(x + 34, y + 20, x + 40, y + 26, 0xFF303030);
        graphics.fill(x + 4, y + 40, x + 52, y + 68, 0xFF3B3B46);
        graphics.drawString(font, "skin preview", x + 8, y + 72, 0x707070);
    }

    private void drawDetails(GuiGraphics graphics, SavedAccount account, int x, int y) {
        int panelWidth = 164;
        int panelHeight = Math.max(60, listBottom() - y - 6);
        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xC0000000);
        graphics.renderOutline(x, y, panelWidth, panelHeight, 0xFF555555);
        if (account == null) {
            graphics.drawString(font, "No account selected", x + 6, y + 8, 0x808080);
            return;
        }
        boolean blocked = account.expired() || !account.remoteValid;
        String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
        int line = y + 8;
        graphics.drawString(font, "Selected account", x + 6, line, 0x808080);
        line += 12;
        graphics.drawString(font, account.name, x + 6, line, blocked ? 0x808080 : 0xFFFFFF);
        line += 12;
        graphics.drawString(font, account.uuid, x + 6, line, 0xAAAAAA);
        line += 14;
        graphics.drawString(font, status, x + 6, line, blocked ? 0xFF6666 : 0x55FF55);
        line += 12;
        graphics.drawString(font, "expires " + TokenInfo.date(account.expiry), x + 6, line, 0xAAAAAA);
        line += 12;
        graphics.drawString(font, TokenInfo.remaining(account.expiry), x + 6, line, 0xAAAAAA);
        line += 14;
        graphics.drawString(font, "token " + account.maskedToken(), x + 6, line, 0x707070);
        line += 12;
        graphics.drawString(font, account.hasRefresh() ? "refresh " + account.maskedRefresh() : "no refresh token",
                x + 6, line, account.hasRefresh() ? 0x55AA55 : 0x707070);
        line += 14;
        graphics.drawString(font, "Times used: " + account.used, x + 6, line, 0xAAAAAA);
        line += 12;
        graphics.drawString(font, "Last used: " + (account.lastUsed > 0 ? TokenInfo.date(account.lastUsed) : "never"),
                x + 6, line, 0xAAAAAA);
    }

    private void loginSelected() {
        SavedAccount account = selectedAccount();
        if (account == null) {
            return;
        }
        String error = SessionActions.login(account, back);
        if (!error.isEmpty()) {
            say(error, false);
            return;
        }
        account.used++;
        account.lastUsed = System.currentTimeMillis() / 1000L;
        AccountStore.save(accounts);
    }

    private void deleteSelected() {
        SavedAccount account = selectedAccount();
        if (account == null) {
            return;
        }
        accounts.remove(account);
        AccountStore.save(accounts);
        say("Removed " + account.name, true);
        rebuildList();
    }

    private void refreshSelected() {
        SavedAccount account = selectedAccount();
        if (account == null) {
            return;
        }
        say("Refreshing " + account.name, true);
        SessionActions.refreshToken(account, refreshed -> {
            int index = accounts.indexOf(account);
            if (index >= 0) {
                accounts.set(index, refreshed);
            }
            AccountStore.save(accounts);
            say("Refreshed " + refreshed.name, true);
            rebuildList();
        }, error -> say("Failed: " + error, false));
    }

    private void recheck() {
        say("Checking tokens with Mojang...", true);
        SessionActions.recheckAll(accounts, result -> {
            say(result, true);
            rebuildList();
        });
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
            if (!refresh.isEmpty()) {
                account.refresh = refresh;
            }
            accounts.add(account);
            AccountStore.save(accounts);
            tokenField.setValue("");
            refreshField.setValue("");
            say("Added " + account.name + (account.hasRefresh() ? " with refresh token" : ""), true);
            searchField.setValue("");
            rebuildList();
        }, error -> say(error, false));
    }

    private void rebuildList() {
        if (list == null) {
            return;
        }
        String query = searchField == null ? "" : searchField.getValue().trim().toLowerCase(Locale.ROOT);
        List<AccountList.Entry> entries = new ArrayList<>();
        for (SavedAccount account : accounts) {
            boolean match = query.isEmpty() || account.name.toLowerCase(Locale.ROOT).contains(query)
                    || account.uuid.toLowerCase(Locale.ROOT).contains(query);
            if (match) {
                entries.add(list.new Entry(account));
            }
        }
        list.replaceEntries(entries);
        list.setSelected(entries.isEmpty() ? null : entries.get(0));
    }

    private SavedAccount selectedAccount() {
        AccountList.Entry entry = list == null ? null : list.getSelected();
        return entry == null ? null : entry.account;
    }

    private void say(String text, boolean good) {
        message = text;
        messageGood = good;
    }

    private int listBottom() {
        return height - (showAdd ? 154 : 98);
    }

    private int contentLeft() {
        return Math.max(10, width / 2 - 220);
    }

    private int contentRight() {
        return Math.min(width - 10, width / 2 + 220);
    }

    private final class AccountList extends ObjectSelectionList<AccountList.Entry> {
        private AccountList(Minecraft client, int width, int height, int top, int bottom) {
            super(client, width, height, top, bottom);
        }

        private final class Entry extends ObjectSelectionList.Entry<Entry> {
            private final SavedAccount account;

            private Entry(SavedAccount account) {
                this.account = account;
                setHeight(32);
            }

            @Override
            public Component getNarration() {
                return Component.literal(account.name);
            }

            @Override
            public void renderContent(GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float delta) {
                boolean blocked = account.expired() || !account.remoteValid;
                String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
                graphics.drawString(font, status + "  " + account.name, getX() + 6, getY() + 6,
                        blocked ? 0x808080 : 0xFFFFFF);
                graphics.drawString(font, TokenInfo.remaining(account.expiry), getX() + 6, getY() + 18,
                        blocked ? 0x606060 : 0xAAAAAA);
            }
        }
    }
}
