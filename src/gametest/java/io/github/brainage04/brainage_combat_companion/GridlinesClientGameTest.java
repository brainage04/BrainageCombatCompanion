package io.github.brainage04.brainage_combat_companion;

import com.google.gson.GsonBuilder;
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
import net.minecraft.client.gui.components.events.ContainerEventHandler;

/**
 * Checks that the settings screen's buttons sit on one column: one width, one left edge, one gap between
 * neighbours, and every container inside the screen. When {@value #DIRECTORY_ENV} names a directory, it also
 * writes the widget geometry and a screenshot there, so a guide-line overlay can be drawn from the layout the
 * game computed rather than from guessed pixels.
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
                    context.runOnClient(client -> client.gui.setScreen(new CompanionScreen(null)));
                    context.waitForScreen(CompanionScreen.class);
                    context.waitTicks(20);
                    if (output != null) {
                        try {
                            Files.createDirectories(output);
                            Files.writeString(
                                    output.resolve("geometry.json"),
                                    geometry(context),
                                    StandardCharsets.UTF_8);
                        } catch (IOException exception) {
                            throw new AssertionError("Could not write the gridlines geometry", exception);
                        }
                        context.takeScreenshot(
                                TestScreenshotOptions.of("companion-settings-screen")
                                        .disableCounterPrefix()
                                        .withSize(1280, 720)
                                        .withDestinationDir(output));
                    }
                    assertButtonsShareOneColumn(context);
                });
    }

    /**
     * The screen's own layout rules, read off the buttons the game placed: every button is the same width and
     * starts at the same x, neighbours are one gap apart, and every container ends inside the screen.
     */
    private static void assertButtonsShareOneColumn(ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    List<AbstractWidget> widgets = new ArrayList<>();
                    collect(client.gui.screen(), widgets);
                    List<Button> buttons = widgets.stream()
                            .filter(Button.class::isInstance)
                            .map(Button.class::cast)
                            .toList();
                    if (buttons.isEmpty()) {
                        throw new AssertionError("The settings screen placed no buttons");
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
                    for (AbstractWidget widget : widgets) {
                        if (widget instanceof Button) {
                            continue;
                        }
                        int bottom = widget.getY() + widget.getHeight();
                        if (bottom > client.gui.screen().height) {
                            throw new AssertionError("A container ends at " + bottom
                                    + " px, past the screen's " + client.gui.screen().height);
                        }
                    }
                });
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
