package io.github.william730papa.earlylogin.client.gui;

import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.MatchType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class RuleEditorScreen extends Screen {

    private final Screen parent;
    private final MatchRule initial;
    private final Consumer<MatchRule> onSave;

    private boolean enabled;
    private MatchType type;
    private EditBox labelBox;
    private EditBox patternBox;
    private Component validationText = Component.empty();
    private int validationColor = 0x55FF55;

    public RuleEditorScreen(Screen parent, MatchRule initial, Consumer<MatchRule> onSave) {
        super(Component.translatable("earlylogin.gui.rule_editor.title"));
        this.parent = parent;
        this.initial = initial != null ? initial : new MatchRule(true, MatchType.KEYWORD, "", "");
        this.onSave = onSave;
        this.enabled = this.initial.enabled();
        this.type = this.initial.type();
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int fieldW = Math.min(320, this.width - 40);
        int leftX = centerX - fieldW / 2;
        int y = 44;

        this.addRenderableWidget(
            CycleButton.onOffBuilder(this.enabled)
                .create(leftX, y, fieldW / 2 - 4, 20, Component.translatable("earlylogin.gui.enabled"),
                    (btn, val) -> {
                        this.enabled = val;
                        refreshValidation();
                    })
        );

        this.addRenderableWidget(
            CycleButton.<MatchType>builder(t -> Component.translatable(
                    t == MatchType.REGEX ? "earlylogin.gui.rule_type.regex" : "earlylogin.gui.rule_type.keyword"))
                .withValues(MatchType.KEYWORD, MatchType.REGEX)
                .withInitialValue(this.type)
                .create(leftX + fieldW / 2 + 4, y, fieldW / 2 - 4, 20,
                    Component.translatable("earlylogin.gui.rule_type"),
                    (btn, val) -> {
                        this.type = val;
                        refreshValidation();
                    })
        );

        y += 38;
        this.labelBox = new EditBox(this.font, leftX, y, fieldW, 20, Component.translatable("earlylogin.gui.rule_label"));
        this.labelBox.setMaxLength(120);
        this.labelBox.setValue(this.initial.label());
        this.addRenderableWidget(this.labelBox);

        y += 38;
        this.patternBox = new EditBox(this.font, leftX, y, fieldW, 20, Component.translatable("earlylogin.gui.rule_pattern"));
        this.patternBox.setMaxLength(512);
        this.patternBox.setValue(this.initial.pattern());
        this.patternBox.setResponder(s -> refreshValidation());
        this.addRenderableWidget(this.patternBox);

        int btnY = this.height - 32;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.apply"), b -> saveAndClose())
            .bounds(centerX - 104, btnY, 100, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX + 4, btnY, 100, 20)
            .build());

        refreshValidation();
    }

    private void refreshValidation() {
        String p = this.patternBox != null ? this.patternBox.getValue() : this.initial.pattern();
        String l = this.labelBox != null ? this.labelBox.getValue() : this.initial.label();
        MatchRule candidate = new MatchRule(this.enabled, this.type, p, l);
        String error = candidate.validate();
        if (error != null) {
            this.validationText = Component.literal(error);
            this.validationColor = 0xFF5555;
        } else if (this.type == MatchType.REGEX) {
            this.validationText = Component.translatable("earlylogin.gui.regex_valid");
            this.validationColor = 0x55FF55;
        } else {
            this.validationText = Component.empty();
        }
    }

    private void saveAndClose() {
        MatchRule candidate = new MatchRule(
            this.enabled,
            this.type,
            this.patternBox.getValue(),
            this.labelBox.getValue().trim()
        );
        String error = candidate.validate();
        if (error != null) {
            this.validationText = Component.literal(error);
            this.validationColor = 0xFF5555;
            return;
        }
        this.onSave.accept(candidate);
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int fieldW = Math.min(320, this.width - 40);
        int leftX = centerX - fieldW / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 16, 0xFFFFFF);
        graphics.drawString(this.font, Component.translatable("earlylogin.gui.rule_label"), leftX, 71, 0xCCCCCC);
        graphics.drawString(this.font, Component.translatable("earlylogin.gui.rule_pattern"), leftX, 109, 0xCCCCCC);
        if (!this.validationText.getString().isEmpty()) {
            graphics.drawString(this.font, this.validationText, leftX, 148, this.validationColor);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
