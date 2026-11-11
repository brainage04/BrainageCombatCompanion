package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CompanionScreen extends Screen {
    private static final Component TITLE = Component.literal("Brainage Combat Companion");
    private static final Component RESET = Component.literal("Reset other-server cosmetics to OFF");
    private static final Component DONE = Component.literal("Done");
    private static final Component OTHER_SERVERS =
            Component.literal("Other servers: cosmetics only, all OFF by default");
    private static final Component INPUT_NOTE =
            Component.literal("These switches never change input, reach or hit timing");

    private final Screen parent;

    public CompanionScreen(Screen parent) {
        super(TITLE);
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
                                RESET,
                                button -> {
                                    CombatCompanion.CONFIG.reset();
                                    rebuildWidgets();
                                })
                        .bounds(x, y, width, buttonHeight)
                        .build());
        addRenderableWidget(
                Button.builder(DONE, button -> onClose())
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

    private static Component statusLabel() {
        return CombatCompanion.POLICY.agreed()
                ? Component.literal("BM " + CombatCompanion.POLICY.mode() + " (server controlled)")
                : Component.literal("Vanilla / cosmetic-only");
    }

    /**
     * Every component this screen renders, in display order. The translation coverage test walks
     * this list, so text added to the screen belongs here too.
     */
    static List<Component> renderedText() {
        List<Component> text = new ArrayList<>();
        text.add(TITLE);
        text.add(styleLabel());
        for (Cosmetic feature : Cosmetic.values()) text.add(label(feature));
        text.add(downloadLabel());
        text.add(RESET);
        text.add(DONE);
        text.add(statusLabel());
        text.add(OTHER_SERVERS);
        text.add(INPUT_NOTE);
        return text;
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        graphics.centeredText(font, statusLabel(), width / 2, 28, 0xFFFFFF55);
        graphics.centeredText(font, OTHER_SERVERS, width / 2, 43, 0xFFBBBBBB);
        graphics.centeredText(font, INPUT_NOTE, width / 2, 55, 0xFFBBBBBB);
    }

    @Override
    public void onClose() {
        CombatCompanion.CONFIG.save();
        minecraft.gui.setScreen(parent);
    }
}
