package io.github.william730papa.earlylogin.client.gui;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.MatchType;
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

    private static final int PAGE_SIZE = 5;

    private enum Tab { GENERAL, SERVERS, RULES }

    private final Screen parent;
    private final ConfigStore store;

    private Tab activeTab = Tab.GENERAL;
    private boolean showExcludeRules = false;
    private int serverPage = 0;
    private int rulePage = 0;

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
    private final List<MatchRule> rules;
    private final List<MatchRule> excludeRules;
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
        int tabW = 90;
        int tabY = 26;

        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.tab.general"),
                b -> switchTab(Tab.GENERAL))
            .bounds(centerX - 139, tabY, tabW, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.tab.servers"),
                b -> switchTab(Tab.SERVERS))
            .bounds(centerX - 45, tabY, tabW, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.tab.rules"),
                b -> switchTab(Tab.RULES))
            .bounds(centerX + 49, tabY, tabW, 20)
            .build());

        switch (this.activeTab) {
            case GENERAL -> initGeneralTab(centerX);
            case SERVERS -> initServersTab(centerX);
            case RULES -> initRulesTab(centerX);
        }

        int btnY = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.save_reload"), b -> saveAndReload())
            .bounds(centerX - 134, btnY, 130, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX + 4, btnY, 130, 20)
            .build());
    }

    private void switchTab(Tab next) {
        syncNumericBoxes();
        this.activeTab = next;
        this.statusText = Component.empty();
        this.rebuildWidgets();
    }

    private void initGeneralTab(int centerX) {
        int colW = 170;
        int gap = 12;
        int leftX = centerX - colW - gap / 2;
        int rightX = centerX + gap / 2;
        int y = 56;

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

    private void initServersTab(int centerX) {
        int rowW = Math.min(400, this.width - 32);
        int leftX = centerX - rowW / 2;
        int y = 56;
        int maxPage = Math.max(0, (this.servers.size() - 1) / PAGE_SIZE);
        this.serverPage = Math.min(this.serverPage, maxPage);
        int start = this.serverPage * PAGE_SIZE;
        int end = Math.min(this.servers.size(), start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            ServerProfile s = this.servers.get(idx);
            String userSuffix = s.username().isEmpty() ? "" : " (" + s.username() + ")";
            String label = trimTo((s.enabled() ? "[ON] " : "[OFF] ") + s.host() + userSuffix, 36);

            this.addRenderableWidget(Button.builder(Component.literal(label), b -> editServer(idx))
                .bounds(leftX, y, rowW - 104, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.literal(s.enabled() ? "ON" : "OFF"),
                    b -> {
                        ServerProfile old = this.servers.get(idx);
                        this.servers.set(idx, new ServerProfile(
                            !old.enabled(), old.host(), old.username(),
                            old.commandTemplate(), old.obfuscatedPassword(), old.customRules()));
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 100, y, 48, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.delete"),
                    b -> {
                        this.servers.remove(idx);
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 48, y, 48, 20)
                .build());
            y += 24;
        }

        int navY = this.height - 56;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.add_server"), b -> addServer())
            .bounds(leftX, navY, 110, 20)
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

    private void initRulesTab(int centerX) {
        int rowW = Math.min(400, this.width - 32);
        int leftX = centerX - rowW / 2;

        this.addRenderableWidget(Button.builder(
                Component.translatable(this.showExcludeRules ? "earlylogin.gui.rules_exclude" : "earlylogin.gui.rules_positive"),
                b -> {
                    this.showExcludeRules = !this.showExcludeRules;
                    this.rulePage = 0;
                    this.rebuildWidgets();
                })
            .bounds(leftX, 52, 160, 20)
            .build());

        List<MatchRule> activeList = this.showExcludeRules ? this.excludeRules : this.rules;
        int y = 78;
        int maxPage = Math.max(0, (activeList.size() - 1) / PAGE_SIZE);
        this.rulePage = Math.min(this.rulePage, maxPage);
        int start = this.rulePage * PAGE_SIZE;
        int end = Math.min(activeList.size(), start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            MatchRule rule = activeList.get(idx);
            String kind = rule.type() == MatchType.REGEX ? "RX " : "KW ";
            String label = trimTo((rule.enabled() ? "[ON] " : "[OFF] ") + kind + rule.displayLabel(), 38);

            this.addRenderableWidget(Button.builder(Component.literal(label), b -> editRule(activeList, idx))
                .bounds(leftX, y, rowW - 104, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.literal(rule.enabled() ? "ON" : "OFF"),
                    b -> {
                        MatchRule old = activeList.get(idx);
                        activeList.set(idx, new MatchRule(!old.enabled(), old.type(), old.pattern(), old.label()));
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 100, y, 48, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.delete"),
                    b -> {
                        activeList.remove(idx);
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 48, y, 48, 20)
                .build());
            y += 24;
        }

        int navY = this.height - 56;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.add_rule"), b -> addRule(activeList))
            .bounds(leftX, navY, 110, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (this.rulePage > 0) {
                    this.rulePage--;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 76, navY, 24, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (this.rulePage < maxPage) {
                    this.rulePage++;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 24, navY, 24, 20)
            .build());
    }

    private void addServer() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerProfileEditorScreen(
                this, this.store, buildWorkingConfig(), null,
                profile -> {
                    this.servers.add(profile);
                    this.rebuildWidgets();
                }
            ));
        }
    }

    private void editServer(int idx) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerProfileEditorScreen(
                this, this.store, buildWorkingConfig(), this.servers.get(idx),
                profile -> {
                    this.servers.set(idx, profile);
                    this.rebuildWidgets();
                }
            ));
        }
    }

    private void addRule(List<MatchRule> target) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new RuleEditorScreen(this, null, rule -> {
                target.add(rule);
                this.rebuildWidgets();
            }));
        }
    }

    private void editRule(List<MatchRule> target, int idx) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new RuleEditorScreen(this, target.get(idx), updated -> {
                target.set(idx, updated);
                this.rebuildWidgets();
            }));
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

    private static String trimTo(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 10, 0xFFFFFF);

        if (this.activeTab == Tab.GENERAL) {
            int colW = 170;
            int gap = 12;
            int leftX = centerX - colW - gap / 2;
            int rightX = centerX + gap / 2;
            graphics.drawString(this.font, Component.translatable("earlylogin.gui.cooldown_ms"), leftX, 82, 0xCCCCCC);
            graphics.drawString(this.font, Component.translatable("earlylogin.gui.listen_window"), rightX, 82, 0xCCCCCC);
            graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.obfuscation_note"), centerX, this.height - 52, 0xBBBB88);
        } else if (this.activeTab == Tab.SERVERS) {
            int rowW = Math.min(400, this.width - 32);
            int leftX = centerX - rowW / 2;
            int maxPage = Math.max(0, (this.servers.size() - 1) / PAGE_SIZE);
            graphics.drawCenteredString(this.font, (this.serverPage + 1) + "/" + (maxPage + 1), leftX + rowW - 38, this.height - 50, 0xCCCCCC);
            if (this.servers.isEmpty()) {
                graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.servers_empty"), centerX, 90, 0xAAAAAA);
            }
        } else if (this.activeTab == Tab.RULES) {
            List<MatchRule> activeList = this.showExcludeRules ? this.excludeRules : this.rules;
            int rowW = Math.min(400, this.width - 32);
            int leftX = centerX - rowW / 2;
            int maxPage = Math.max(0, (activeList.size() - 1) / PAGE_SIZE);
            graphics.drawCenteredString(this.font, (this.rulePage + 1) + "/" + (maxPage + 1), leftX + rowW - 38, this.height - 50, 0xCCCCCC);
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
