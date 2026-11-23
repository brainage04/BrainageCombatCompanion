package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * The settings screen, laid out the way vanilla's {@code OptionsSubScreen} lays out its own: a
 * {@link HeaderAndFooterLayout} with the title and notes in the header, the settings in a scrolling
 * list, and Done fixed in the footer. Done therefore stays on screen however long the list grows.
 */
public final class CompanionScreen extends Screen {
    private static final Component TITLE = Component.literal("Brainage Combat Companion");
    private static final Component RESET = Component.literal("Reset other-server cosmetics to OFF");
    private static final Component DONE = Component.literal("Done");
    private static final Component OTHER_SERVERS =
            Component.literal("Other servers: cosmetics only, all OFF by default");
    private static final Component INPUT_NOTE =
            Component.literal("These switches never change input, reach or hit timing");

    private static final int BUTTON_WIDTH = 360;
    // Tighter than Button.DEFAULT_SPACING (8), so the 13 rows read as one list rather than 13 separate buttons.
    private static final int BUTTON_GAP = 4;
    // The colours the screen drew its header lines in before the layout moved to HeaderAndFooterLayout.
    private static final Style STATUS_STYLE = Style.EMPTY.withColor(0xFFFF55);
    private static final Style NOTE_STYLE = Style.EMPTY.withColor(0xBBBBBB);
    private static final int HEADER_HEIGHT = 70;
    private static final int FOOTER_HEIGHT = 33;

    private final Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private OptionList list;

    public CompanionScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        LinearLayout header = new LinearLayout(0, 0, LinearLayout.Orientation.VERTICAL);
        header.spacing(2);
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(TITLE, font));
        header.addChild(new StringWidget(statusLabel().copy().withStyle(STATUS_STYLE), font));
        header.addChild(new StringWidget(OTHER_SERVERS.copy().withStyle(NOTE_STYLE), font));
        header.addChild(new StringWidget(INPUT_NOTE.copy().withStyle(NOTE_STYLE), font));
        layout.addToHeader(header);

        list = new OptionList(minecraft, width, layout.getContentHeight(), layout.getHeaderHeight());
        addRows();
        layout.addToContents(list);

        layout.addToFooter(Button.builder(DONE, button -> onClose()).width(200).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    private void addRows() {
        int rowWidth = Math.min(BUTTON_WIDTH, width - 24);
        list.addRow(Button.builder(styleLabel(), button -> {
                    CombatCompanion.CONFIG.toggleStyle();
                    button.setMessage(styleLabel());
                })
                .width(rowWidth)
                .build());
        for (Cosmetic feature : Cosmetic.values()) {
            list.addRow(Button.builder(label(feature), button -> {
                        CombatCompanion.CONFIG.toggle(feature);
                        button.setMessage(label(feature));
                    })
                    .width(rowWidth)
                    .build());
        }
        list.addRow(Button.builder(downloadLabel(), button -> {
                    CombatCompanion.CONFIG.setDownloadLegacySounds(
                            !CombatCompanion.CONFIG.downloadLegacySounds());
                    button.setMessage(downloadLabel());
                })
                .width(rowWidth)
                .build());
        list.addRow(Button.builder(RESET, button -> {
                    CombatCompanion.CONFIG.reset();
                    rebuildWidgets();
                })
                .width(rowWidth)
                .build());
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        if (list != null) {
            list.updateSize(width, layout);
        }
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
    public void onClose() {
        CombatCompanion.CONFIG.save();
        minecraft.gui.setScreen(parent);
    }

    /** One button per row, one width, one gap, the way vanilla's options list stacks its own rows. */
    private static final class OptionList extends ContainerObjectSelectionList<OptionList.Row> {
        private static final int ROW_HEIGHT = 24;

        private OptionList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, ROW_HEIGHT);
            centerListVertically = false;
        }

        private void addRow(Button button) {
            addEntry(new Row(button), ROW_HEIGHT);
        }

        @Override
        public int getRowWidth() {
            return Math.min(BUTTON_WIDTH, width - 24);
        }

        private static final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final Button button;

            private Row(Button button) {
                this.button = button;
            }

            @Override
            public void setX(int x) {
                super.setX(x);
                place();
            }

            @Override
            public void setY(int y) {
                super.setY(y);
                place();
            }

            @Override
            public void setWidth(int width) {
                super.setWidth(width);
                place();
            }

            @Override
            public void setHeight(int height) {
                super.setHeight(height);
                place();
            }

            /** The list repositions entries on every scroll, so the button follows its row rather than the draw. */
            private void place() {
                button.setPosition(getContentXMiddle() - button.getWidth() / 2, getContentY());
            }

            @Override
            public void extractContent(
                    GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
                button.extractRenderState(graphics, mouseX, mouseY, a);
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return List.of(button);
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return List.of(button);
            }
        }
    }
}
