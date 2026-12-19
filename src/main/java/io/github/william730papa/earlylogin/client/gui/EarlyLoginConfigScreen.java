package io.github.william730papa.earlylogin.client.gui;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.ServerProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class EarlyLoginConfigScreen extends Screen {

    private static final int SERVER_PAGE_SIZE = 4;
    private static final int SERVER_ROW_H = 34;

    private enum Tab { SERVERS, RULES, GENERAL }

    private final Screen parent;
    private final ConfigStore store;

    // Default to Servers tab so the player immediately sees/picks servers with icons.
    private Tab activeTab = Tab.SERVERS;
    private int serverPage = 0;

    private boolean enabled;
    private int maxSends;
    private long cooldownMs;
    private int listenWindowSeconds;
    private boolean rearmOnServerSwitch;
    private boolean checkSystemChat;
    private boolean checkActionBar;
    private boolean checkTitle;
    private boolean checkSubtitle;
    private boolean logSafeStatus;
    private List<MatchRule> rules;
    private List<MatchRule> excludeRules;
    private final List<ServerProfile> servers;

    private EditBox cooldownBox;
    private EditBox listenWindowBox;
    private Component statusText = Component.empty();
    private int statusColor = 0x55FF55;

    public EarlyLoginConfigScreen(Screen parent, ConfigStore store) {
        super(Component.translatable("earlylogin.config.title"));
        this.parent = parent;
        this.store = store;
        EarlyLoginConfig cfg = store.get();
        this.enabled = cfg.enabled();
        this.maxSends = cfg.maxSendsPerConnection();
        this.cooldownMs = cfg.cooldownMs();
        this.listenWindowSeconds = cfg.listenWindowSeconds();
        this.rearmOnServerSwitch = cfg.rearmOnServerSwitch();
        this.checkSystemChat = cfg.checkSystemChat();
        this.checkActionBar = cfg.checkActionBar();
        this.checkTitle = cfg.checkTitle();
        this.checkSubtitle = cfg.checkSubtitle();
        this.logSafeStatus = cfg.logSafeStatus();
        this.rules = new ArrayList<>(cfg.rules());
        this.excludeRules = new ArrayList<>(cfg.excludeRules());
        this.servers = new ArrayList<>(cfg.servers());
    }

    @Override
    protected void init() {
        syncNumericBoxes();
        int centerX = this.width / 2;
        int tabW = 94;
        int tabY = 24;

        this.addRenderableWidget(Button.builder(
                tabLabel(Tab.SERVERS, "earlylogin.gui.tab.servers"),
                b -> switchTab(Tab.SERVERS))
            .bounds(centerX - 145, tabY, tabW, 20)
            .build());
        this.addRenderableWidget(Button.builder(
                tabLabel(Tab.RULES, "earlylogin.gui.tab.rules"),
                b -> switchTab(Tab.RULES))
            .bounds(centerX - 47, tabY, tabW, 20)
            .build());
        this.addRenderableWidget(Button.builder(
                tabLabel(Tab.GENERAL, "earlylogin.gui.tab.general"),
                b -> switchTab(Tab.GENERAL))
            .bounds(centerX + 51, tabY, tabW, 20)
            .build());

        switch (this.activeTab) {
            case SERVERS -> initServersTab(centerX);
            case RULES -> initRulesTab(centerX);
            case GENERAL -> initGeneralTab(centerX);
        }

        int btnY = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.save_reload"), b -> saveAndReload())
            .bounds(centerX - 134, btnY, 130, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX + 4, btnY, 130, 20)
            .build());
    }

    private Component tabLabel(Tab tab, String key) {
        String text = Component.translatable(key).getString();
        return Component.literal(this.activeTab == tab ? "▶ " + text + " ◀" : text);
    }

    private void switchTab(Tab next) {
        syncNumericBoxes();
        this.activeTab = next;
        this.statusText = Component.empty();
        this.rebuildWidgets();
    }

    private void initServersTab(int centerX) {
        int rowW = Math.min(400, this.width - 32);
        int leftX = centerX - rowW / 2;
        int y = 54;
        int maxPage = Math.max(0, (this.servers.size() - 1) / SERVER_PAGE_SIZE);
        this.serverPage = Math.min(this.serverPage, maxPage);
        int start = this.serverPage * SERVER_PAGE_SIZE;
        int end = Math.min(this.servers.size(), start + SERVER_PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            ServerProfile s = this.servers.get(idx);

            this.addRenderableWidget(Button.builder(Component.empty(), b -> editServer(idx))
                .bounds(leftX, y, rowW - 104, SERVER_ROW_H - 4)
                .build());
            this.addRenderableWidget(Button.builder(
                    Component.translatable(s.enabled() ? "earlylogin.gui.status_on" : "earlylogin.gui.status_off"),
                    b -> {
                        ServerProfile old = this.servers.get(idx);
                        this.servers.set(idx, new ServerProfile(
                            !old.enabled(), old.host(), old.username(),
                            old.commandTemplate(), old.obfuscatedPassword(), old.customRules()));
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 100, y + 5, 48, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.delete"),
                    b -> {
                        this.servers.remove(idx);
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 48, y + 5, 48, 20)
                .build());
            y += SERVER_ROW_H;
        }

        int navY = this.height - 56;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.add_from_list"), b -> openPickerToAdd())
            .bounds(leftX, navY, 152, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.add_manual"), b -> addServerManual("", ""))
            .bounds(leftX + 158, navY, 82, 20)
            .build());

        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (this.serverPage > 0) {
                    this.serverPage--;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 76, navY, 24, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (this.serverPage < maxPage) {
                    this.serverPage++;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 24, navY, 24, 20)
            .build());
    }

    /**
     * Human-friendly Rules tab: displays plain-language cards describing what each rule catches
     * instead of raw KW/RX regex strings. Power users can click "高级：编辑原始规则".
     */
    private void initRulesTab(int centerX) {
        int rowW = Math.min(400, this.width - 32);
        int leftX = centerX - rowW / 2;
        int y = 66;

        // Compact, human-readable toggles for positive rule groups (up to first 4 shown directly).
        int shownPos = Math.min(4, this.rules.size());
        for (int i = 0; i < shownPos; i++) {
            final int idx = i;
            MatchRule rule = this.rules.get(idx);
            this.addRenderableWidget(Button.builder(
                    Component.translatable(rule.enabled() ? "earlylogin.gui.status_on" : "earlylogin.gui.status_off"),
                    b -> {
                        MatchRule old = this.rules.get(idx);
                        this.rules.set(idx, new MatchRule(!old.enabled(), old.type(), old.pattern(), old.label()));
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 56, y, 52, 20)
                .build());
            y += 26;
        }

        // One-click summary toggle for all exclude rules + advanced raw editors
        int bottomNavY = this.height - 56;
        this.addRenderableWidget(Button.builder(
                Component.translatable("earlylogin.gui.advanced_match_rules", this.rules.size()),
                b -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new RulesListScreen(
                            this,
                            Component.translatable("earlylogin.gui.rules_positive"),
                            this.rules,
                            updated -> {
                                this.rules = new ArrayList<>(updated);
                                this.rebuildWidgets();
                            }
                        ));
                    }
                })
            .bounds(leftX, bottomNavY, rowW / 2 - 4, 20)
            .build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("earlylogin.gui.advanced_exclude_rules", this.excludeRules.size()),
                b -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new RulesListScreen(
                            this,
                            Component.translatable("earlylogin.gui.rules_exclude"),
                            this.excludeRules,
                            updated -> {
                                this.excludeRules = new ArrayList<>(updated);
                                this.rebuildWidgets();
                            }
                        ));
                    }
                })
            .bounds(leftX + rowW / 2 + 4, bottomNavY, rowW / 2 - 4, 20)
            .build());
    }

    private void initGeneralTab(int centerX) {
        int colW = 172;
        int gap = 12;
        int leftX = centerX - colW - gap / 2;
        int rightX = centerX + gap / 2;
        int y = 54;

        this.addRenderableWidget(CycleButton.onOffBuilder(this.enabled)
            .create(leftX, y, colW, 20, Component.translatable("earlylogin.gui.enabled"),
                (btn, v) -> this.enabled = v));
        this.addRenderableWidget(CycleButton.<Integer>builder(i -> Component.literal(String.valueOf(i)))
            .withValues(1, 2, 3, 4, 5)
            .withInitialValue(Math.max(1, Math.min(5, this.maxSends)))
            .create(rightX, y, colW, 20, Component.translatable("earlylogin.gui.max_sends"),
                (btn, v) -> this.maxSends = v));

        y += 36;
        this.cooldownBox = new EditBox(this.font, leftX, y, colW, 18, Component.translatable("earlylogin.gui.cooldown_ms"));
        this.cooldownBox.setMaxLength(10);
        this.cooldownBox.setValue(String.valueOf(this.cooldownMs));
        this.addRenderableWidget(this.cooldownBox);

        this.listenWindowBox = new EditBox(this.font, rightX, y, colW, 18, Component.translatable("earlylogin.gui.listen_window"));
        this.listenWindowBox.setMaxLength(10);
        this.listenWindowBox.setValue(String.valueOf(this.listenWindowSeconds));
        this.addRenderableWidget(this.listenWindowBox);

        y += 28;
        this.addRenderableWidget(CycleButton.onOffBuilder(this.checkSystemChat)
            .create(leftX, y, colW, 20, Component.translatable("earlylogin.gui.channel_system"),
                (btn, v) -> this.checkSystemChat = v));
        this.addRenderableWidget(CycleButton.onOffBuilder(this.checkActionBar)
            .create(rightX, y, colW, 20, Component.translatable("earlylogin.gui.channel_actionbar"),
                (btn, v) -> this.checkActionBar = v));

        y += 24;
        this.addRenderableWidget(CycleButton.onOffBuilder(this.checkTitle)
            .create(leftX, y, colW, 20, Component.translatable("earlylogin.gui.channel_title"),
                (btn, v) -> this.checkTitle = v));
        this.addRenderableWidget(CycleButton.onOffBuilder(this.checkSubtitle)
            .create(rightX, y, colW, 20, Component.translatable("earlylogin.gui.channel_subtitle"),
                (btn, v) -> this.checkSubtitle = v));

        y += 24;
        this.addRenderableWidget(CycleButton.onOffBuilder(this.rearmOnServerSwitch)
            .create(leftX, y, colW, 20, Component.translatable("earlylogin.gui.rearm_switch"),
                (btn, v) -> this.rearmOnServerSwitch = v));
        this.addRenderableWidget(CycleButton.onOffBuilder(this.logSafeStatus)
            .create(rightX, y, colW, 20, Component.translatable("earlylogin.gui.log_safe"),
                (btn, v) -> this.logSafeStatus = v));
    }

    private void openPickerToAdd() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerPickerScreen(
                this,
                entry -> addServerManual(entry.address(), entry.name()),
                () -> addServerManual("", "")
            ));
        }
    }

    private void addServerManual(String prefillHost, String prefillName) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerProfileEditorScreen(
                this, this.store, buildWorkingConfig(), null, prefillHost, prefillName,
                profile -> {
                    this.servers.add(profile);
                    this.activeTab = Tab.SERVERS;
                    this.rebuildWidgets();
                }
            ));
        }
    }

    private void editServer(int idx) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerProfileEditorScreen(
                this, this.store, buildWorkingConfig(), this.servers.get(idx), "", "",
                profile -> {
                    this.servers.set(idx, profile);
                    this.rebuildWidgets();
                }
            ));
        }
    }

    private void syncNumericBoxes() {
        if (this.cooldownBox != null) {
            try {
                this.cooldownMs = Long.parseLong(this.cooldownBox.getValue().trim());
            } catch (NumberFormatException ignored) {
                // Keep previous value; saveAndReload reports validation errors clearly.
            }
        }
        if (this.listenWindowBox != null) {
            try {
                this.listenWindowSeconds = Integer.parseInt(this.listenWindowBox.getValue().trim());
            } catch (NumberFormatException ignored) {
                // Keep previous value; saveAndReload reports validation errors clearly.
            }
        }
    }

    private EarlyLoginConfig buildWorkingConfig() {
        syncNumericBoxes();
        return new EarlyLoginConfig(
            this.enabled,
            this.maxSends,
            this.cooldownMs,
            this.listenWindowSeconds,
            this.rearmOnServerSwitch,
            this.checkSystemChat,
            this.checkActionBar,
            this.checkTitle,
            this.checkSubtitle,
            this.logSafeStatus,
            this.rules,
            this.excludeRules,
            this.servers
        );
    }

    private void saveAndReload() {
        syncNumericBoxes();
        if (this.cooldownBox != null) {
            try {
                this.cooldownMs = Long.parseLong(this.cooldownBox.getValue().trim());
            } catch (NumberFormatException e) {
                this.statusText = Component.translatable("earlylogin.gui.error_number");
                this.statusColor = 0xFF5555;
                return;
            }
        }
        if (this.listenWindowBox != null) {
            try {
                this.listenWindowSeconds = Integer.parseInt(this.listenWindowBox.getValue().trim());
            } catch (NumberFormatException e) {
                this.statusText = Component.translatable("earlylogin.gui.error_number");
                this.statusColor = 0xFF5555;
                return;
            }
        }

        ConfigStore.SaveResult result = this.store.saveAndReload(buildWorkingConfig());
        if (result.success()) {
            this.statusText = Component.translatable("earlylogin.gui.saved_ok");
            this.statusColor = 0x55FF55;
        } else {
            this.statusText = Component.literal(result.errors().get(0));
            this.statusColor = 0xFF5555;
        }
    }

    private String humanizeRuleTitle(MatchRule rule) {
        String p = rule.pattern().toLowerCase();
        if (p.equals("use /login")) {
            return Component.translatable("earlylogin.gui.rule_human.use_login").getString();
        }
        if (p.equals("/login <password>")) {
            return Component.translatable("earlylogin.gui.rule_human.login_pw_en").getString();
        }
        if (p.equals("/login <密码>")) {
            return Component.translatable("earlylogin.gui.rule_human.login_pw_zh").getString();
        }
        if (p.contains("(?:请|使用|输入|type|use|run)")) {
            return Component.translatable("earlylogin.gui.rule_human.cmd_prompt").getString();
        }
        if (p.contains("please\\s+(?:login|log\\s+in|authenticate)")) {
            return Component.translatable("earlylogin.gui.rule_human.please_login").getString();
        }
        return rule.displayLabel();
    }

    private String humanizeRuleExample(MatchRule rule) {
        String p = rule.pattern().toLowerCase();
        if (p.equals("use /login")) {
            return "例: Use /login <password> to authenticate.";
        }
        if (p.equals("/login <password>")) {
            return "例: Please type /login <password>";
        }
        if (p.equals("/login <密码>")) {
            return "例: 请输入 /login <密码> 完成登录";
        }
        if (p.contains("(?:请|使用|输入|type|use|run)")) {
            return "例: 请使用 /l 密码 或 type /login";
        }
        if (p.contains("please\\s+(?:login|log\\s+in|authenticate)")) {
            return "例: Please authenticate / 请先登录 / 您尚未登录";
        }
        return trimTo(rule.pattern(), 42);
    }

    private static String trimTo(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 9, 0xFFFFFF);

        if (this.activeTab == Tab.SERVERS) {
            int rowW = Math.min(400, this.width - 32);
            int leftX = centerX - rowW / 2;
            int maxPage = Math.max(0, (this.servers.size() - 1) / SERVER_PAGE_SIZE);
            graphics.drawCenteredString(this.font, (this.serverPage + 1) + "/" + (maxPage + 1), leftX + rowW - 38, this.height - 50, 0xCCCCCC);

            if (this.servers.isEmpty()) {
                graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.servers_empty"), centerX, 96, 0xDDDDDD);
                graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.servers_empty_hint"), centerX, 112, 0xAAAAAA);
            } else {
                int start = this.serverPage * SERVER_PAGE_SIZE;
                int end = Math.min(this.servers.size(), start + SERVER_PAGE_SIZE);
                int y = 54;
                for (int i = start; i < end; i++) {
                    ServerProfile s = this.servers.get(i);
                    ServerIconCache.ServerEntry resolved = ServerIconCache.findByAddress(this.minecraft, s.host());
                    var icon = resolved != null ? resolved.icon() : ServerIconCache.UNKNOWN_ICON;
                    String title = resolved != null ? resolved.name() : s.host();
                    String userSuffix = s.username().isEmpty() ? "" : " · " + s.username();
                    String subtitle = s.host() + userSuffix;
                    boolean hasPassword = !s.obfuscatedPassword().isBlank();
                    String badge = !s.enabled()
                        ? Component.translatable("earlylogin.gui.badge_disabled").getString()
                        : (hasPassword
                            ? Component.translatable("earlylogin.gui.badge_ready").getString()
                            : Component.translatable("earlylogin.gui.badge_no_pw").getString());
                    int badgeColor = !s.enabled() ? 0xAAAAAA : (hasPassword ? 0x55FF55 : 0xFFAA00);

                    graphics.blit(icon, leftX + 6, y + 5, 0, 0, 20, 20, 20, 20);
                    graphics.drawString(this.font, trimTo(title, 22), leftX + 32, y + 5, 0xFFFFFF);
                    graphics.drawString(this.font, trimTo(subtitle, 30), leftX + 32, y + 16, 0xBBBBBB);
                    int badgeW = this.font.width(badge);
                    graphics.drawString(this.font, badge, leftX + rowW - 108 - badgeW, y + 11, badgeColor);

                    y += SERVER_ROW_H;
                }
            }
        } else if (this.activeTab == Tab.RULES) {
            int rowW = Math.min(400, this.width - 32);
            int leftX = centerX - rowW / 2;

            graphics.drawString(this.font, Component.translatable("earlylogin.gui.rules_human_header"), leftX, 52, 0x55FF55);
            int y = 66;
            int shownPos = Math.min(4, this.rules.size());
            for (int i = 0; i < shownPos; i++) {
                MatchRule rule = this.rules.get(i);
                graphics.fill(leftX, y - 1, leftX + rowW - 60, y + 22, 0x55000000);
                graphics.drawString(this.font, humanizeRuleTitle(rule), leftX + 6, y + 1, rule.enabled() ? 0xFFFFFF : 0x888888);
                graphics.drawString(this.font, humanizeRuleExample(rule), leftX + 6, y + 12, 0xAAAAAA);
                y += 26;
            }
            if (this.rules.size() > 4) {
                graphics.drawString(this.font,
                    Component.translatable("earlylogin.gui.rules_more_hint", this.rules.size() - 4),
                    leftX + 4, y + 2, 0xCCCCCC);
            }
            graphics.drawString(this.font,
                Component.translatable("earlylogin.gui.rules_exclude_summary", this.excludeRules.size()),
                leftX + 4, this.height - 72, 0xFFCC66);
        } else if (this.activeTab == Tab.GENERAL) {
            int colW = 172;
            int gap = 12;
            int leftX = centerX - colW - gap / 2;
            int rightX = centerX + gap / 2;
            graphics.drawString(this.font, Component.translatable("earlylogin.gui.cooldown_ms"), leftX, 80, 0xCCCCCC);
            graphics.drawString(this.font, Component.translatable("earlylogin.gui.listen_window"), rightX, 80, 0xCCCCCC);
            graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.obfuscation_note"), centerX, this.height - 52, 0xBBBB88);
        }

        if (!this.statusText.getString().isEmpty()) {
            graphics.drawCenteredString(this.font, this.statusText, centerX, this.height - 40, this.statusColor);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
