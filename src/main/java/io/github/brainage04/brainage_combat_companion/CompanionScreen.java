package io.github.brainage04.brainage_combat_companion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
    // Status line yellow, both notes grey.
    private static final Style STATUS_STYLE = Style.EMPTY.withColor(0xFFFF55);
    private static final Style NOTE_STYLE = Style.EMPTY.withColor(0xBBBBBB);
    private static final int HEADER_HEIGHT = 70;
    private static final int FOOTER_HEIGHT = HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;

    private final Screen parent;
    private final HeaderAndFooterLayout layout =
            new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private OptionList list;

    public CompanionScreen(final Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        final LinearLayout header = new LinearLayout(0, 0, LinearLayout.Orientation.VERTICAL);
        header.spacing(2);
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(TITLE, this.font));
        header.addChild(new StringWidget(statusLabel().copy().withStyle(STATUS_STYLE), this.font));
        header.addChild(new StringWidget(OTHER_SERVERS.copy().withStyle(NOTE_STYLE), this.font));
        header.addChild(new StringWidget(INPUT_NOTE.copy().withStyle(NOTE_STYLE), this.font));
        this.layout.addToHeader(header);

        this.list =
                new OptionList(
                        this.minecraft,
                        this.width,
                        this.layout.getContentHeight(),
                        this.layout.getHeaderHeight());
        this.addRows();
        this.layout.addToContents(this.list);

        this.layout.addToFooter(
                Button.builder(DONE, button -> this.onClose()).width(Button.BIG_WIDTH).build());
        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
    }

    private void addRows() {
        this.list.addRow(
                Button.builder(
                                styleLabel(),
                                button -> {
                                    CombatCompanion.CONFIG.toggleStyle();
                                    button.setMessage(styleLabel());
                                })
                        .build());
        for (EnumCosmetic feature : EnumCosmetic.values()) {
            this.list.addRow(
                    Button.builder(
                                    label(feature),
                                    button -> {
                                        CombatCompanion.CONFIG.toggle(feature);
                                        button.setMessage(label(feature));
                                    })
                            .build());
        }
        this.list.addRow(
                Button.builder(
                                downloadLabel(),
                                button -> {
                                    CombatCompanion.CONFIG.setDownloadLegacySounds(
                                            !CombatCompanion.CONFIG.downloadLegacySounds());
                                    button.setMessage(downloadLabel());
                                })
                        .build());
        this.list.addRow(
                Button.builder(
                                RESET,
                                button -> {
                                    CombatCompanion.CONFIG.reset();
                                    // rebuildWidgets() clears only the screen's widget lists, so
                                    // the layout keeps its frames.
                                    this.layout.removeChildren();
                                    this.rebuildWidgets();
                                })
                        .build());
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.list != null) {
            this.list.updateSize(this.width, this.layout);
        }
    }

    private static Component styleLabel() {
        return Component.literal(
                "Other-server cosmetic style: "
                        + (CombatCompanion.CONFIG.style17() ? "1.7" : "1.8"));
    }

    private static Component label(final EnumCosmetic feature) {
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
        final List<Component> text = new ArrayList<>();
        text.add(TITLE);
        text.add(styleLabel());
        for (EnumCosmetic feature : EnumCosmetic.values()) {
            text.add(label(feature));
        }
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
        this.minecraft.gui.setScreen(this.parent);
    }

    /**
     * One button per row, one width, one gap, the way vanilla's options list stacks its own rows.
     */
    private static final class OptionList extends ContainerObjectSelectionList<OptionList.Row> {
        // 4 px between rows, so the 13 rows read as one list rather than 13 separate buttons.
        private static final int ROW_HEIGHT = Button.DEFAULT_HEIGHT + 4;
        private static final int ROW_HORIZONTAL_MARGIN = 24;

        private OptionList(
                final Minecraft minecraft, final int width, final int height, final int y) {
            super(minecraft, width, height, y, ROW_HEIGHT);
            this.centerListVertically = false;
        }

        private void addRow(final Button button) {
            this.addEntry(new Row(button), ROW_HEIGHT);
        }

        @Override
        public int getRowWidth() {
            return Math.min(BUTTON_WIDTH, this.width - ROW_HORIZONTAL_MARGIN);
        }

        private static final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final Button button;

            private Row(final Button button) {
                this.button = button;
            }

            @Override
            public void setX(final int x) {
                super.setX(x);
                this.place();
            }

            @Override
            public void setY(final int y) {
                super.setY(y);
                this.place();
            }

            @Override
            public void setWidth(final int width) {
                super.setWidth(width);
                this.place();
            }

            @Override
            public void setHeight(final int height) {
                super.setHeight(height);
                this.place();
            }

            /**
             * The list repositions entries on every scroll and resize, so the button follows its
             * row.
             */
            private void place() {
                this.button.setWidth(this.getContentWidth());
                this.button.setPosition(
                        this.getContentXMiddle() - this.button.getWidth() / 2, this.getContentY());
            }

            @Override
            public void extractContent(
                    final GuiGraphicsExtractor graphics,
                    final int mouseX,
                    final int mouseY,
                    final boolean hovered,
                    final float a) {
                this.button.extractRenderState(graphics, mouseX, mouseY, a);
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return List.of(this.button);
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return List.of(this.button);
            }
        }
    }
}
