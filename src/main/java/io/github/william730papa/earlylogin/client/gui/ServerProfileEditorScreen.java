package io.github.william730papa.earlylogin.client.gui;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.ServerProfile;
import io.github.william730papa.earlylogin.core.EarlyLoginCoordinator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ServerProfileEditorScreen extends Screen {

    private final Screen parent;
    private final ConfigStore store;
    private final EarlyLoginConfig workingConfig;
    private final Consumer<ServerProfile> onSave;

    private boolean enabled;
    private boolean revealPassword = false;
    private String draftPassword;
    private List<MatchRule> customRules;
    private String currentHost;
    private String displayName = "";
    private ServerIconCache.ServerEntry resolvedEntry;

    private EditBox hostBox;
    private EditBox userBox;
    private EditBox passwordBox;
    private EditBox commandBox;
    private EditBox testerBox;
    private Component testResultText = Component.empty();
    private int testResultColor = 0xCCCCCC;
    private Component errorText = Component.empty();

    private final String initialUser;
    private final String initialCommand;

    public ServerProfileEditorScreen(
        Screen parent,
        ConfigStore store,
        EarlyLoginConfig workingConfig,
        ServerProfile initial,
        String prefillHost,
        String prefillName,
        Consumer<ServerProfile> onSave
    ) {
        super(Component.translatable("earlylogin.gui.server_editor.title"));
        this.parent = parent;
        this.store = store;
        this.workingConfig = workingConfig;
        this.onSave = onSave;
        if (initial != null) {
            this.enabled = initial.enabled();
            this.draftPassword = store.codec().decode(initial.obfuscatedPassword());
            this.customRules = new ArrayList<>(initial.customRules());
            this.currentHost = initial.host();
            this.initialUser = initial.username();
            this.initialCommand = initial.commandTemplate();
        } else {
            this.enabled = true;
            this.draftPassword = "";
            this.customRules = new ArrayList<>();
            this.currentHost = prefillHost != null ? prefillHost : "";
            this.displayName = prefillName != null ? prefillName : "";
            this.initialUser = "";
            this.initialCommand = ServerProfile.DEFAULT_COMMAND_TEMPLATE;
        }
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int fieldW = Math.min(350, this.width - 40);
        int leftX = centerX - fieldW / 2;
        int y = 28;

        String hostVal = this.hostBox != null ? this.hostBox.getValue() : this.currentHost;
        String userVal = this.userBox != null ? this.userBox.getValue() : this.initialUser;
        String passVal = this.passwordBox != null ? this.passwordBox.getValue() : this.draftPassword;
        String cmdVal = this.commandBox != null ? this.commandBox.getValue() : this.initialCommand;
        String testVal = this.testerBox != null ? this.testerBox.getValue() : "";

        this.resolvedEntry = ServerIconCache.findByAddress(this.minecraft, hostVal);
        if (this.resolvedEntry != null && this.displayName.isEmpty()) {
            this.displayName = this.resolvedEntry.name();
        }

        // Top action row: Pick from server list + Enabled toggle
        this.addRenderableWidget(Button.builder(
                Component.translatable("earlylogin.gui.pick_server"),
                b -> openServerPicker())
            .bounds(leftX, y, 165, 20)
            .build());
        this.addRenderableWidget(
            CycleButton.onOffBuilder(this.enabled)
                .create(leftX + 173, y, fieldW - 173, 20, Component.translatable("earlylogin.gui.enabled"),
                    (btn, val) -> this.enabled = val)
        );

        y += 38;
        this.hostBox = new EditBox(this.font, leftX, y, fieldW, 18, Component.translatable("earlylogin.gui.server_host"));
        this.hostBox.setMaxLength(160);
        this.hostBox.setValue(hostVal);
        this.hostBox.setHint(Component.literal("play.example.com:25565"));
        this.hostBox.setResponder(s -> {
            this.currentHost = s;
            this.resolvedEntry = ServerIconCache.findByAddress(this.minecraft, s);
            this.displayName = this.resolvedEntry != null ? this.resolvedEntry.name() : "";
        });
        this.addRenderableWidget(this.hostBox);

        y += 32;
        int passW = fieldW - 60;
        this.passwordBox = new EditBox(this.font, leftX, y, passW, 18, Component.translatable("earlylogin.gui.server_password"));
        this.passwordBox.setMaxLength(256);
        this.passwordBox.setValue(passVal);
        this.passwordBox.setFormatter((text, firstIdx) -> {
            if (this.revealPassword) {
                return FormattedCharSequence.forward(text, Style.EMPTY);
            }
            return FormattedCharSequence.forward("•".repeat(text.length()), Style.EMPTY);
        });
        this.addRenderableWidget(this.passwordBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable(this.revealPassword ? "earlylogin.gui.hide" : "earlylogin.gui.show"),
                b -> {
                    this.revealPassword = !this.revealPassword;
                    b.setMessage(Component.translatable(this.revealPassword ? "earlylogin.gui.hide" : "earlylogin.gui.show"));
                })
            .bounds(leftX + passW + 4, y - 1, 56, 20)
            .build());

        y += 32;
        int cmdW = fieldW - 116;
        this.commandBox = new EditBox(this.font, leftX, y, cmdW, 18, Component.translatable("earlylogin.gui.command_template"));
        this.commandBox.setMaxLength(160);
        this.commandBox.setValue(cmdVal);
        this.commandBox.setResponder(s -> updateRuleTest());
        this.addRenderableWidget(this.commandBox);

        this.addRenderableWidget(Button.builder(Component.literal("/login"), b -> this.commandBox.setValue("/login $p"))
            .bounds(leftX + cmdW + 4, y - 1, 60, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal("/l"), b -> this.commandBox.setValue("/l $p"))
            .bounds(leftX + cmdW + 68, y - 1, 48, 20)
            .build());

        y += 32;
        int userW = fieldW - 140;
        this.userBox = new EditBox(this.font, leftX, y, userW, 18, Component.translatable("earlylogin.gui.server_user"));
        this.userBox.setMaxLength(64);
        this.userBox.setValue(userVal);
        this.userBox.setHint(Component.translatable("earlylogin.gui.server_user_hint"));
        this.addRenderableWidget(this.userBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("earlylogin.gui.custom_rules_btn", this.customRules.size()),
                b -> {
                    this.draftPassword = this.passwordBox.getValue();
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new RulesListScreen(
                            this,
                            Component.translatable("earlylogin.gui.custom_rules.title"),
                            this.customRules,
                            updated -> {
                                this.customRules = new ArrayList<>(updated);
                                updateRuleTest();
                            }
                        ));
                    }
                })
            .bounds(leftX + userW + 6, y - 1, 134, 20)
            .build());

        y += 32;
        this.testerBox = new EditBox(this.font, leftX, y, fieldW, 18, Component.translatable("earlylogin.gui.rule_tester"));
        this.testerBox.setMaxLength(512);
        this.testerBox.setValue(testVal);
        this.testerBox.setHint(Component.translatable("earlylogin.gui.rule_tester_hint"));
        this.testerBox.setResponder(s -> updateRuleTest());
        this.addRenderableWidget(this.testerBox);

        int btnY = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.apply"), b -> saveAndClose())
            .bounds(centerX - 104, btnY, 100, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX + 4, btnY, 100, 20)
            .build());

        updateRuleTest();
    }

    private void openServerPicker() {
        this.draftPassword = this.passwordBox.getValue();
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ServerPickerScreen(
                this,
                entry -> {
                    this.currentHost = entry.address();
                    this.displayName = entry.name();
                    this.resolvedEntry = entry;
                    if (this.hostBox != null) {
                        this.hostBox.setValue(entry.address());
                    }
                },
                () -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(this);
                    }
                }
            ));
        }
    }

    private void updateRuleTest() {
        String sample = this.testerBox != null ? this.testerBox.getValue() : "";
        if (sample.isBlank()) {
            this.testResultText = Component.empty();
            return;
        }
        String cmd = this.commandBox != null ? this.commandBox.getValue() : this.initialCommand;
        ServerProfile probe = new ServerProfile(
            true,
            this.hostBox != null ? this.hostBox.getValue() : "",
            "",
            cmd,
            "",
            this.customRules
        );
        EarlyLoginCoordinator.TestOutcome outcome = EarlyLoginCoordinator.testPrompt(this.workingConfig, probe, sample);
        if (outcome.matched()) {
            this.testResultText = Component.translatable(
                "earlylogin.gui.test_hit", outcome.ruleLabel(), outcome.maskedCommandPreview());
            this.testResultColor = 0x55FF55;
        } else if (outcome.excluded()) {
            this.testResultText = Component.translatable("earlylogin.gui.test_excluded", outcome.ruleLabel());
            this.testResultColor = 0xFFAA00;
        } else {
            this.testResultText = Component.translatable("earlylogin.gui.test_miss");
            this.testResultColor = 0xAAAAAA;
        }
    }

    private void saveAndClose() {
        String host = this.hostBox.getValue().trim();
        if (host.isEmpty()) {
            this.errorText = Component.translatable("earlylogin.gui.error_empty_host");
            return;
        }
        String obfuscated = this.store.codec().encode(this.passwordBox.getValue());
        ServerProfile profile = new ServerProfile(
            this.enabled,
            host,
            this.userBox.getValue().trim(),
            this.commandBox.getValue().trim(),
            obfuscated,
            this.customRules
        );
        this.onSave.accept(profile);
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int fieldW = Math.min(350, this.width - 40);
        int leftX = centerX - fieldW / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 11, 0xFFFFFF);

        // Server icon + friendly name line right above address box
        if (this.resolvedEntry != null) {
            graphics.blit(this.resolvedEntry.icon(), leftX, 52, 0, 0, 12, 12, 12, 12);
            String label = Component.translatable("earlylogin.gui.server_host").getString()
                + "  —  " + this.resolvedEntry.name();
            graphics.drawString(this.font, label, leftX + 16, 54, 0x55FF55);
        } else {
            graphics.drawString(this.font, Component.translatable("earlylogin.gui.server_host"), leftX, 54, 0xCCCCCC);
        }

        graphics.drawString(this.font, Component.translatable("earlylogin.gui.server_password"), leftX, 86, 0xCCCCCC);
        graphics.drawString(this.font, Component.translatable("earlylogin.gui.command_template"), leftX, 118, 0xCCCCCC);
        graphics.drawString(this.font, Component.translatable("earlylogin.gui.server_user"), leftX, 150, 0xCCCCCC);
        graphics.drawString(this.font, Component.translatable("earlylogin.gui.rule_tester"), leftX, 182, 0xCCCCCC);

        if (!this.testResultText.getString().isEmpty()) {
            graphics.drawString(this.font, this.testResultText, leftX, 214, this.testResultColor);
        }
        if (!this.errorText.getString().isEmpty()) {
            graphics.drawCenteredString(this.font, this.errorText, centerX, this.height - 42, 0xFF5555);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
