package io.github.william730papa.earlylogin.client.gui;

import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.MatchType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class RulesListScreen extends Screen {

    private static final int PAGE_SIZE = 6;

    private final Screen parent;
    private final List<MatchRule> rules;
    private final Consumer<List<MatchRule>> onDone;
    private int page = 0;

    public RulesListScreen(Screen parent, Component title, List<MatchRule> initial, Consumer<List<MatchRule>> onDone) {
        super(title);
        this.parent = parent;
        this.rules = new ArrayList<>(initial);
        this.onDone = onDone;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int rowW = Math.min(420, this.width - 32);
        int leftX = centerX - rowW / 2;
        int y = 40;

        int maxPage = Math.max(0, (this.rules.size() - 1) / PAGE_SIZE);
        this.page = Math.min(this.page, maxPage);
        int start = this.page * PAGE_SIZE;
        int end = Math.min(this.rules.size(), start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            MatchRule rule = this.rules.get(idx);
            String state = rule.enabled() ? "[ON] " : "[OFF] ";
            String kind = rule.type() == MatchType.REGEX ? "RX " : "KW ";
            String text = trimTo(state + kind + rule.displayLabel(), 42);

            this.addRenderableWidget(Button.builder(Component.literal(text), b -> openEditor(idx))
                .bounds(leftX, y, rowW - 104, 20)
                .build());
            this.addRenderableWidget(Button.builder(
                    Component.literal(rule.enabled() ? "ON" : "OFF"),
                    b -> {
                        MatchRule r = this.rules.get(idx);
                        this.rules.set(idx, new MatchRule(!r.enabled(), r.type(), r.pattern(), r.label()));
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 100, y, 48, 20)
                .build());
            this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.delete"),
                    b -> {
                        this.rules.remove(idx);
                        this.rebuildWidgets();
                    })
                .bounds(leftX + rowW - 48, y, 48, 20)
                .build());
            y += 24;
        }

        int navY = this.height - 58;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.add_rule"), b -> addRule())
            .bounds(leftX, navY, 100, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (this.page > 0) {
                    this.page--;
                    this.rebuildWidgets();
                }
            })
            .bounds(centerX + 30, navY, 24, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (this.page < maxPage) {
                    this.page++;
                    this.rebuildWidgets();
                }
            })
            .bounds(centerX + 100, navY, 24, 20)
            .build());

        int btnY = this.height - 30;
        this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.apply"), b -> {
                this.onDone.accept(List.copyOf(this.rules));
                onClose();
            })
            .bounds(centerX - 104, btnY, 100, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX + 4, btnY, 100, 20)
            .build());
    }

    private void addRule() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new RuleEditorScreen(this, null, rule -> {
                this.rules.add(rule);
                this.rebuildWidgets();
            }));
        }
    }

    private void openEditor(int idx) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new RuleEditorScreen(this, this.rules.get(idx), updated -> {
                this.rules.set(idx, updated);
                this.rebuildWidgets();
            }));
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
        graphics.drawCenteredString(this.font, this.title, centerX, 16, 0xFFFFFF);
        if (this.rules.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.custom_rules_empty"), centerX, 76, 0xAAAAAA);
        }
        int maxPage = Math.max(0, (this.rules.size() - 1) / PAGE_SIZE);
        graphics.drawCenteredString(this.font, (this.page + 1) + "/" + (maxPage + 1), centerX + 77, this.height - 52, 0xCCCCCC);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
