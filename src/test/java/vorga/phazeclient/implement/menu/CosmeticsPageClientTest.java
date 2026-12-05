package vorga.phazeclient.implement.menu;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.world.WorldCreator;
import net.minecraft.client.option.Perspective;
import net.minecraft.world.Difficulty;
import vorga.phazeclient.api.system.animation.Direction;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.features.modules.client.Settings;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import vorga.phazeclient.implement.menu.components.implement.other.CosmeticsViewComponent;

/** Screenshots and real-client interaction checks in an isolated game directory. */
public final class CosmeticsPageClientTest implements FabricClientGameTest {
    private static int checks;
    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            Path run = client.runDirectory.toPath().toAbsolutePath().normalize();
            check(System.getProperty("fabric.client.gametest") != null && run.getParent() != null
                    && run.getParent().getFileName().equals(Path.of("build")),
                    "cosmetics checks use an isolated build directory");
        });
        Saved saved = context.computeOnClient(client -> new Saved(Settings.getInstance().language.getSelected(),
                Settings.getInstance().menuTheme.getSelected(), MenuUiSettings.getInstance().getGuiScale(),
                client.getWindow().getWidth(), client.getWindow().getHeight(), client.options.getPerspective(),
                client.options.getEnableVsync().getValue(), client.options.getMaxFps().getValue(),
                CosmeticsState.getInstance().getSelectedWing(), CosmeticsState.getInstance().getSelectedHat(),
                CosmeticsState.getInstance().isWingEquipped(), CosmeticsState.getInstance().isHatEquipped()));
        try (var world = context.worldBuilder().adjustSettings(creator -> {
            creator.setWorldName("Phaze Cosmetics Page Test");
            creator.setGameMode(WorldCreator.Mode.CREATIVE);
            creator.setDifficulty(Difficulty.PEACEFUL);
        }).create()) {
            context.waitFor(client -> client.player != null && client.world != null);
            context.runOnClient(client -> {
                Settings.getInstance().language.setSelected(Lang.EN);
                Settings.getInstance().menuTheme.setSelected("Lunar Blue");
                MenuUiSettings.getInstance().setGuiScale(1.0F);
                check(CosmeticsState.getInstance().getCatalog().size() == 24,
                        "catalog contains the curated Blockbench cosmetics");
                check(CosmeticsState.getInstance().getCatalog().stream()
                                .allMatch(entry -> entry.file().getFileName().toString().endsWith(".bbmodel")),
                        "catalog contains only Blockbench models");
                MenuScreen.INSTANCE.openGui();
                MenuScreen.INSTANCE.animation.setDirectionAndFinish(Direction.FORWARDS);
                MenuScreen.INSTANCE.openCosmeticsView();
            });
            if ("red-dragon-fit".equals(System.getProperty("phaze.cosmetics.capture"))) {
                captureRedDragonFit(context);
                return;
            }
            context.waitTicks(40);
            if (!"before".equals(System.getProperty("phaze.cosmetics.capture"))) {
                context.runOnClient(client -> check(!(boolean) read(page(), "livePlayerPreview"),
                        "small fitting room uses the player snapshot cache"));
            }
            System.out.println("Cosmetics page screenshot: " + context.takeScreenshot("cosmetics-" + System.getProperty("phaze.cosmetics.capture", "redesign") + "-en"));
            if (!"before".equals(System.getProperty("phaze.cosmetics.capture"))) {
                exerciseInteractions(context);
                screenshot(context, "cosmetics-redesign-cached-preview");
                boolean live = context.computeOnClient(client -> (boolean) read(page(), "livePlayerPreview"));
                context.runOnClient(client -> write(page(), "livePlayerPreview", true));
                context.waitTicks(3);
                screenshot(context, "cosmetics-redesign-live-preview");
                context.runOnClient(client -> write(page(), "livePlayerPreview", live));
                context.runOnClient(client -> Settings.getInstance().language.setSelected(Lang.RU));
                context.waitTicks(5);
                screenshot(context, "cosmetics-redesign-ru-854");
                resize(context, 720, 480);
                context.runOnClient(client -> check((int) call(layout(), "columns") == 2,
                        "minimum window uses two readable catalog columns"));
                screenshot(context, "cosmetics-redesign-ru-minimum");
                resize(context, 1280, 720);
                screenshot(context, "cosmetics-redesign-ru-1280");
                resize(context, 1920, 1080);
                context.runOnClient(client -> {
                    Settings.getInstance().language.setSelected(Lang.EN);
                    MenuUiSettings.getInstance().setGuiScale(1.5F);
                });
                context.waitTicks(5);
                checkActionToggle(context);
                screenshot(context, "cosmetics-redesign-en-scale-1.5");
                context.runOnClient(client -> {
                    MenuUiSettings.getInstance().setGuiScale(0.9F);
                    Settings.getInstance().menuTheme.setSelected("Snow");
                });
                context.waitTicks(10);
                screenshot(context, "cosmetics-redesign-snow-scale-0.9");
                context.runOnClient(client -> {
                    Settings.getInstance().menuTheme.setSelected("Lunar Blue");
                    MenuUiSettings.getInstance().setGuiScale(1.0F);
                });
                var reload = context.computeOnClient(client -> client.reloadResources());
                context.waitFor(client -> reload.isDone() && client.getOverlay() == null);
                reload.join();
                context.waitTicks(10);
                context.runOnClient(client -> check(!(boolean) read(page(), "livePlayerPreview"),
                        "player cache recovers after resource reload"));
                screenshot(context, "cosmetics-redesign-after-reload");
                context.runOnClient(client -> {
                    MenuScreen.INSTANCE.closeCosmeticsView();
                    MenuScreen.INSTANCE.openCosmeticsView();
                });
                context.waitTicks(10);
                screenshot(context, "cosmetics-redesign-reopened");
                resize(context, saved.width(), saved.height());
                benchmarkOnPlayer(context);
            }
        } finally {
            resize(context, saved.width(), saved.height());
            context.runOnClient(client -> {
                MenuScreen.INSTANCE.closeCosmeticsView();
                Settings.getInstance().language.setSelected(saved.language());
                Settings.getInstance().menuTheme.setSelected(saved.theme());
                MenuUiSettings.getInstance().setGuiScale(saved.scale());
                client.options.setPerspective(saved.perspective());
                client.options.getEnableVsync().setValue(saved.vsync());
                client.options.getMaxFps().setValue(saved.maxFps());
                client.getInactivityFpsLimiter().setMaxFps(saved.maxFps());
                CosmeticsState cosmetics = CosmeticsState.getInstance();
                cosmetics.setEquipped(cosmetics.getSelectedWing(), false);
                cosmetics.setEquipped(cosmetics.getSelectedHat(), false);
                cosmetics.setSelected(saved.selectedWing());
                cosmetics.setSelectedHat(saved.selectedHat());
                cosmetics.setEquipped(saved.selectedWing(), saved.wingEquipped());
                cosmetics.setEquipped(saved.selectedHat(), saved.hatEquipped());
            });
        }
        System.out.println("Cosmetics page client checks passed: " + checks);
    }

    private static void resize(ClientGameTestContext context, int width, int height) {
        context.getInput().resizeWindow(width, height);
        context.waitFor(client -> client.getWindow().getWidth() == width && client.getWindow().getHeight() == height);
        context.waitTicks(5);
    }

    private static void screenshot(ClientGameTestContext context, String name) {
        context.runOnClient(client -> checkLayout());
        context.getInput().setCursorPos(0, 0);
        // Let eased hover colors settle after the preceding real mouse click;
        // screenshots compare the idle button color, not one transient frame.
        context.waitTicks(8);
        Path capture = context.takeScreenshot(name);
        System.out.println("Cosmetics page screenshot: " + capture);
        if (context.computeOnClient(client -> CosmeticsState.getInstance()
                .isEquipped((String) read(page(), "previewSelection")))) return;
        double[] point = cursor(context, () -> {
            Object action = rect("action");
            return new double[]{number(action, "x") + 8, number(action, "centerY")};
        });
        int expected = context.computeOnClient(client -> MenuStyle.CHIP_ACTIVE);
        try {
            var image = ImageIO.read(capture.toFile());
            int actual = image.getRGB((int) Math.round(point[0]), (int) Math.round(point[1]));
            int error = Math.max(Math.abs((actual & 255) - (expected & 255)),
                    Math.max(Math.abs(((actual >> 8) & 255) - ((expected >> 8) & 255)),
                            Math.abs(((actual >> 16) & 255) - ((expected >> 16) & 255))));
            check(error <= 12, "rendered action matches pointer coordinates at this window and GUI scale: "
                    + name + " (actual=" + Integer.toHexString(actual) + ", expected=" + Integer.toHexString(expected) + ")");
        } catch (java.io.IOException failure) {
            throw new AssertionError("Cannot inspect native screenshot " + capture, failure);
        }
    }

    private static void exerciseInteractions(ClientGameTestContext context) {
        clickCategory(context, 1, "WINGS");
        exerciseSelection(context, 1);
        boolean hidden = context.computeOnClient(client -> CosmeticsState.getInstance().isHideElytra());
        click(context, () -> center(rect("toggle")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isHideElytra() != hidden,
                "hide-elytra switch receives the pointer"));
        click(context, () -> center(rect("toggle")));
        drag(context, () -> sliderPoint(0.1), () -> sliderPoint(0.75));
        context.runOnClient(client -> check(Math.abs(CosmeticsState.getInstance().getWingMotion() - 12.0F) < 0.6F,
                "wing motion slider follows dragging and keeps half-degree steps"));
        float yaw = context.computeOnClient(client -> (float) read(page(), "previewYaw"));
        drag(context, () -> center(rect("playerViewport")), () -> {
            double[] point = center(rect("playerViewport"));
            point[0] += 16;
            return point;
        });
        context.runOnClient(client -> {
            check(Math.abs((float) read(page(), "previewYaw") - yaw) > 10, "dragging rotates the player");
            check(!(boolean) read(page(), "draggingPreview") && !(boolean) read(page(), "draggingMotion"),
                    "releasing the pointer ends both drags");
        });
        screenshot(context, "cosmetics-redesign-wings-rotated");
        clickCategory(context, 2, "HATS");
        exerciseSelection(context, 0);
        screenshot(context, "cosmetics-redesign-hats");
        double[] point = cursor(context, () -> center(rect("catalog")));
        context.getInput().setCursorPos(point[0], point[1]);
        context.getInput().scroll(0, -1);
        context.waitTicks(10);
        context.runOnClient(client -> check((double) read(page(), "catalogScroll") < 0,
                "wheel scroll reaches catalog items"));
        click(context, () -> visibleCardPoint(1));
        String preview = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        click(context, () -> {
            Object card = card(0);
            return new double[]{number(card, "centerX"), number(rect("catalog"), "y") - 4};
        });
        context.runOnClient(client -> check(preview.equals(read(page(), "previewSelection")),
                "clipped part of a card cannot receive clicks above the catalog"));
        screenshot(context, "cosmetics-redesign-scrolled");
        clickCategory(context, 3, "ACCESSORIES");
        exerciseSelection(context, 0);
        screenshot(context, "cosmetics-redesign-accessories");
        clickCategory(context, 0, "ALL");
        click(context, () -> visibleCardPoint(0));
    }

    private static String exerciseSelection(ClientGameTestContext context, int index) {
        List<?> items = context.computeOnClient(client -> (List<?>) call(page(), "allCatalogItems"));
        check(items.size() > index, "bundled category contains an available cosmetic");
        String id = (String) call(items.get(index), "id");
        List<String> before = context.computeOnClient(client -> equipment());
        click(context, () -> visibleCardPoint(index));
        context.runOnClient(client -> {
            check(id.equals(read(page(), "previewSelection")), "card click selects the cosmetic preview");
            check(before.equals(equipment()), "previewing a card preserves every equipped cosmetic");
        });
        boolean equipped = context.computeOnClient(client -> CosmeticsState.getInstance().isEquipped(id));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) != equipped,
                "action button equips or removes the previewed cosmetic"));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) == equipped,
                "action button reverses equipping or removal"));
        return id;
    }

    private static void checkActionToggle(ClientGameTestContext context) {
        String id = context.computeOnClient(client -> (String) read(page(), "previewSelection"));
        boolean equipped = context.computeOnClient(client -> CosmeticsState.getInstance().isEquipped(id));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) != equipped,
                "scaled action button receives clicks at its rendered position"));
        click(context, () -> center(rect("action")));
        context.runOnClient(client -> check(CosmeticsState.getInstance().isEquipped(id) == equipped,
                "scaled action button restores the original equipment state"));
    }

    /** Exercises every model on the actual local player and samples its FPS/CPU cost. */
    private static void benchmarkOnPlayer(ClientGameTestContext context) {
        boolean profile = Boolean.getBoolean("phaze.cosmetics.performance");
        List<CosmeticsState.CosmeticEntry> catalog = context.computeOnClient(client ->
                List.copyOf(CosmeticsState.getInstance().getCatalog()));
        context.runOnClient(client -> {
            MenuScreen.INSTANCE.closeCosmeticsView();
            client.setScreen(null);
            client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            client.player.setYaw(0.0F);
            client.player.setHeadYaw(0.0F);
            client.player.setBodyYaw(0.0F);
            // Uncap the run-loop for this benchmark instead of flattening the
            // per-model differences at a fixed refresh rate. Restore both
            // options in runTest's finally block after all per-model samples.
            client.options.getEnableVsync().setValue(false);
            client.options.getMaxFps().setValue(260);
            client.getInactivityFpsLimiter().setMaxFps(10_000);
            CosmeticsState state = CosmeticsState.getInstance();
            state.setEquipped(state.getSelectedWing(), false);
            state.setEquipped(state.getSelectedHat(), false);
            CosmeticsRenderer.resetRenderCosts();
        });
        context.waitTicks(profile ? 80 : 5);
        int baselineFps = profile ? averageFps(context) : 0;
        if (profile) System.out.println("Cosmetics world FPS baseline (no cosmetic): " + baselineFps);

        for (CosmeticsState.CosmeticEntry entry : catalog) {
            context.runOnClient(client -> {
                CosmeticsState state = CosmeticsState.getInstance();
                state.setEquipped(state.getSelectedWing(), false);
                state.setEquipped(state.getSelectedHat(), false);
                state.setSelected(entry.name());
                state.setEquipped(entry.name(), true);
            });
            if (!profile) {
                worldScreenshot(context, "cosmetics-world-" + entry.name());
                continue;
            }
            context.waitTicks(40); // Load/upload and settle before timing.
            context.runOnClient(client -> CosmeticsRenderer.resetRenderCosts());
            long sampleStarted = System.nanoTime();
            int averageFps = averageFps(context);
            long sampleNanos = Math.max(1L, System.nanoTime() - sampleStarted);
            WorldSample sample = context.computeOnClient(client -> {
                CosmeticsRenderer.RenderCost cost = CosmeticsRenderer.renderCostSnapshot().get(entry.name());
                return new WorldSample(averageFps, cost == null ? 0 : cost.calls(),
                        cost == null ? 0 : cost.totalNanos());
            });
            check(sample.renderCalls() > 0,
                    "equipped cosmetic is rendered on the real player: " + entry.name());
            double averageMicros = sample.totalRenderNanos() / (double) sample.renderCalls() / 1_000.0D;
            double cpuPercent = sample.totalRenderNanos() * 100.0D / sampleNanos;
            System.out.printf(java.util.Locale.ROOT,
                    "COSMETIC_PERF id=%s fps=%d delta=%+d render_us=%.2f cpu_percent=%.2f calls=%d%n",
                    entry.name(), sample.fps(), sample.fps() - baselineFps,
                    averageMicros, cpuPercent, sample.renderCalls());
            worldScreenshot(context, "cosmetics-world-" + entry.name());
        }
        context.runOnClient(client -> {
            CosmeticsState state = CosmeticsState.getInstance();
            state.setEquipped(state.getSelectedWing(), false);
            state.setEquipped(state.getSelectedHat(), false);
        });
    }

    private static int averageFps(ClientGameTestContext context) {
        int total = 0;
        for (int sample = 0; sample < 3; sample++) {
            // Keep vanilla's inactivity limiter out of its 30/10 FPS AFK modes.
            context.runOnClient(client -> client.getInactivityFpsLimiter().onInput());
            context.waitTicks(20);
            total += context.computeOnClient(client -> client.getCurrentFps());
        }
        return total / 3;
    }

    private static void worldScreenshot(ClientGameTestContext context, String name) {
        context.waitTicks(2);
        Path screenshot = context.takeScreenshot(name);
        System.out.println("Cosmetic rendered on player: " + screenshot);
    }

    /** Dedicated front/profile views: a rear-only capture cannot validate chest straps. */
    private static void captureRedDragonFit(ClientGameTestContext context) {
        resize(context, 1280, 720);
        context.runOnClient(client -> {
            CosmeticsState state = CosmeticsState.getInstance();
            var dragon = state.resolveEntry("red_dragon_wings");
            check(dragon != null && dragon.attachmentDepthAdjustment() < 0.0F,
                    "Red Dragon's harness is moved toward the front of the torso");
            check(state.getCatalog().stream().filter(entry -> !entry.name().equals("red_dragon_wings"))
                            .allMatch(entry -> entry.attachmentDepthAdjustment() == 0.0F),
                    "Red Dragon fitting leaves all other cosmetic attachment depths unchanged");
            state.setEquipped(state.getSelectedWing(), false);
            state.setEquipped(state.getSelectedHat(), false);
            state.setSelected(dragon.name());
            state.setEquipped(dragon.name(), true);
            write(page(), "previewSelection", dragon.name());
        });
        for (int yaw : new int[]{0, 45, 90, 180}) {
            context.runOnClient(client -> write(page(), "previewYaw", (float) yaw));
            context.waitTicks(10);
            screenshot(context, "red-dragon-fit-menu-" + yaw);
        }
        context.runOnClient(client -> {
            MenuScreen.INSTANCE.closeCosmeticsView();
            client.setScreen(null);
            client.player.setYaw(0.0F);
            client.player.setHeadYaw(0.0F);
            client.player.setBodyYaw(0.0F);
            client.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        context.waitTicks(20);
        worldScreenshot(context, "red-dragon-fit-world-front");
        context.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        context.waitTicks(5);
        worldScreenshot(context, "red-dragon-fit-world-back");
        System.out.println("Red Dragon fitting client checks passed: " + checks);
    }

    private static List<String> equipment() {
        CosmeticsState state = CosmeticsState.getInstance();
        return List.of(state.getSelectedWing(), state.getSelectedCape(), state.getSelectedHat(), state.getSelectedPet(),
                Boolean.toString(state.isWingEquipped()), Boolean.toString(state.isCapeEquipped()),
                Boolean.toString(state.isHatEquipped()), Boolean.toString(state.isPetEquipped()));
    }

    private static void clickCategory(ClientGameTestContext context, int index, String category) {
        click(context, () -> center(call(layout(), "categoryRect", new Class<?>[]{int.class}, index)));
        context.runOnClient(client -> {
            check(category.equals(read(page(), "category")), "horizontal category tab receives the pointer: " + category);
            check((double) read(page(), "catalogScroll") == 0 && (double) read(page(), "smoothedCatalogScroll") == 0,
                    "category change resets both catalog scroll positions");
            int expectedCount = switch (category) {
                case "ALL" -> 24;
                case "WINGS" -> 7;
                case "HATS" -> 13;
                case "ACCESSORIES" -> 4;
                default -> throw new AssertionError("Unexpected cosmetics category: " + category);
            };
            check(((List<?>) call(page(), "allCatalogItems")).size() == expectedCount,
                    "category shows the curated Blockbench models: " + category);
        });
    }

    private static void checkLayout() {
        Object panel = rect("previewPanel");
        Object stage = rect("playerViewport");
        Object action = rect("action");
        check(number(stage, "height") > 0, "player stage has usable height");
        check(number(stage, "bottom") <= number(action, "y"), "player stays above the action button");
        check(number(action, "bottom") < number(panel, "bottom"), "action fits inside the fitting room");
        for (String name : List.of("hideRow", "motionRow", "followRow")) {
            Object row = rect(name);
            if (number(row, "height") <= 0) continue;
            check(number(row, "y") >= number(stage, "bottom"), "settings stay below the player: " + name);
            check(number(row, "bottom") <= number(action, "y"), "settings stay above the action: " + name);
        }
    }

    private static Object layout() { return call(page(), "layout"); }
    private static Object rect(String name) { return call(layout(), name); }
    private static double number(Object owner, String accessor) { return ((Number) call(owner, accessor)).doubleValue(); }
    private static double[] center(Object rectangle) { return new double[]{number(rectangle, "centerX"), number(rectangle, "centerY")}; }
    private static Object card(int index) {
        return call(layout(), "cardRect", new Class<?>[]{int.class, double.class}, index, read(page(), "smoothedCatalogScroll"));
    }
    private static double[] visibleCardPoint(int index) {
        Object card = card(index);
        Object viewport = rect("catalog");
        return new double[]{number(card, "centerX"),
                (Math.max(number(card, "y"), number(viewport, "y"))
                        + Math.min(number(card, "bottom"), number(viewport, "bottom"))) / 2};
    }
    private static double[] sliderPoint(double progress) {
        Object slider = rect("slider");
        return new double[]{number(slider, "x") + number(slider, "width") * progress, number(slider, "centerY")};
    }

    private static CosmeticsViewComponent page() {
        try {
            Field field = MenuScreen.class.getDeclaredField("cosmeticsView");
            field.setAccessible(true);
            return (CosmeticsViewComponent) field.get(MenuScreen.INSTANCE);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect the active cosmetics page", failure);
        }
    }

    private static Object read(Object owner, String name) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect cosmetics " + name, failure);
        }
    }

    private static Object call(Object owner, String name) {
        return call(owner, name, new Class<?>[0]);
    }

    private static Object call(Object owner, String name, Class<?>[] parameters, Object... arguments) {
        try {
            Method method = owner.getClass().getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method.invoke(owner, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect cosmetics layout " + name, failure);
        }
    }

    private static void write(Object owner, String name, Object value) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(owner, value);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot exercise cosmetics " + name, failure);
        }
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static double[] cursor(ClientGameTestContext context, Supplier<double[]> logicalPoint) {
        return context.computeOnClient(client -> {
            double[] point = logicalPoint.get();
            MenuScreen menu = MenuScreen.INSTANCE;
            double centerX = menu.x + menu.width / 2.0;
            double centerY = menu.y + menu.height / 2.0;
            double physicalScale = menu.getOverlayRenderScale() * client.getWindow().getScaleFactor();
            double scale = MenuUiSettings.getInstance().getGuiScale();
            return new double[]{(centerX + (point[0] - centerX) * scale) * physicalScale,
                    (centerY + (point[1] - centerY) * scale) * physicalScale};
        });
    }

    private static void click(ClientGameTestContext context, Supplier<double[]> point) {
        double[] position = cursor(context, point);
        context.getInput().setCursorPos(position[0], position[1]);
        context.getInput().pressMouse(0);
        context.getInput().releaseMouse(0);
        context.waitTicks(2);
    }

    private static void drag(ClientGameTestContext context, Supplier<double[]> from, Supplier<double[]> to) {
        double[] start = cursor(context, from);
        double[] end = cursor(context, to);
        context.getInput().setCursorPos(start[0], start[1]);
        context.getInput().holdMouse(0);
        context.getInput().setCursorPos(end[0], end[1]);
        context.waitTicks(2);
        context.getInput().releaseMouse(0);
    }

    private record WorldSample(int fps, long renderCalls, long totalRenderNanos) { }
    private record Saved(String language, String theme, float scale, int width, int height,
                         Perspective perspective, boolean vsync, int maxFps,
                         String selectedWing, String selectedHat,
                         boolean wingEquipped, boolean hatEquipped) { }
}
