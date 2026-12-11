package com.sessionlogin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class AccountsScreen extends Screen {
    private static final UUID NIL_UUID = new UUID(0L, 0L);

    private final Screen back;
    private List<SavedAccount> accounts;
    private EditBox search;
    private AccountList list;
    private PlayerSkinWidget skin;
    private Button loginButton;
    private Button refreshButton;
    private Button deleteButton;
    private String message = "";

    public AccountsScreen(Screen back) {
        super(Component.literal("Select an account"));
        this.back = back;
        this.accounts = AccountStore.load();
    }

    @Override
    protected void init() {
        search = new EditBox(font, width / 2 - 75, 11, 150, 20, Component.literal("Search"));
        search.setHint(Component.literal("Search accounts"));
        search.setResponder(value -> rebuildList());
        addRenderableWidget(search);

        if (skin == null) {
            skin = new PlayerSkinWidget(85, 120, minecraft.getEntityModels(), this::currentSkin);
        }
        skin.setX(5);
        skin.setY(height / 2 - 60);
        addRenderableWidget(skin);

        int leftColumn = width / 2 - 154;
        int middleColumn = width / 2 - 50;
        int rightColumn = width / 2 + 54;
        int topRow = height - 48;
        int bottomRow = height - 24;

        loginButton = addRenderableWidget(Button.builder(Component.literal("Login"), button -> loginSelected())
                .bounds(leftColumn, topRow, 100, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Recheck"), button -> recheck())
                .bounds(middleColumn, topRow, 100, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Add account"), button -> minecraft.setScreen(new AddAccountScreen(this)))
                .bounds(rightColumn, topRow, 100, 20)
                .build());

        refreshButton = addRenderableWidget(Button.builder(Component.literal("Refresh"), button -> refreshSelected())
                .bounds(leftColumn, bottomRow, 100, 20)
                .build());
        deleteButton = addRenderableWidget(Button.builder(Component.literal("Delete"), button -> deleteSelected())
                .bounds(middleColumn, bottomRow, 100, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> minecraft.setScreen(back))
                .bounds(rightColumn, bottomRow, 100, 20)
                .build());

        list = new AccountList(minecraft, width, Math.max(40, height - 86), 34);
        list.setX(0);
        addRenderableWidget(list);
        rebuildList();
        updateSelected();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, 1, 0xFFFFFFFF);
        if (!message.isEmpty()) {
            graphics.fill(width / 2 - 150, 29, width / 2 + 150, 45, 0xD0000000);
            graphics.drawCenteredString(font, message, width / 2, 33, 0xFFFF8888);
        }
        drawDetails(graphics, selectedAccount());
        updateSelected();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(back);
    }

    private PlayerSkin currentSkin() {
        SavedAccount account = selectedAccount();
        UUID uuid = NIL_UUID;
        if (account != null) {
            try {
                uuid = UUID.fromString(account.uuid);
            } catch (RuntimeException e) {
                uuid = NIL_UUID;
            }
        }
        return DefaultPlayerSkin.get(uuid);
    }

    private void drawDetails(GuiGraphics graphics, SavedAccount account) {
        int x = Math.max(width - 172, width / 2 + 154);
        int panelWidth = 168;
        int panelHeight = 126;
        graphics.fill(x, 34, x + panelWidth, 34 + panelHeight, 0xC0000000);
        graphics.renderOutline(x, 34, panelWidth, panelHeight, 0xFF555555);
        if (account == null) {
            graphics.drawString(font, "No account selected", x + 6, 42, 0xFF808080);
            return;
        }
        boolean blocked = account.expired() || !account.remoteValid;
        String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
        int line = 42;
        graphics.drawString(font, account.name, x + 6, line, blocked ? 0xFF808080 : 0xFFFFFFFF);
        line += 12;
        graphics.drawString(font, account.uuid, x + 6, line, 0xFFAAAAAA);
        line += 14;
        graphics.drawString(font, status, x + 6, line, blocked ? 0xFFFF6666 : 0xFF55FF55);
        line += 12;
        graphics.drawString(font, TokenInfo.date(account.expiry), x + 6, line, 0xFFAAAAAA);
        line += 12;
        graphics.drawString(font, TokenInfo.remaining(account.expiry), x + 6, line, 0xFFAAAAAA);
        line += 14;
        graphics.drawString(font, "token " + account.maskedToken(), x + 6, line, 0xFF707070);
        line += 12;
        graphics.drawString(font, account.hasRefresh() ? "refresh " + account.maskedRefresh() : "no refresh token",
                x + 6, line, account.hasRefresh() ? 0xFF55AA55 : 0xFF707070);
        line += 14;
        graphics.drawString(font, "Times used: " + account.used, x + 6, line, 0xFFAAAAAA);
        line += 12;
        graphics.drawString(font, "Last used: " + (account.lastUsed > 0 ? TokenInfo.date(account.lastUsed) : "never"),
                x + 6, line, 0xFFAAAAAA);
    }

    private void updateSelected() {
        SavedAccount account = selectedAccount();
        boolean blocked = account != null && (account.expired() || !account.remoteValid);
        loginButton.active = account != null && !blocked;
        refreshButton.active = account != null && account.hasRefresh();
        deleteButton.active = account != null;
        skin.visible = account != null;
    }

    private void loginSelected() {
        SavedAccount account = selectedAccount();
        if (account == null) {
            return;
        }
        String error = SessionActions.login(account, back);
        if (!error.isEmpty()) {
            message = error;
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
        message = "Removed " + account.name;
        rebuildList();
    }

    private void refreshSelected() {
        SavedAccount account = selectedAccount();
        if (account == null) {
            return;
        }
        message = "Refreshing " + account.name;
        SessionActions.refreshToken(account, refreshed -> {
            int index = accounts.indexOf(account);
            if (index >= 0) {
                accounts.set(index, refreshed);
            }
            AccountStore.save(accounts);
            message = "Refreshed " + refreshed.name;
            rebuildList();
        }, error -> message = error);
    }

    private void recheck() {
        message = "Checking tokens with Mojang";
        SessionActions.recheckAll(accounts, result -> {
            message = result;
            rebuildList();
        });
    }

    void addAccount(SavedAccount account) {
        accounts.add(account);
        AccountStore.save(accounts);
        search.setValue("");
        rebuildList();
        minecraft.setScreen(this);
    }

    private void rebuildList() {
        if (list == null) {
            return;
        }
        String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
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

    private final class AccountList extends ObjectSelectionList<AccountList.Entry> {
        private AccountList(Minecraft client, int width, int height, int top) {
            super(client, width, height, top, 26);
        }

        @Override
        public int getRowWidth() {
            return Math.min(super.getRowWidth(), width - 200);
        }

        private final class Entry extends ObjectSelectionList.Entry<Entry> {
            private final SavedAccount account;

            private Entry(SavedAccount account) {
                this.account = account;
                setHeight(26);
            }

            @Override
            public Component getNarration() {
                return Component.literal(account.name);
            }

            @Override
            public void renderContent(GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float delta) {
                boolean blocked = account.expired() || !account.remoteValid;
                String status = account.expired() ? "EXPIRED" : (account.remoteValid ? "VALID" : "REJECTED");
                graphics.drawString(font, status + "  " + account.name, getX() + 100, getY() + 4,
                        blocked ? 0xFF808080 : 0xFFFFFFFF);
                graphics.drawString(font, TokenInfo.remaining(account.expiry), getX() + 100, getY() + 15,
                        blocked ? 0xFF606060 : 0xFFAAAAAA);
            }
        }
    }
}
