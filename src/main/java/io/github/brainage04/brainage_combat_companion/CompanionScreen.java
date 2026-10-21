package io.github.brainage04.brainage_combat_companion;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CompanionScreen extends Screen {
    private final Screen parent;

    public CompanionScreen(Screen parent) {
        super(Component.literal("Brainage Combat Companion"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int width = Math.min(360, this.width - 24);
        int x = (this.width - width) / 2;
        int y = 70;
        Cosmetic[] features = Cosmetic.values();
        int rows = features.length + 4;
        int availableHeight = this.height - y - 8;
        int buttonHeight = Math.min(20, availableHeight / rows);
        int stride =
                buttonHeight + Math.min(4, (availableHeight - buttonHeight * rows) / (rows - 1));
        addRenderableWidget(
                Button.builder(
                                styleLabel(),
                                button -> {
                                    CombatCompanion.CONFIG.toggleStyle();
                                    button.setMessage(styleLabel());
                                })
                        .bounds(x, y, width, buttonHeight)
                        .build());
        y += stride;
        for (Cosmetic feature : features) {
            addRenderableWidget(
                    Button.builder(
                                    label(feature),
                                    button -> {
                                        CombatCompanion.CONFIG.toggle(feature);
                                        button.setMessage(label(feature));
                                    })
                            .bounds(x, y, width, buttonHeight)
                            .build());
            y += stride;
        }
        addRenderableWidget(
                Button.builder(
                                downloadLabel(),
                                button -> {
                                    CombatCompanion.CONFIG.setDownloadLegacySounds(
                                            !CombatCompanion.CONFIG.downloadLegacySounds());
                                    button.setMessage(downloadLabel());
                                })
                        .bounds(x, y, width, buttonHeight)
                        .build());
        y += stride;
        addRenderableWidget(
                Button.builder(
                                Component.literal("Reset other-server cosmetics to OFF"),
                                button -> {
                                    CombatCompanion.CONFIG.reset();
                                    rebuildWidgets();
                                })
                        .bounds(x, y, width, buttonHeight)
                        .build());
        addRenderableWidget(
                Button.builder(Component.literal("Done"), button -> onClose())
                        .bounds(x, y + stride, width, buttonHeight)
                        .build());
    }

    private static Component styleLabel() {
        return Component.literal(
                "Other-server cosmetic style: "
                        + (CombatCompanion.CONFIG.style17() ? "1.7" : "1.8"));
    }

    private static Component label(Cosmetic feature) {
        return Component.literal(
                feature.label + ": " + (CombatCompanion.CONFIG.enabled(feature) ? "ON" : "OFF"));
    }

    private static Component downloadLabel() {
        return Component.literal(
                "Legacy sound downloads (next start): "
                        + (CombatCompanion.CONFIG.downloadLegacySounds() ? "ON" : "OFF"));
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        String status =
                CombatCompanion.POLICY.agreed()
                        ? "BM " + CombatCompanion.POLICY.mode() + " (server controlled)"
                        : "Vanilla / cosmetic-only";
        graphics.centeredText(font, Component.literal(status), width / 2, 28, 0xFFFFFF55);
        graphics.centeredText(
                font,
                Component.literal("Other servers: cosmetics only, all OFF by default"),
                width / 2,
                43,
                0xFFBBBBBB);
        graphics.centeredText(
                font,
                Component.literal("These switches never change input, reach or hit timing"),
                width / 2,
                55,
                0xFFBBBBBB);
    }

    @Override
    public void onClose() {
        CombatCompanion.CONFIG.save();
        minecraft.gui.setScreen(parent);
    }
}
