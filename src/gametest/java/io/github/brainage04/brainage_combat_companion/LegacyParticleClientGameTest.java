package io.github.brainage04.brainage_combat_companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;

/** Records the actual particle factory and ticker with fixed post-construction states. */
@SuppressWarnings("UnstableApiUsage")
public final class LegacyParticleClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                CosmeticOnlyClientGameTest.localServerProperties(),
                "Legacy critical particle lifecycle",
                server ->
                        context.runOnClient(
                                client -> {
                                    final var output =
                                            client.gameDirectory
                                                    .toPath()
                                                    .resolve("legacy-particles.jsonl");
                                    int differences = 0;
                                    try (var trace =
                                            new PrintWriter(Files.newBufferedWriter(output))) {
                                        final BlockPos floor =
                                                client.player.blockPosition().below();
                                        for (int x = -2; x <= 2; x++) {
                                            for (int z = -2; z <= 2; z++) {
                                                client.level.setBlock(
                                                        floor.offset(x, 0, z),
                                                        Blocks.STONE.defaultBlockState(),
                                                        3);
                                            }
                                        }
                                        for (String mode : new String[] {"1.8", "1.7", "26.3"}) {
                                            CombatCompanion.POLICY.reset();
                                            CombatCompanion.CONFIG.reset();
                                            final boolean legacy = !mode.equals("26.3");
                                            if (legacy) {
                                                for (EnumCosmetic feature : EnumCosmetic.values()) {
                                                    CombatCompanion.CONFIG.toggle(feature);
                                                }
                                            }
                                            if (mode.equals("1.7")) {
                                                CombatCompanion.CONFIG.toggleStyle();
                                            }
                                            for (boolean enchanted : new boolean[] {false, true}) {
                                                for (boolean ground : new boolean[] {false, true}) {
                                                    double x = floor.getX() + 0.5;
                                                    final double bottom = floor.getY() + 1.0;
                                                    final double yOffset =
                                                            mode.equals("1.7") ? (double) 0.1F : 0;
                                                    double y =
                                                            bottom
                                                                    + yOffset
                                                                    + (ground ? 0.01 : 2.0);
                                                    double z = floor.getZ() + 0.5;
                                                    final Particle particle =
                                                            Objects.requireNonNull(
                                                                    client.particleEngine
                                                                            .createParticle(
                                                                                    enchanted
                                                                                            ? ParticleTypes
                                                                                                    .ENCHANTED_HIT
                                                                                            : ParticleTypes
                                                                                                    .CRIT,
                                                                                    x,
                                                                                    y,
                                                                                    z,
                                                                                    0,
                                                                                    0,
                                                                                    0));
                                                    final double initialGreenBlueRatio =
                                                            number(particle, "gCol")
                                                                    / number(particle, "bCol");
                                                    final double expectedGreenBlueRatio =
                                                            0.96
                                                                    / 0.9
                                                                    * (enchanted
                                                                            ? legacy ? 0.6 : 0.8
                                                                            : 1);
                                                    final boolean initialColorsMatch =
                                                            Math.abs(
                                                                            initialGreenBlueRatio
                                                                                    - expectedGreenBlueRatio)
                                                                    < 1.0E-6;
                                                    particle.setPos(x, y, z);
                                                    particle.setParticleSpeed(
                                                            0.04, ground ? -0.03 : 0.07, -0.03);
                                                    particle.setLifetime(6);
                                                    set(particle, "age", 0);
                                                    set(particle, "removed", false);
                                                    set(particle, "onGround", false);
                                                    set(particle, "rCol", 0.7F);
                                                    set(particle, "gCol", 0.7F);
                                                    set(particle, "bCol", 0.7F);
                                                    double dx = 0.04,
                                                            dy = ground ? -0.03 : 0.07,
                                                            dz = -0.03;
                                                    float green = 0.7F, blue = 0.7F;
                                                    for (int tick = 1; tick <= 7; tick++) {
                                                        if (legacy) {
                                                            x += dx;
                                                            final double wanted = y + dy;
                                                            final boolean landed =
                                                                    wanted < bottom + yOffset;
                                                            y = Math.max(bottom + yOffset, wanted);
                                                            z += dz;
                                                            green = (float) ((double) green * 0.96);
                                                            blue = (float) ((double) blue * 0.9);
                                                            if (landed) {
                                                                dy = 0;
                                                            }
                                                            dx *= (double) 0.7F;
                                                            dy *= (double) 0.7F;
                                                            dz *= (double) 0.7F;
                                                            dy -= (double) 0.02F;
                                                            if (landed) {
                                                                dx *= (double) 0.7F;
                                                                dz *= (double) 0.7F;
                                                            }
                                                        } else if (tick <= 6) {
                                                            dy -= 0.04 * 0.5F;
                                                            x += dx;
                                                            y += dy;
                                                            z += dz;
                                                            dx *= (double) 0.7F;
                                                            dy *= (double) 0.7F;
                                                            dz *= (double) 0.7F;
                                                        }
                                                        if (!legacy) {
                                                            green *= 0.96F;
                                                            blue *= 0.9F;
                                                        }
                                                        particle.tick();
                                                        final double[] expected = {
                                                            x,
                                                            y,
                                                            z,
                                                            dx,
                                                            dy,
                                                            dz,
                                                            green,
                                                            blue,
                                                            tick >= 7 ? 1 : 0
                                                        };
                                                        final double[] observed = {
                                                            number(particle, "x"),
                                                            number(particle, "y"),
                                                            number(particle, "z"),
                                                            number(particle, "xd"),
                                                            number(particle, "yd"),
                                                            number(particle, "zd"),
                                                            number(particle, "gCol"),
                                                            number(particle, "bCol"),
                                                            (boolean) get(particle, "removed")
                                                                    ? 1
                                                                    : 0
                                                        };
                                                        boolean matches =
                                                                tick != 1 || initialColorsMatch;
                                                        for (int index = 0;
                                                                index < expected.length;
                                                                index++) {
                                                            if (Math.abs(
                                                                            expected[index]
                                                                                    - observed[
                                                                                            index])
                                                                    > 1.0E-12) {
                                                                matches = false;
                                                            }
                                                        }
                                                        final JsonObject row = new JsonObject();
                                                        row.add(
                                                                "origin",
                                                                vector(
                                                                        new double[] {
                                                                            floor.getX() + 0.5,
                                                                            bottom,
                                                                            floor.getZ() + 0.5
                                                                        }));
                                                        row.addProperty("mode", mode);
                                                        row.addProperty(
                                                                "kind",
                                                                enchanted
                                                                        ? "enchanted-hit"
                                                                        : "crit");
                                                        row.addProperty("ground", ground);
                                                        row.addProperty("tick", tick);
                                                        row.addProperty("matches", matches);
                                                        row.addProperty(
                                                                "initialGreenBlueRatio",
                                                                initialGreenBlueRatio);
                                                        row.addProperty(
                                                                "expectedInitialGreenBlueRatio",
                                                                expectedGreenBlueRatio);
                                                        row.addProperty(
                                                                "initialColorsMatch",
                                                                initialColorsMatch);
                                                        row.add("expected", vector(expected));
                                                        row.add("observed", vector(observed));
                                                        trace.println(row);
                                                        if (!matches) {
                                                            differences++;
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } catch (IOException exception) {
                                        throw new UncheckedIOException(exception);
                                    } finally {
                                        CombatCompanion.CONFIG.reset();
                                        CombatCompanion.POLICY.reset();
                                    }
                                    if (differences != 0) {
                                        throw new AssertionError(
                                                "Historical critical particle lifecycle differs: "
                                                        + differences);
                                    }
                                }));
        RenderEvidence.prepareCapture(context);
        final int[] originalWindow =
                context.computeOnClient(
                        client ->
                                new int[] {
                                    client.getWindow().getWidth(), client.getWindow().getHeight()
                                });
        // Window.calculateScale (Window.java:616) caps the scale where the GUI stays at least
        // 320x240, so scale 3
        // needs a 1280x720 window.
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(2);
        for (int scale = 2; scale <= 3; scale++) {
            final int guiScale = scale;
            context.runOnClient(
                    client -> {
                        client.options.guiScale().set(guiScale);
                        client.resizeGui();
                        if (client.getWindow().getGuiScale() != guiScale) {
                            throw new AssertionError(
                                    "Asked for GUI scale "
                                            + guiScale
                                            + ", got "
                                            + client.getWindow().getGuiScale());
                        }
                        final var screen = new CompanionScreen(null);
                        client.gui.setScreen(screen);
                        final List<AbstractWidget> widgets = new ArrayList<>();
                        collectWidgets(screen, widgets);
                        int previousBottom = 70;
                        int checked = 0;
                        for (AbstractWidget widget : widgets) {
                            if (!(widget instanceof Button button)) {
                                continue;
                            }
                            // Done sits in the footer, below the list, so it is not part of the
                            // rows' order.
                            if (button.getMessage().getString().equals("Done")) {
                                continue;
                            }
                            checked++;
                            if (button.getY() < previousBottom
                                    || button.getX() < 0
                                    || button.getX() + button.getWidth() > screen.width
                                    || button.getHeight() < client.font.lineHeight + 2
                                    || client.font.width(button.getMessage())
                                            > button.getWidth() - 6) {
                                throw new AssertionError(
                                        "Companion setting does not fit "
                                                + screen.width
                                                + "x"
                                                + screen.height
                                                + ": "
                                                + button.getMessage().getString());
                            }
                            previousBottom = button.getY() + button.getHeight();
                        }
                        // 12 settings. A walk that reaches fewer has gone vacuous.
                        if (checked != 12) {
                            throw new AssertionError(
                                    "The fit guard checked "
                                            + checked
                                            + " setting rows, expected 12");
                        }
                        final Button done =
                                (Button)
                                        widgets.stream()
                                                .filter(
                                                        widget ->
                                                                widget instanceof Button button
                                                                        && button.getMessage()
                                                                                .getString()
                                                                                .equals("Done"))
                                                .findFirst()
                                                .orElseThrow(
                                                        () -> new AssertionError("No Done button"));
                        // The rows scroll, so the last one can sit past the list's bottom; Done is
                        // below the list.
                        final ContainerObjectSelectionList<?> list =
                                (ContainerObjectSelectionList<?>)
                                        screen.children().stream()
                                                .filter(
                                                        child ->
                                                                child
                                                                        instanceof
                                                                        ContainerObjectSelectionList<
                                                                                ?>)
                                                .findFirst()
                                                .orElseThrow(
                                                        () ->
                                                                new AssertionError(
                                                                        "No settings list"));
                        if (done.getY() < list.getY() + list.getHeight()) {
                            throw new AssertionError(
                                    "Done starts at "
                                            + done.getY()
                                            + " px, inside the list that ends at "
                                            + (list.getY() + list.getHeight()));
                        }
                        if (done.getY() + done.getHeight() > screen.height) {
                            throw new AssertionError(
                                    "Done does not fit " + screen.width + "x" + screen.height);
                        }
                        if (Math.abs(2 * done.getX() + done.getWidth() - screen.width) > 1) {
                            throw new AssertionError(
                                    "Done spans "
                                            + done.getX()
                                            + " to "
                                            + done.getRight()
                                            + " px, not centred on the "
                                            + screen.width
                                            + " px screen");
                        }
                    });
            context.waitTicks(2);
            RenderEvidence.shot(context, "legacy-particle-settings-scale-" + scale);
        }
        context.getInput().resizeWindow(originalWindow[0], originalWindow[1]);
        context.runOnClient(
                client -> {
                    client.gui.setScreen(null);
                    client.options.guiScale().set(2);
                    client.resizeGui();
                });
    }

    private static JsonArray vector(final double[] values) {
        final JsonArray result = new JsonArray();
        for (double value : values) {
            result.add(value);
        }
        return result;
    }

    private static double number(final Object instance, final String name) {
        return ((Number) get(instance, name)).doubleValue();
    }

    private static Object get(final Object instance, final String name) {
        try {
            return field(instance, name).get(instance);
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void set(final Object instance, final String name, final Object value) {
        try {
            field(instance, name).set(instance, value);
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
    }

    private static Field field(final Object instance, final String name) {
        for (Class<?> type = instance.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Field result = type.getDeclaredField(name);
                result.setAccessible(true);
                return result;
            } catch (NoSuchFieldException ignored) {
                // Particle state is declared across the real particle class hierarchy.
            }
        }
        throw new AssertionError("Particle field is absent: " + name);
    }

    /** Every widget on the screen, including the buttons inside the list's entries. */
    private static void collectWidgets(
            final ContainerEventHandler parent, final List<AbstractWidget> out) {
        for (var listener : parent.children()) {
            if (listener instanceof AbstractWidget widget) {
                out.add(widget);
                if (widget instanceof ContainerObjectSelectionList<?> list) {
                    for (var entry : list.children()) {
                        for (var child : entry.children()) {
                            if (child instanceof AbstractWidget nested) {
                                out.add(nested);
                            }
                        }
                    }
                } else if (widget instanceof ContainerEventHandler nested) {
                    collectWidgets(nested, out);
                }
            }
        }
    }
}
