package io.github.brainage04.brainage_combat_companion;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;

/**
 * Pins the settings screen's column: one width, one left edge, one gap, and every button reachable at two GUI
 * scales. When {@value #DIRECTORY_ENV} names a directory, it also writes the geometry and a screenshot there, so a
 * guide-line overlay can be drawn from the layout the game computed.
 */
@SuppressWarnings("UnstableApiUsage")
public final class GridlinesClientGameTest implements FabricClientGameTest {
    public static final String DIRECTORY_ENV = "COMPANION_GRIDLINES_DIR";

    private static final int CONTROL_GAP = 4;

    @Override
    public void runTest(ClientGameTestContext context) {
        String directory = System.getenv(DIRECTORY_ENV);
        String name = directory == null ? "" : directory.strip();
        Path output = name.isEmpty() ? null : Path.of(name);
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Brainage Combat Companion gridlines GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    int originalScale = context.computeOnClient(
                            client -> client.options.guiScale().get());
                    int[] originalWindow = context.computeOnClient(
                            client -> new int[] {client.getWindow().getWidth(), client.getWindow().getHeight()});
                    // The Reset step expects its cosmetic row to start OFF.
                    context.runOnClient(client -> CombatCompanion.CONFIG.reset());
                    // Window.calculateScale (Window.java:616) caps the scale where the GUI stays at least 320x240,
                    // so scale 4 needs a 1280x960 window.
                    for (int[] pass : new int[][] {{2, 854, 480}, {4, 1280, 960}}) {
                        int scale = pass[0];
                        context.getInput().resizeWindow(pass[1], pass[2]);
                        setGuiScale(context, scale);
                        int actual = context.computeOnClient(client -> client.getWindow().getGuiScale());
                        if (actual != scale) {
                            throw new AssertionError("Asked for GUI scale " + scale + " in a " + pass[1] + "x"
                                    + pass[2] + " window, got " + actual);
                        }
                        context.runOnClient(client -> client.gui.setScreen(new CompanionScreen(null)));
                        context.waitForScreen(CompanionScreen.class);
                        context.waitTicks(10);
                        if (output != null && scale == 2) {
                            capture(context, output);
                        }
                        assertHeaderKeepsItsColours(context);
                        assertButtonsShareOneColumn(context);
                        assertRowsFollowANarrowerScreen(context);
                        assertTheListOverflows(context);
                        assertTabReachesTheLastButton(context);
                        // Reset rebuilds the screen, so it runs after the steps that hold a widget reference.
                        assertResetRebuildsOneScreen(context);
                    }
                    context.getInput().resizeWindow(originalWindow[0], originalWindow[1]);
                    setGuiScale(context, originalScale);
                });
    }

    private static void setGuiScale(ClientGameTestContext context, int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
        });
        context.waitTicks(5);
    }

    private static void capture(ClientGameTestContext context, Path output) {
        try {
            Files.createDirectories(output);
            Files.writeString(
                    output.resolve("geometry.json"), geometry(context), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new AssertionError("Could not write the gridlines geometry", exception);
        }
        context.takeScreenshot(
                TestScreenshotOptions.of("companion-settings-screen")
                        .disableCounterPrefix()
                        .withDestinationDir(output));
    }

    /** A narrower screen narrows the rows with it, so no row is clipped by the list. */
    private static void assertRowsFollowANarrowerScreen(ClientGameTestContext context) {
        int[] original = context.computeOnClient(
                client -> new int[] {client.getWindow().getWidth(), client.getWindow().getHeight()});
        context.getInput().resizeWindow(320, 240);
        context.waitTicks(5);
        context.runOnClient(
                client -> {
                    // The list spans the whole screen, so its bounds cannot catch a row wider than its own row.
                    ContainerObjectSelectionList<?> list =
                            (ContainerObjectSelectionList<?>) container(client.gui.screen());
                    int rowWidth = list.getRowWidth();
                    // The narrow case only proves anything if the row really narrowed.
                    if (rowWidth >= 360) {
                        throw new AssertionError("The row is " + rowWidth + " px wide at a "
                                + client.gui.screen().width + "-unit GUI, so it did not narrow");
                    }
                    for (Button row : listButtons(client.gui.screen())) {
                        if (row.getWidth() > rowWidth) {
                            throw new AssertionError("'" + row.getMessage().getString() + "' is "
                                    + row.getWidth() + " px wide in a " + rowWidth + " px row");
                        }
                    }
                });
        context.getInput().resizeWindow(original[0], original[1]);
        context.waitTicks(5);
    }

    /**
     * A click on a cosmetic row turns it ON, and Reset turns it back OFF while rebuilding the screen without
     * duplicating it: one header, one list, one Done.
     */
    private static void assertResetRebuildsOneScreen(ClientGameTestContext context) {
        Cosmetic feature = Cosmetic.values()[0];
        String off = feature.label + ": OFF";
        String on = feature.label + ": ON";
        clickRow(context, off);
        context.runOnClient(
                client -> {
                    if (!CombatCompanion.CONFIG.enabled(feature) || !hasRow(client.gui.screen(), on)) {
                        throw new AssertionError("Clicking '" + off + "' did not turn it ON");
                    }
                });
        clickRow(context, "Reset other-server cosmetics to OFF");
        context.waitTicks(5);
        context.runOnClient(
                client -> {
                    int headers = 0;
                    int lists = 0;
                    int dones = 0;
                    for (var listener : client.gui.screen().children()) {
                        if (listener instanceof StringWidget) {
                            headers++;
                        } else if (listener instanceof ContainerObjectSelectionList<?>) {
                            lists++;
                        } else if (listener instanceof Button button
                                && button.getMessage().getString().equals("Done")) {
                            dones++;
                        }
                    }
                    if (headers != 4 || lists != 1 || dones != 1) {
                        throw new AssertionError("After Reset the screen has " + headers + " header lines, "
                                + lists + " lists and " + dones + " Done buttons");
                    }
                    List<Button> rows = listButtons(client.gui.screen());
                    if (rows.size() != 12) {
                        throw new AssertionError("After Reset the list has " + rows.size()
                                + " rows, expected 12");
                    }
                    if (CombatCompanion.CONFIG.enabled(feature) || !hasRow(client.gui.screen(), off)) {
                        throw new AssertionError("After Reset '" + feature.label + "' is still ON");
                    }
                });
    }

    private static boolean hasRow(ContainerEventHandler screen, String label) {
        return listButtons(screen).stream().anyMatch(row -> row.getMessage().getString().equals(label));
    }

    /** Scrolls the list row with this label into view and left-clicks it, through the input path a player uses. */
    private static void clickRow(ClientGameTestContext context, String label) {
        double[] centre = context.computeOnClient(
                client -> {
                    ContainerObjectSelectionList<?> list =
                            (ContainerObjectSelectionList<?>) container(client.gui.screen());
                    Button row = listButtons(client.gui.screen()).stream()
                            .filter(button -> button.getMessage().getString().equals(label))
                            .findFirst()
                            .orElseThrow(() -> new AssertionError("No row reads '" + label + "'"));
                    list.setScrollAmount(list.scrollAmount() + row.getY() - list.getY());
                    if (row.getY() < list.getY() || row.getBottom() > list.getBottom()) {
                        throw new AssertionError("'" + label + "' cannot be scrolled into view");
                    }
                    // TestInput.setCursorPos takes window pixels, and MouseHandler scales them to GUI units.
                    var window = client.getWindow();
                    double scale = (double) window.getScreenWidth() / window.getGuiScaledWidth();
                    return new double[] {
                        (row.getX() + row.getWidth() / 2.0) * scale, (row.getY() + row.getHeight() / 2.0) * scale
                    };
                });
        context.getInput().setCursorPos(centre[0], centre[1]);
        // 26.3 numbers the left button 1 (InputConstants.java:145), and pressMouse presses and releases it.
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    /** The header lines keep the colours the screen drew them in: status yellow, both notes grey. */
    private static void assertHeaderKeepsItsColours(ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    List<AbstractWidget> header = new ArrayList<>();
                    for (var listener : client.gui.screen().children()) {
                        if (listener instanceof StringWidget widget) {
                            header.add(widget);
                        }
                    }
                    if (header.size() != 4) {
                        throw new AssertionError("Expected 4 header lines, found " + header.size());
                    }
                    assertColour(header.get(1), 0xFFFF55);
                    assertColour(header.get(2), 0xBBBBBB);
                    assertColour(header.get(3), 0xBBBBBB);
                });
    }

    private static void assertColour(AbstractWidget widget, int expected) {
        String text = widget.getMessage().getString();
        var style = widget.getMessage().getStyle();
        if (style.getColor() == null || style.getColor().getValue() != expected) {
            throw new AssertionError("'" + text + "' is drawn in "
                    + (style.getColor() == null ? "the default colour" : style.getColor().formatValue())
                    + ", expected " + String.format("#%06X", expected));
        }
    }

    private static void assertButtonsShareOneColumn(ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    List<Button> buttons = listButtons(client.gui.screen());
                    if (buttons.isEmpty()) {
                        throw new AssertionError("The settings screen placed no list rows");
                    }
                    Button first = buttons.getFirst();
                    for (Button button : buttons) {
                        if (button.getX() != first.getX()) {
                            throw new AssertionError("'" + button.getMessage().getString() + "' starts at "
                                    + button.getX() + " px, the first button at " + first.getX());
                        }
                        if (button.getWidth() != first.getWidth()) {
                            throw new AssertionError("'" + button.getMessage().getString() + "' is "
                                    + button.getWidth() + " px wide, the first button " + first.getWidth());
                        }
                    }
                    for (int index = 1; index < buttons.size(); index++) {
                        Button previous = buttons.get(index - 1);
                        Button current = buttons.get(index);
                        int gap = current.getY() - (previous.getY() + previous.getHeight());
                        if (gap != CONTROL_GAP) {
                            throw new AssertionError("Gap before '" + current.getMessage().getString() + "' is "
                                    + gap + " px, expected " + CONTROL_GAP);
                        }
                    }
                    // The list fills the band between the header and the footer, edge to edge.
                    AbstractWidget container = container(client.gui.screen());
                    int screenWidth = client.gui.screen().width;
                    if (container.getX() != 0 || container.getWidth() != screenWidth) {
                        throw new AssertionError("The list spans " + container.getX() + " to "
                                + container.getRight() + " px, the screen is " + screenWidth + " wide");
                    }
                    int headerBottom = 0;
                    for (var listener : client.gui.screen().children()) {
                        if (listener instanceof StringWidget line) {
                            headerBottom = Math.max(headerBottom, line.getBottom());
                        }
                    }
                    if (container.getY() < headerBottom) {
                        throw new AssertionError("The list starts at " + container.getY()
                                + " px, over the header that ends at " + headerBottom);
                    }
                    int footerTop =
                            client.gui.screen().height - HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;
                    if (container.getBottom() != footerTop) {
                        throw new AssertionError("The list ends at " + container.getBottom()
                                + " px, the footer starts at " + footerTop);
                    }
                    Button done = doneButton(client.gui.screen());
                    int doneBottom = done.getY() + done.getHeight();
                    if (done.getY() < container.getY() + container.getHeight()) {
                        throw new AssertionError("Done starts at " + done.getY()
                                + " px, inside the scrolling list that ends at "
                                + (container.getY() + container.getHeight()));
                    }
                    if (doneBottom > client.gui.screen().height) {
                        throw new AssertionError("Done ends at " + doneBottom + " px, past the "
                                + client.gui.screen().height + " px screen");
                    }
                });
    }

    /** The last button starts below the container, so the scroll step below proves something. */
    private static void assertTheListOverflows(ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    AbstractWidget container = container(client.gui.screen());
                    Button last = listButtons(client.gui.screen()).getLast();
                    int lastBottom = last.getY() + last.getHeight();
                    int containerBottom = container.getY() + container.getHeight();
                    if (lastBottom <= containerBottom) {
                        throw new AssertionError("The last button already fits; the scroll step proves nothing");
                    }
                    if (last.getY() < container.getY()) {
                        throw new AssertionError("The last button starts above the container");
                    }
                });
    }

    /** Tab from the first button reaches the last, and the container scrolls to keep it visible. */
    private static void assertTabReachesTheLastButton(ClientGameTestContext context) {
        context.runOnClient(client -> listButtons(client.gui.screen()).getFirst().setFocused(true));
        context.waitTicks(2);
        int count = context.computeOnClient(client -> listButtons(client.gui.screen()).size());
        for (int step = 1; step < count; step++) {
            context.getInput().pressKey(InputConstants.KEY_TAB);
            context.waitTicks(1);
        }
        context.runOnClient(
                client -> {
                    Button last = listButtons(client.gui.screen()).getLast();
                    if (!last.isFocused()) {
                        throw new AssertionError("Tab did not reach the last button");
                    }
                    AbstractWidget container = container(client.gui.screen());
                    int lastBottom = last.getY() + last.getHeight();
                    int containerBottom = container.getY() + container.getHeight();
                    if (lastBottom > containerBottom) {
                        throw new AssertionError("Tab reached the last button but did not scroll it into view");
                    }
                });
    }

    /** The scrolling list, which is the only container the screen adds besides the header and footer frames. */
    private static AbstractWidget container(ContainerEventHandler screen) {
        for (var listener : screen.children()) {
            if (listener instanceof ContainerObjectSelectionList<?> list) {
                return list;
            }
        }
        throw new AssertionError("The settings screen has no scrolling list");
    }

    /** The list's rows, in display order. Done is in the footer, so it is not one of them. */
    private static List<Button> listButtons(ContainerEventHandler screen) {
        List<AbstractWidget> widgets = new ArrayList<>();
        collectList((ContainerObjectSelectionList<?>) container(screen), widgets);
        return widgets.stream().filter(Button.class::isInstance).map(Button.class::cast).toList();
    }

    /** A list's children are its entries, and each entry holds the widgets it draws. */
    private static void collectList(ContainerObjectSelectionList<?> list, List<AbstractWidget> out) {
        for (var entry : list.children()) {
            for (var listener : entry.children()) {
                if (listener instanceof AbstractWidget widget) {
                    out.add(widget);
                }
            }
        }
    }

    private static Button doneButton(ContainerEventHandler screen) {
        for (var listener : screen.children()) {
            if (listener instanceof Button button && button.getMessage().getString().equals("Done")) {
                return button;
            }
        }
        throw new AssertionError("The settings screen has no Done button in its footer");
    }

    private static void collect(ContainerEventHandler parent, List<AbstractWidget> out) {
        for (var listener : parent.children()) {
            if (listener instanceof AbstractWidget widget) {
                out.add(widget);
                if (widget instanceof ContainerEventHandler nested) {
                    collect(nested, out);
                }
            }
        }
    }

    private static String geometry(ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    JsonObject root = new JsonObject();
                    root.addProperty("guiWidth", client.gui.screen().width);
                    root.addProperty("guiHeight", client.gui.screen().height);
                    root.addProperty("guiScale", client.getWindow().getGuiScale());
                    root.addProperty("windowWidth", client.getWindow().getWidth());
                    root.addProperty("windowHeight", client.getWindow().getHeight());
                    List<AbstractWidget> widgets = new ArrayList<>();
                    collect(client.gui.screen(), widgets);
                    collectList((ContainerObjectSelectionList<?>) container(client.gui.screen()), widgets);
                    JsonArray array = new JsonArray();
                    for (AbstractWidget widget : widgets) {
                        JsonObject entry = new JsonObject();
                        entry.addProperty("type", widget.getClass().getSimpleName());
                        entry.addProperty("x", widget.getX());
                        entry.addProperty("y", widget.getY());
                        entry.addProperty("width", widget.getWidth());
                        entry.addProperty("height", widget.getHeight());
                        entry.addProperty("message", widget.getMessage().getString());
                        array.add(entry);
                    }
                    root.add("widgets", array);
                    return new GsonBuilder().setPrettyPrinting().create().toJson(root);
                });
    }
}
