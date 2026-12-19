package io.github.william730papa.earlylogin.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Visual server picker displaying the current server, saved servers from servers.dat,
 * and last direct-connect IP with their real server icons.
 */
public final class ServerPickerScreen extends Screen {

    private static final int PAGE_SIZE = 5;
    private static final int ROW_HEIGHT = 32;

    private final Screen parent;
    private final Consumer<ServerIconCache.ServerEntry> onPick;
    private final Runnable onManual;
    private List<ServerIconCache.ServerEntry> entries = List.of();
    private int page = 0;

    public ServerPickerScreen(
        Screen parent,
        Consumer<ServerIconCache.ServerEntry> onPick,
        Runnable onManual
    ) {
        super(Component.translatable("earlylogin.gui.picker.title"));
        this.parent = parent;
        this.onPick = onPick;
        this.onManual = onManual;
    }

    @Override
    protected void init() {
        this.entries = ServerIconCache.loadAvailableServers(this.minecraft);
        int centerX = this.width / 2;
        int rowW = Math.min(380, this.width - 36);
        int leftX = centerX - rowW / 2;
        int y = 42;

        int maxPage = Math.max(0, (this.entries.size() - 1) / PAGE_SIZE);
        this.page = Math.min(this.page, maxPage);
        int start = this.page * PAGE_SIZE;
        int end = Math.min(this.entries.size(), start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final ServerIconCache.ServerEntry entry = this.entries.get(i);
            this.addRenderableWidget(Button.builder(Component.empty(), b -> {
                    this.onPick.accept(entry);
                    if (this.minecraft != null && this.minecraft.screen == this) {
                        this.minecraft.setScreen(this.parent);
                    }
                })
                .bounds(leftX, y, rowW, ROW_HEIGHT - 4)
                .build());
            y += ROW_HEIGHT;
        }

        int navY = this.height - 54;
        if (this.onManual != null) {
            this.addRenderableWidget(Button.builder(Component.translatable("earlylogin.gui.picker.manual"), b -> this.onManual.run())
                .bounds(leftX, navY, 130, 20)
                .build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (this.page > 0) {
                    this.page--;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 76, navY, 24, 20)
            .build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (this.page < maxPage) {
                    this.page++;
                    this.rebuildWidgets();
                }
            })
            .bounds(leftX + rowW - 24, navY, 24, 20)
            .build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
            .bounds(centerX - 60, this.height - 28, 120, 20)
            .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int rowW = Math.min(380, this.width - 36);
        int leftX = centerX - rowW / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 14, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.picker.subtitle"), centerX, 26, 0xAAAAAA);

        if (this.entries.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("earlylogin.gui.picker.empty"), centerX, 92, 0xAAAAAA);
        } else {
            int start = this.page * PAGE_SIZE;
            int end = Math.min(this.entries.size(), start + PAGE_SIZE);
            int y = 42;
            for (int i = start; i < end; i++) {
                ServerIconCache.ServerEntry entry = this.entries.get(i);
                int iconSize = 20;
                graphics.blit(entry.icon(), leftX + 6, y + 4, 0, 0, iconSize, iconSize, iconSize, iconSize);

                String tag = switch (entry.source()) {
                    case CURRENT -> Component.translatable("earlylogin.gui.picker.current").getString();
                    case LAST_DIRECT -> Component.translatable("earlylogin.gui.picker.last_direct").getString();
                    case SAVED -> Component.translatable("earlylogin.gui.picker.saved").getString();
                };
                int tagColor = switch (entry.source()) {
                    case CURRENT -> 0x55FF55;
                    case LAST_DIRECT -> 0x55FFFF;
                    case SAVED -> 0xFFDD55;
                };

                String titleText = trimTo(entry.name(), 28);
                graphics.drawString(this.font, titleText, leftX + 32, y + 4, 0xFFFFFF);
                graphics.drawString(this.font, trimTo(entry.address(), 36), leftX + 32, y + 15, 0xBBBBBB);

                int tagW = this.font.width(tag);
                graphics.drawString(this.font, tag, leftX + rowW - tagW - 8, y + 10, tagColor);

                y += ROW_HEIGHT;
            }
        }

        int maxPage = Math.max(0, (this.entries.size() - 1) / PAGE_SIZE);
        graphics.drawCenteredString(this.font, (this.page + 1) + "/" + (maxPage + 1), leftX + rowW - 38, this.height - 48, 0xCCCCCC);
    }

    private static String trimTo(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
