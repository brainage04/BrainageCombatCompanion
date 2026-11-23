package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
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

    private static final int BUTTON_WIDTH = 360;
    // Tighter than Button.DEFAULT_SPACING (8): 13 rows at 8 px would need 364 px of gaps alone.
    private static final int BUTTON_GAP = 4;
    private static final int CONTENT_TOP = 70;
    private static final int CONTENT_BOTTOM_MARGIN = 8;

    private final Screen parent;

    public CompanionScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        int width = Math.min(BUTTON_WIDTH, this.width - 24);
        LinearLayout column = LinearLayout.vertical().spacing(BUTTON_GAP);
        column.defaultCellSetting().alignHorizontallyCenter();

        column.addChild(Button.builder(styleLabel(), button -> {
                    CombatCompanion.CONFIG.toggleStyle();
                    button.setMessage(styleLabel());
                })
                .width(width)
                .build());
        for (Cosmetic feature : Cosmetic.values()) {
            column.addChild(Button.builder(label(feature), button -> {
                        CombatCompanion.CONFIG.toggle(feature);
                        button.setMessage(label(feature));
                    })
                    .width(width)
                    .build());
        }
        column.addChild(Button.builder(downloadLabel(), button -> {
                    CombatCompanion.CONFIG.setDownloadLegacySounds(
                            !CombatCompanion.CONFIG.downloadLegacySounds());
                    button.setMessage(downloadLabel());
                })
                .width(width)
                .build());
        column.addChild(Button.builder(RESET, button -> {
                    CombatCompanion.CONFIG.reset();
                    rebuildWidgets();
                })
                .width(width)
                .build());
        column.addChild(Button.builder(DONE, button -> onClose()).width(width).build());

        int contentHeight = this.height - CONTENT_TOP - CONTENT_BOTTOM_MARGIN;
        ScrollableLayout scroll = new ScrollableLayout(this.minecraft, column, contentHeight);
        scroll.arrangeElements();
        scroll.setPosition((this.width - scroll.getWidth()) / 2, CONTENT_TOP);
        scroll.visitWidgets(this::addRenderableWidget);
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
