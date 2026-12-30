package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;


import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.screen.ChatScreen;


import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix3x2f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL33C;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.api.system.shape.batched.GuiBatch;
import vorga.phazeclient.api.system.shape.implement.Blur;
import vorga.phazeclient.api.system.shape.implement.BlurSamplerProbe;
import vorga.phazeclient.testsupport.ClientGpu;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class HudBlurClientTest implements FabricClientGameTest {
    private static final java.util.Map<Integer, Framebuffer> TARGETS = new java.util.HashMap<>();
    private static boolean diagnosedNativeComposite;
    private int checks;
    private int largestDifference;

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        try {
            context.runOnClient(client -> {
                try (Render2DState state = Render2DState.capture()) {
                    BlurSamplerProbe.verifyTextureFallback();
                    publicMenuBackdrop(client);
                    screenHints();
                    for (int[] size : new int[][]{{320, 180}, {321, 181}, {127, 73}}) testSize(size[0], size[1]);
                    roundedEdges(client);
                    capturedTextAndItems(client);
                    solidBatchOrdering(client);
                    deferredBlurComposite(client);
                    movingPanelComposition(client);
                    resolvedMenuBlur(client);
                    if (Boolean.getBoolean("phaze.hudBlur.benchmark")) benchmarkSubmissions();
                }
            });
        } catch (Exception failure) {
            throw new AssertionError("HUD blur GL regression", failure);
        }
        System.out.println("HUD blur GL checks passed: " + checks + "; max channel difference: " + largestDifference);
    }

    /** Small real-GPU kernel probe used after each of the 100 actual resource reloads. */
    public void runReloadProbe() {
        try (Render2DState state = Render2DState.capture()) { testSize(64, 64); }
        catch (Exception failure) { throw new AssertionError("Reloaded native blur failed", failure); }
    }

    private static HudBlurPlanner activePlanner(Object schedule) throws Exception {
        return (HudBlurPlanner) get(get(schedule, "active"), "planner");
    }

    private void screenHints() throws Exception {
        Blur blur = new Blur();
        Method observe = method("observeScreen", Object.class);
        Object schedule = field("schedule").get(blur);
        HudBlurPlanner world = activePlanner(schedule);
        world.beginFrame();
        world.remember(12, new HudBlurPlanner.Rect(1, 2, 30, 20));
        world.endFrame();
        List<HudBlurPlanner.Group> original = world.groups();
        set(blur, "hudInputValid", true);
        set(schedule, "prepared", true);
        observe.invoke(blur, new ChatScreen(""));
        HudBlurPlanner chat = activePlanner(schedule);
        check(chat != world && chat.groups() == original, "first chat borrows completed world geometry");
        check(!field("hudInputValid").getBoolean(blur) && !(boolean) get(schedule, "prepared"),
                "borrowed geometry cannot keep old pixels valid");
        chat.remember(24, new HudBlurPlanner.Rect(3, 4, 50, 25));
        chat.endFrame();
        var preview = chat.groups();
        observe.invoke(blur, (Object) null);
        check(activePlanner(schedule) == world && world.groups() == original, "chat preview never overwrites world layout");
        observe.invoke(blur, new ChatScreen(""));
        check(activePlanner(schedule) == chat && chat.groups() == preview && preview.getFirst().radius() == 24,
                "reopening chat selects its own current layout");
        observe.invoke(blur, new Object());
        check(world.groups().isEmpty() && chat.groups().isEmpty(), "unrelated screens invalidate both layouts");
        blur.cleanup();
    }

    private void testSize(int width, int height) throws Exception {
        Blur blur = new Blur();
        SimpleFramebuffer input = framebuffer(width, height);
        SimpleFramebuffer half = framebuffer(width / 2, height / 2);
        SimpleFramebuffer halfB = framebuffer(width / 2, height / 2);
        SimpleFramebuffer quarterA = framebuffer(width / 4, height / 4);
        SimpleFramebuffer quarterB = framebuffer(width / 4, height / 4);
        SimpleFramebuffer reference = framebuffer(width / 2, height / 2);
        SimpleFramebuffer result = framebuffer(width / 2, height / 2);
        SimpleFramebuffer halfReference = framebuffer(width / 2, height / 2);
        SimpleFramebuffer maskReference = framebuffer(width, height);
        SimpleFramebuffer maskResult = framebuffer(width, height);
        Object targets = field("targets").get(blur);
        Object hudPasses = field("hudPasses").get(blur);
        Object schedule = field("schedule").get(blur);
        Method captureLive = method(schedule, "captureLive", long.class, float.class, float.class,
                double.class, double.class, double.class);
        set(targets, "input", input); set(targets, "hudHalfInput", half); set(targets, "halfB", halfB);
        set(targets, "quarterA", quarterA); set(targets, "quarterB", quarterB);
        Class<?> rectType = Class.forName(Blur.class.getName() + "$BlurRegion");
        Constructor<?> rect = rectType.getDeclaredConstructor(int.class, int.class, int.class, int.class);
        rect.setAccessible(true);
        Method passes = method(hudPasses, "run", Framebuffer.class, Framebuffer.class, float.class, List.class);
        Method downsample = method("blitFramebuffer", Framebuffer.class, Framebuffer.class, int.class, rectType);
        Method pass = method("runDualKawasePass", Framebuffer.class, Framebuffer.class,
                float.class, boolean.class, rectType);
        Object whole = rect.newInstance(0, 0, width, height);
        List<HudBlurPlanner.Rect> wholeRegions = List.of(new HudBlurPlanner.Rect(0, 0, width, height));
        List<HudBlurPlanner.Rect> regions = List.of(new HudBlurPlanner.Rect(0, 0, 11, 9),
                new HudBlurPlanner.Rect(width - 13, height - 11, 13, 11),
                new HudBlurPlanner.Rect(width / 2, height / 2, 7, 5),
                new HudBlurPlanner.Rect(width / 2 + 3, height / 2 + 1, 12, 7));
        List<Object> requested = new ArrayList<>();
        for (HudBlurPlanner.Rect region : regions) requested.add(rect.newInstance(region.x(), region.y(), region.width(), region.height()));
        try {
            for (int revision = 1; revision <= 2; revision++) {
                pattern(input, revision);
                captureLive.invoke(schedule, revision * 30_000_000L, 0f, 0f, 0d, 0d, 0d);
                downsample.invoke(null, input, halfReference, GL11C.GL_LINEAR, null);
                for (float radius : new float[]{8.01F, 12.0F, 16.0F, 16.01F, 24.0F}) {
                    check(RenderSystem.setShader((net.minecraft.client.gl.ShaderProgramKey) get(hudPasses, "KEY")) != null, "Kawase shader loaded");
                    referenceKawase(blur, pass, halfReference, quarterA, quarterB, reference, radius, whole);
                    byte[] expected = read(reference);
                    poison(half); poison(quarterA); poison(quarterB); poison(result);
                    passes.invoke(hudPasses, input, result, radius, regions);
                    byte[] actual = read(result);
                    for (HudBlurPlanner.Rect region : regions) {
                        compare(expected, actual, result.textureWidth,
                                HudBlurPlanner.scale(region, width, height, result.textureWidth, result.textureHeight), 1,
                                 "grouped blur equals full-image kernel at radius " + radius);
                     }
                    Object[] cachedPlans = ((Object[]) get(hudPasses, "hudGpuPlans")).clone();
                    poison(result);
                    passes.invoke(hudPasses, input, result, radius, regions);
                    Object[] reusedPlans = (Object[]) get(hudPasses, "hudGpuPlans");
                    for (int i = 0; i < cachedPlans.length; i++)
                        check(cachedPlans[i] == reusedPlans[i], "warm blur reuses immutable native buffers");
                    byte[] warm = read(result);
                    for (HudBlurPlanner.Rect region : regions)
                        compare(actual, warm, result.textureWidth,
                                HudBlurPlanner.scale(region, width, height, result.textureWidth, result.textureHeight), 0,
                                "warm cached plan produces identical pixels");
                    mask(result, maskResult, width, height, 0, 0.0F);
                    mask(reference, maskReference, width, height, 0, 0.0F);
                    byte[] fullExpected = read(maskReference), fullActual = read(maskResult);
                    for (HudBlurPlanner.Rect region : regions) compare(fullExpected, fullActual, width, region, 1, "half-mask UV alignment");
                }
                byte[] original = read(input);
                for (float radius : new float[]{0.001F, 0.5F, 2.0F, 2.001F, 4.0F, 8.0F}) {
                    mask(input, maskResult, width, height, 4, radius);
                    compare(referenceFine(original, width, height, radius), read(maskResult), width, wholeRegions.getFirst(), 1,
                            "fine blur matches a two-dimensional CPU convolution at strength " + radius);
                }
                passes.invoke(hudPasses, input, reference, 8.001F, wholeRegions);
                mask(input, maskReference, width, height, 4, 8.0F);
                mask(reference, input, maskResult, width, height, 5, 8.001F);
                compare(read(maskReference), read(maskResult), width, new HudBlurPlanner.Rect(0, 0, width, height), 1,
                        "fine/strong transition starts continuously");
                passes.invoke(hudPasses, input, reference, 11.999F, wholeRegions);
                mask(reference, maskReference, width, height, 0, 0.0F);
                mask(reference, input, maskResult, width, height, 5, 11.999F);
                compare(read(maskReference), read(maskResult), width, new HudBlurPlanner.Rect(0, 0, width, height), 1,
                        "fine/strong transition ends continuously");
                passes.invoke(hudPasses, input, reference, 16.0F, wholeRegions);
                passes.invoke(hudPasses, input, result, 16.001F, wholeRegions);
                compare(read(reference), read(result), half.textureWidth,
                        new HudBlurPlanner.Rect(0, 0, half.textureWidth, half.textureHeight), 1,
                        "additional quarter pass starts continuously");
            }
            HudBlurPlanner planner = activePlanner(schedule);
            planner.beginFrame();
            for (HudBlurPlanner.Rect region : regions) planner.remember(24.0F, region);
            planner.endFrame();
            method("prepareHudBlurGroups").invoke(blur);
            Framebuffer[] slots = (Framebuffer[]) get(targets, "hudBlurSlots");
            int allocated = 0;
            Framebuffer groupTarget = null;
            for (Framebuffer framebuffer : slots) if (framebuffer != null) {
                allocated++;
                groupTarget = framebuffer;
                check(framebuffer.textureWidth == half.textureWidth && framebuffer.textureHeight == half.textureHeight,
                        "HUD cache slots are half resolution");
            }
            check(allocated == 1, "same-radius overlapping HUD group shares one slot");
            referenceKawase(blur, pass, halfReference, quarterA, quarterB, reference, 24.0F, whole);
            byte[] expectedGroup = read(reference), actualGroup = read(groupTarget);
            Method prepared = method("applyOptimizedHudKawaseBlur", float.class, rectType);
            for (int i = 0; i < regions.size(); i++) {
                check(prepared.invoke(blur, 24.0F, requested.get(i)) == groupTarget,
                        "live masks hit the preprepared group rather than repeating filters");
                compare(expectedGroup, actualGroup, half.textureWidth,
                        HudBlurPlanner.scale(regions.get(i), width, height, half.textureWidth, half.textureHeight), 1,
                        "history preparation equals current world image");
            }
            HudBlurPlanner.Rect moved = new HudBlurPlanner.Rect(width / 2 - 5, height / 2 + 6, 15, 8);
            Object movedRegion = rect.newInstance(moved.x(), moved.y(), moved.width(), moved.height());
            Framebuffer movedTarget = (Framebuffer) prepared.invoke(blur, 24.0F, movedRegion);
            compare(expectedGroup, read(movedTarget), half.textureWidth,
                    HudBlurPlanner.scale(moved, width, height, half.textureWidth, half.textureHeight), 1,
                    "moving HUD gets a freshly computed fallback, not historical pixels");
            List<net.minecraft.client.gl.VertexBuffer> owned = cachedBuffers(blur);
            check(!owned.isEmpty(), "native plan buffers were allocated");
            method(hudPasses, "clear").invoke(hudPasses);
            for (var buffer : owned) check(buffer.isClosed(), "resize/reload closes every cached vertex/uniform buffer");
            passes.invoke(hudPasses, input, result, 24.0F, regions);
            for (HudBlurPlanner.Rect region : regions)
                compare(expectedGroup, read(result), half.textureWidth,
                        HudBlurPlanner.scale(region, width, height, half.textureWidth, half.textureHeight), 1,
                        "disposed plans rebuild with current source pixels");
            // Change the world abruptly and follow one covered region across two source revisions.
            HudBlurPlanner.Rect coverage = HudBlurPlanner.scale(regions.getFirst(), width, height, half.textureWidth, half.textureHeight);
            Framebuffer stable = (Framebuffer) prepared.invoke(blur, 24.0F, requested.getFirst());
            byte[] old = read(stable);
            poison(input);
            captureLive.invoke(schedule, 68_000_000L, 0f, 0f, 0d, 0d, 0d);
            method("prepareHudBlurGroups").invoke(blur);
            Framebuffer held = (Framebuffer) prepared.invoke(blur, 24.0F, requested.getFirst());
            compare(old, read(held), half.textureWidth, coverage, 0, "strong blur holds exactly one covered capture");
            captureLive.invoke(schedule, 76_000_000L, 0f, 0f, 0d, 0d, 0d);
            method("prepareHudBlurGroups").invoke(blur);
            Framebuffer fresh = (Framebuffer) prepared.invoke(blur, 24.0F, requested.getFirst());
            passes.invoke(hudPasses, input, reference, 24.0F, wholeRegions);
            byte[] changed = read(reference);
            check(changed[0] != old[0] || changed[1] != old[1], "revised world has a distinct sample");
            compare(changed, read(fresh), half.textureWidth, coverage, 1, "next capture refreshes the changed world");
            byte[] lattice = new byte[width * height * 4];
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                int i = (y * width + x) * 4;
                lattice[i] = (byte) (255 * (x & 1));
                lattice[i + 1] = (byte) (255 * (y & 1));
                lattice[i + 2] = (byte) (255 * ((x + y) & 1));
                lattice[i + 3] = (byte) 255;
            }
            ClientGpu.uploadRgba(input, lattice);
            for (float radius : new float[]{2.0F, 4.0F, 8.0F}) {
                mask(input, maskResult, width, height, 4, radius);
                byte[] actual = read(maskResult);
                for (int y = 2; y < height - 2; y++) for (int x = 2; x < width - 2; x++) {
                    for (int c = 0; c < 3; c++) {
                        int value = actual[(y * width + x) * 4 + c] & 255;
                        check(Math.abs(value - 127.5F) <= 1.5F, "fine blur removes single-pixel stripes and checkerboards");
                    }
                }
            }
            check(GL11C.glGetError() == GL11C.GL_NO_ERROR, "blur stages leave no GL error");
        } finally {
            blur.cleanup();
            for (Framebuffer framebuffer : new Framebuffer[]{reference, result, halfReference, maskReference, maskResult}) framebuffer.delete();
        }
    }

    private static byte[] referenceFine(byte[] input, int width, int height, float strength) {
        float outer = Math.max(0, strength - 2.0F) / 48.0F;
        float inner = Math.min(2.0F, strength) / 8.0F;
        float[] weights = {outer, inner, 1 - 2 * (outer + inner), inner, outer};
        byte[] result = new byte[input.length];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            for (int c = 0; c < 4; c++) {
                float sum = 0.0F;
                for (int sy = 0; sy < 5; sy++) for (int sx = 0; sx < 5; sx++) {
                    int ix = Math.clamp(x + sx - 2, 0, width - 1);
                    int iy = Math.clamp(y + sy - 2, 0, height - 1);
                    sum += weights[sy] * weights[sx] * (input[(iy * width + ix) * 4 + c] & 255);
                }
                result[(y * width + x) * 4 + c] = (byte) Math.round(sum);
            }
        }
        return result;
    }

    private static void referenceKawase(Blur blur, Method pass, Framebuffer half, Framebuffer quarterA,
                                        Framebuffer quarterB, Framebuffer output, float radius, Object whole) throws Exception {
        pass.invoke(blur, half, quarterA, radius * 0.14F, true, whole);
        int count = radius > 16.0F ? 2 : 1;
        float normalized = Math.clamp(radius / 24.0F, 0, 1);
        Framebuffer src = quarterA, dst = quarterB;
        for (int i = 0; i < count; i++) {
            float t = Math.clamp((radius - 16.0F) / 8.0F, 0, 1);
            float offset = i == 0 ? radius * 0.18F
                    : radius * (0.18F + 0.025F + normalized * 0.015F) * (t * t * (3 - 2 * t));
            pass.invoke(blur, src, dst, offset, true, whole);
            Framebuffer swap = src; src = dst; dst = swap;
        }
        pass.invoke(blur, src, output, radius * 0.10F, false, whole);
    }

    private static List<net.minecraft.client.gl.VertexBuffer> cachedBuffers(Blur blur) throws Exception {
        List<net.minecraft.client.gl.VertexBuffer> result = new ArrayList<>();
        Object hudPasses = field("hudPasses").get(blur);
        for (Object plan : (Object[]) get(hudPasses, "hudGpuPlans")) if (plan != null) {
            Field passes = plan.getClass().getDeclaredField("passes"); passes.setAccessible(true);
            for (Object pass : (Object[]) passes.get(plan)) {
                for (String name : new String[]{"vertices"}) {
                    Field buffer = pass.getClass().getDeclaredField(name); buffer.setAccessible(true);
                    result.add((net.minecraft.client.gl.VertexBuffer) buffer.get(pass));
                }
            }
        }
        return result;
    }

    private static byte[] backdropChecker(int width, int height) {
        byte[] pixels = new byte[width * height * 4];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int i = (y * width + x) * 4;
            byte value = (byte) (((x + y) & 1) * 255);
            pixels[i] = pixels[i + 1] = pixels[i + 2] = value;
            pixels[i + 3] = (byte) 255;
        }
        return pixels;
    }

    private void checkRegionalBackdrop(byte[] pixels, int width, int height) {
        double sum = 0, squares = 0;
        int count = 0;
        for (int y = 72; y < 120; y++) for (int x = 88; x < 168; x++) {
            int i = ((height - 1 - y) * width + x) * 4;
            int value = pixels[i] & 255;
            sum += value; squares += value * value; count++;
            check((pixels[i + 3] & 255) == 255, "public menu blur keeps opaque interior");
        }
        double mean = sum / count, variance = squares / count - mean * mean;
        check(mean > 115 && mean < 140, "public menu blur samples the preceding scene, mean=" + mean);
        check(variance < 400, "public menu blur attenuates checkerboard, variance=" + variance);
        for (int[] point : new int[][]{{8, 8}, {width - 8, 8}, {8, height - 8},
                {width - 8, height - 8}, {48, 96}, {208, 96}, {128, 32}, {128, 160}}) {
            int i = ((height - 1 - point[1]) * width + point[0]) * 4;
            int[] clear = {0x17, 0x2B, 0x43, 255};
            for (int channel = 0; channel < 4; channel++)
                check(Math.abs((pixels[i + channel] & 255) - clear[channel]) <= 1,
                        "public menu blur preserves exterior pixels at " + Arrays.toString(point));
        }
        System.out.println("Public regional menu blur passed: captured scene, real checker attenuation, crisp exterior; mean=" + mean + "; variance=" + variance);
    }

    /** Exercises the public path used by MenuScreen, including its real scene capture. */
    private void publicMenuBackdrop(net.minecraft.client.MinecraftClient client) throws Exception {
        Framebuffer main = client.getFramebuffer();
        int width = main.textureWidth, height = main.textureHeight;
        byte[] savedMain = ClientGpu.readRgba(main);
        Framebuffer output = framebuffer(width, height);
        Blur blur = new Blur();
        float scale = (float) client.getWindow().getScaleFactor();
        try (Render2DState state = Render2DState.capture()) {
            ClientGpu.uploadRgba(main, backdropChecker(width, height));
            ClientGpu.clear(output, 0xFF172B43);
            try (TargetProjection projection = new TargetProjection(width / scale, height / scale);
                 HudCapture capture = HudCapture.begin(output)) {
                RenderSystem.disableScissor();
                blur.renderGaussian(vorga.phazeclient.api.system.shape.ShapeProperties.create(
                        new Matrix3x2f().scaling(1 / scale), 64, 48, 128, 96)
                        .round(8).softness(1.2F).quality(10).color(-1).build());
                capture.commit();
            }
            checkRegionalBackdrop(read(output), width, height);
        } finally {
            try { ClientGpu.uploadRgba(main, savedMain); }
            finally { try { blur.cleanup(); } finally { output.delete(); } }
        }
    }

    private void resolvedMenuBlur(net.minecraft.client.MinecraftClient client) throws Exception {
        int width = client.getFramebuffer().textureWidth, height = client.getFramebuffer().textureHeight;
        SimpleFramebuffer reference = framebuffer(width, height), actual = framebuffer(width, height);
        Blur blur = new Blur();
        Object targets = field("targets").get(blur);
        set(targets, "input", framebuffer(width, height));
        MenuBlurCache<?> cache = (MenuBlurCache<?>) field("menuBlurCache").get(blur);
        cache.captured(0L);
        MenuBlurCache.Entry<?> entry = cache.select(null, false, 12.0F);
        Object slot = method(targets, "acquireMenuBlurSlot", MenuBlurCache.Entry.class).invoke(targets, entry);
        Class<?> slotType = slot.getClass();
        Field target = slotType.getDeclaredField("framebuffer"); target.setAccessible(true);
        Framebuffer source = (Framebuffer) target.get(slot);
        int allocated = 0;
        for (Object candidate : (Object[]) get(targets, "menuBlurSlots")) if (candidate != null) allocated++;
        Field key = slotType.getDeclaredField("resolvedKey"); key.setAccessible(true);
        Field resolvedFbo = slotType.getDeclaredField("resolved"); resolvedFbo.setAccessible(true);
        Method resolve = method("resolveMenuBlur", slotType, vorga.phazeclient.api.system.shape.ShapeProperties.class,
                org.joml.Matrix4f.class, float.class, float.class, float.class, float.class, float.class, int.class);
        float scale = (float) client.getWindow().getScaleFactor();
        var shape = vorga.phazeclient.api.system.shape.ShapeProperties.create(new org.joml.Matrix3x2f(), 12.25F, 16.375F, 86, 42)
                .round(10).softness(1).build();
        org.joml.Matrix4f matrix = vorga.phazeclient.base.util.render.GuiMatrix.mat4(shape.getMatrix());
        float pad = Math.max(0.5F, scale * 0.5F), localPad = pad / scale;
        int left = Math.max(0, (int) Math.floor(shape.getX() * scale - pad) - 2);
        int bottom = Math.max(0, height - (int) Math.ceil((shape.getY() + shape.getHeight()) * scale + pad) - 2);
        int right = Math.min(width, (int) Math.ceil((shape.getX() + shape.getWidth()) * scale + pad) + 2);
        int top = Math.min(height, height - (int) Math.floor(shape.getY() * scale - pad) + 2);
        HudBlurPlanner.Rect coverage = new HudBlurPlanner.Rect(left, bottom, right - left, top - bottom);
        Render2DState outputState = Render2DState.capture();
        Integer resolvedView = null;
        try {
            check(allocated == 1, "opening a single menu region allocates only one full-size cache target");
            for (int generation = 1; generation <= 2; generation++) {
                cache.captured(generation);
                check(cache.select(null, false, 12.0F) == entry && !entry.valid(), "new generation refreshes the same slot");
                pattern(source, generation);
                entry.prepared(generation);
                for (int mode : new int[]{0, 1, 2, 3, 4}) {
                    actual.beginWrite(true);
                    RenderSystem.enableScissor(1, 2, 3, 4);
                    resolvedView = (Integer) resolve.invoke(blur, slot, shape, matrix, localPad, localPad,
                            shape.getWidth() * scale, shape.getHeight() * scale, 12.0F, mode);
                    check(resolvedView != null, "menu kernel resolves into a native-resolution texture");
                    int[] clip = new int[4]; GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX, clip);
                    check(GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST) && clip[0] == 1 && clip[1] == 2 && clip[2] == 3 && clip[3] == 4,
                            "menu resolve restores caller scissor using CPU state");
                    check(Render2DState.isDrawTarget(actual.fbo),
                            "menu resolve restores caller FBO attachments");
                    Object cachedKey = key.get(slot);
                    RenderSystem.disableScissor();
                    check(resolve.invoke(blur, slot, shape, matrix, localPad, localPad,
                            shape.getWidth() * scale, shape.getHeight() * scale, 12.0F, mode).equals(resolvedView) && key.get(slot) == cachedKey,
                            "scissor widening reuses a completely filled resolve quad");
                    for (int color : new int[]{0xFFFFFFFF, 0x804070A0}) {
                        ClientGpu.clear(reference, 0x20204060); ClientGpu.clear(actual, 0x20204060);
                        drawMenuComposite(blur, shape, matrix, source.getColorAttachment(), reference, 12, mode, color, scale, pad);
                        drawMenuComposite(blur, shape, matrix, resolvedView, actual, 0, 0, color, scale, pad);
                        byte[] expected = read(reference), result = read(actual);
                        compare(expected, result, width, coverage, 1,
                                "resolved menu equals direct kernel, live tint/alpha, mode " + mode);
                        for (int i = 3; i < expected.length; i += 4)
                            check(expected[i] == result[i], "menu resolve preserves final mask/alpha exactly");
                    }
                }
            }
            Object cachedKey = key.get(slot);
            check(resolve.invoke(blur, slot, shape, matrix, localPad, localPad,
                    shape.getWidth() * scale, shape.getHeight() * scale, 12.0F, 5) == null && key.get(slot) == cachedKey,
                    "mode 5 never caches its live input");
            Framebuffer resolved = (Framebuffer) resolvedFbo.get(slot);
            method("invalidateMenuBlurCache").invoke(blur);
            check(key.get(slot) == null && !entry.valid() && cache.needsCapture(3L),
                    "menu invalidation revokes resolved coverage and requires a fresh input");
            check(resolved != null && resolved.textureWidth == width && resolved.textureHeight == height, "resolve keeps native framebuffer resolution");
        } finally {
            outputState.close();
            blur.cleanup(); reference.delete(); actual.delete();
        }
        check(resolvedView != null && !GL11C.glIsTexture(resolvedView), "reload/stop frees resolved menu textures");
        blur.cleanup();
        check(get(targets, "input") == null && java.util.Arrays.stream((Object[]) get(targets, "menuBlurSlots"))
                .allMatch(java.util.Objects::isNull), "repeated cleanup leaves no stale framebuffer references");
        System.out.println("Resolved menu blur checks: independent direct-kernel pixels, exact alpha, live tint, source generations, scissor, mode-5 bypass and cleanup");
    }

    private static void drawMenuComposite(Blur blur, vorga.phazeclient.api.system.shape.ShapeProperties shape,
                                           org.joml.Matrix4f matrix, Integer source, Framebuffer target,
                                           float radius, int mode, int color, float scale, float pad) throws Exception {
        target.beginWrite(true);
        RenderSystem.disableScissor();
        Method quad = method("gaussianQuad", vorga.phazeclient.api.system.shape.ShapeProperties.class,
                org.joml.Matrix4f.class, float.class, float.class, int.class);
        BuiltBuffer built = (BuiltBuffer) quad.invoke(blur, shape, matrix, pad / scale, pad / scale, color);
        Method draw = method("drawComposite", BuiltBuffer.class, Integer.class, Integer.class,
                float.class, float.class, Vector4f.class, float.class, float.class, int.class, Vector4f.class,
                float.class, boolean.class, float.class, float.class);
        draw.invoke(blur, built, source, null, shape.getWidth() * scale, shape.getHeight() * scale,
                new Vector4f(10 * scale), 1.0F, radius, mode, new Vector4f(0.2F, 0.4F, 0.8F, 0.3F), 1.0F, true, pad, pad);
    }

    private void roundedEdges(net.minecraft.client.MinecraftClient client) throws Exception {
        SimpleFramebuffer target = framebuffer(256, 192), source = framebuffer(256, 192);
        try {
            ClientGpu.clear(source, 0xFFFFFFFF);
            for (float scale : new float[]{1, 1.5F, 3, 4}) {
                float x = 14.25F, y = 12.375F, w = 40 * scale, h = 28 * scale, r = 8 * scale;
                byte[] geometry = null;
                for (boolean batched : new boolean[]{false, true}) {
                    byte[] backendGeometry = null;
                    for (int color : new int[]{0xFFFFFFFF, 0xFF2060A0}) {
                    clearRoundedTarget(target);
                    float guiScale = (float) client.getWindow().getScaleFactor();
                    DrawContext draw = ClientGpu.gameContext(client);
                    try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                         HudCapture capture = HudCapture.begin(target)) {
                        draw.getMatrices().push();
                        try {
                            draw.getMatrices().scale(scale / guiScale, scale / guiScale, 1);
                            if (batched) vorga.phazeclient.api.system.shape.batched.BatchedRectangle.beginScope();
                            try { HudRoundedBackground.draw(draw, x / scale, y / scale, w / scale, h / scale, color, 8); }
                            finally { if (batched) vorga.phazeclient.api.system.shape.batched.BatchedRectangle.endScope(); }
                        } finally {
                            draw.getMatrices().pop();
                        }
                        capture.commit();
                    }
                    draw.draw();
                    byte[] pixels = read(target);
                    int covered = 0, minX = 256, maxX = -1, minY = 192, maxY = -1;
                    for (int py = 0; py < 192; py++) for (int px = 0; px < 256; px++) {
                        if ((pixels[(py * 256 + px) * 4 + 3] & 255) == 0) continue;
                        covered++;
                        minX = Math.min(minX, px); maxX = Math.max(maxX, px); minY = Math.min(minY, py); maxY = Math.max(maxY, py);
                    }
                    String extent = " covered=" + covered + " x=" + minX + ".." + maxX + " glY=" + minY + ".." + maxY;
                    for (int py = 0; py < 192; py++) for (int px = 0; px < 256; px++) {
                        float qx = Math.abs(px + 0.5F - x - w / 2) - w / 2 + r;
                        float qy = Math.abs((192 - py - 0.5F) - y - h / 2) - h / 2 + r;
                        float d = Math.min(Math.max(qx, qy), 0) + (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) - r;
                        float expected = Math.max(0, Math.min(1, 0.5F - d));
                        int alpha = pixels[(py * 256 + px) * 4 + 3] & 255;
                        check(Math.abs(alpha / 255.0F - expected) <= 0.17F,
                                "rounded contour coverage " + scale + " at " + px + "," + py + " alpha=" + alpha + " expected=" + expected + extent);
                        if (backendGeometry != null) check(alpha == (backendGeometry[(py * 256 + px) * 4 + 3] & 255), "solid tint preserves contour alpha");
                        if (batched) check(Math.abs(alpha - (geometry[(py * 256 + px) * 4 + 3] & 255)) <= 1,
                                "instanced solid contour matches immediate within one byte");
                    }
                    if (backendGeometry == null) backendGeometry = pixels;
                    if (geometry == null) geometry = pixels;
                    }
                }
                byte[] previous = null;
                clearRoundedTarget(target);
                float guiScale = (float) client.getWindow().getScaleFactor();
                DrawContext solid = ClientGpu.gameContext(client);
                try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    solid.getMatrices().push();
                    try {
                        solid.getMatrices().scale(scale / guiScale, scale / guiScale, 1);
                        HudRoundedBackground.draw(solid, x / scale, y / scale, 40, 28, -1, 8);
                    } finally {
                        solid.getMatrices().pop();
                    }
                    capture.commit();
                }
                solid.draw();
                byte[] solidPixels = read(target);
                for (int i = 3; i < solidPixels.length; i += 4) check(solidPixels[i] == geometry[i], "solid contours are repeatable");
                for (int mode : new int[]{0, 4, 5}) for (float strength : new float[]{0.001F, 1, 24}) {
                    clearRoundedTarget(target);
                    contour(source, target, x, y, w, h, r, mode, strength);
                    byte[] pixels = read(target);
                    for (int i = 3; i < pixels.length; i += 4) {
                        check(Math.abs((pixels[i] & 255) - (geometry[i] & 255)) <= 48, "blur/solid contour alignment");
                        if (previous != null) check(pixels[i] == previous[i], "blur strength/mode cannot change rounding");
                    }
                    previous = pixels;
                }
            }
            System.out.println("Rounded HUD GL coverage passed: solid tints, scales 1/1.5/3/4, 3 blur modes and strengths");
        } finally { target.delete(); source.delete(); }
    }

    private void capturedTextAndItems(net.minecraft.client.MinecraftClient client) {
        SimpleFramebuffer target = framebuffer(256, 192);
        try {
            clearRoundedTarget(target);
            float guiScale = (float) client.getWindow().getScaleFactor();
            DrawContext draw = ClientGpu.gameContext(client);
            try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                 HudCapture capture = HudCapture.begin(target)) {
                draw.getMatrices().push();
                try {
                    draw.getMatrices().scale(1 / guiScale, 1 / guiScale, 1);
                    draw.drawText(client.textRenderer, "HUD", 8, 8, -1, true);
                    draw.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE), 40, 8);
                } finally { draw.getMatrices().pop(); }
                capture.commit();
            }
            byte[] pixels = read(target);
            int textPixels = 0, itemPixels = 0;
            for (int y = 8; y < 24; y++) for (int x = 8; x < 56; x++) {
                int alpha = pixels[((191 - y) * 256 + x) * 4 + 3] & 255;
                if (alpha == 0) continue;
                if (x < 32) textPixels++;
                if (x >= 40) itemPixels++;
            }
            check(textPixels > 20, "vanilla text reaches HUD capture with an item in the same queue");
            check(itemPixels > 20, "actual diamond item reaches HUD capture after atlas preparation");
            System.out.println("HUD capture positive pixel controls passed: vanilla text and actual diamond item");
        } finally { target.delete(); }
    }

    private void solidBatchOrdering(net.minecraft.client.MinecraftClient client) {
        SimpleFramebuffer target = framebuffer(256, 192);
        try {
            byte[] reference = null;
            for (boolean batched : new boolean[]{false, true}) {
                clearRoundedTarget(target);
                DrawContext draw = ClientGpu.gameContext(client);
                float guiScale = (float) client.getWindow().getScaleFactor();
                try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                     HudCapture capture = HudCapture.begin(target)) {
                    draw.getMatrices().push();
                    try {
                        draw.getMatrices().scale(1 / guiScale, 1 / guiScale, 1);
                        for (int widget = 0; widget < 3; widget++) {
                            int x = 12 + widget * 18, y = 14 + widget * 11;
                            HudRoundedBackground.draw(draw, x, y, 112, 52, 0x90204080 + widget * 0x00102010, 5);
                            if (!batched) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                            draw.drawText(client.textRenderer, "HUD 123", x + 7, y + 6, 0xFFFFFFFF, true);
                            draw.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE), x + 70, y + 19);
                            if (!batched) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                        }
                    } finally { draw.getMatrices().pop(); }
                    capture.commit();
                }
                byte[] pixels = read(target);
                if (reference == null) reference = pixels;
                else for (int i = 0; i < pixels.length; i++) {
                    check(Math.abs((pixels[i] & 255) - (reference[i] & 255)) <= 1,
                            "batched solid backgrounds preserve item/text overlap and premultiplied alpha at byte " + i);
                }
            }
            System.out.println("Solid HUD batch ordering passed: overlapping translucent widgets, text and real diamond items");
        } finally { target.delete(); }
    }

    private static void clearRoundedTarget(Framebuffer target) {
        ClientGpu.clear(target, 0x00000000);
        RenderSystem.disableScissor();
        RenderSystem.getModelViewStack().identity();
        RenderSystem.setProjectionMatrix(ClientGpu.orthoYDown(256, 192), ProjectionType.ORTHOGRAPHIC);
    }

    private void cachedPanelBounds(net.minecraft.client.MinecraftClient client, Integer source) {
        SimpleFramebuffer target = framebuffer(128, 128);
        try (Render2DState state = Render2DState.capture()) {
            ClientGpu.clear(target, 0); target.beginWrite(true);
            ClientGpu.useOrtho(ClientGpu.orthoYDown(128, 128), true);
            RenderSystem.getModelViewStack().identity();
            var pose = new Matrix3x2f().translate(14, 18).rotate(.2F).scale(2, 1);
            var before = new Matrix3x2f(pose);
            var clip = new ScreenRect(16, 12, 70, 62);
            nativePanel(ClientGpu.context(client), pose, clip, .125F, .25F, 19.75F, 8.5F, -1,
                    new Vector4f(2), 39.5F, 8.5F, 1, 3, 4, .5F, .5F, .25F, .5F, source, source, 256, 192);
            check(pose.equals(before), "native panel snapshots the supplied transform");
            byte[] visible = read(target);
            nativePanel(ClientGpu.context(client), pose, new ScreenRect(100, 100, 5, 5), .125F, .25F, 19.75F, 8.5F, -1,
                    new Vector4f(2), 39.5F, 8.5F, 1, 3, 4, .5F, .5F, .25F, .5F, source, source, 256, 192);
            check(Arrays.equals(visible, read(target)), "fully clipped native panel writes no pixels");
            int coverage = 0;
            for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
                int alpha = visible[((127 - y) * 128 + x) * 4 + 3] & 255;
                if (x < 16 || x >= 86 || y < 12 || y >= 74) check(alpha == 0, "transformed padding stays inside native clip");
                else if (alpha > 0) coverage++;
            }
            check(coverage > 60, "fractional padded native quad has visible coverage");
            check(VertexFormats.POSITION_COLOR.getVertexSizeByte() == 16, "native blur uses Position/Color vertex layout");
            check(get(GuiBatch.class, "STRIDE").equals(132), "native solid stream retains its complete packed instance layout");
        } catch (Exception error) { throw new AssertionError(error); }
        finally { target.delete(); }
    }

    private void deferredBlurComposite(net.minecraft.client.MinecraftClient client) {
        SimpleFramebuffer target = framebuffer(256, 192), source = framebuffer(256, 192), original = framebuffer(256, 192);
        try {
            pattern(source, 1); pattern(original, 2);
            cachedPanelBounds(client, source.getColorAttachment());
            float guiScale = (float) client.getWindow().getScaleFactor();
            for (int mode : new int[]{0, 1, 2, 3, 4, 5}) for (float strength : new float[]{0.5F, 10}) {
                byte[] reference = null;
                for (int variant = 0; variant < 3; variant++) {
                    boolean queued = variant > 0;
                    clearRoundedTarget(target);
                    DrawContext draw = ClientGpu.gameContext(client);
                    try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                         HudCapture capture = HudCapture.begin(target)) {
                        for (int widget = 0; widget < 3; widget++) {
                            var pose = new org.joml.Matrix3x2f().translate(12 + widget * 27, 14 + widget * 19)
                                    .rotate(widget * 0.035F).scale(1 + widget * 0.15F, 1 + widget * 0.1F);
                            float w = 112, h = 52, sx = (float) Math.hypot(pose.m00(), pose.m01()),
                                    sy = (float) Math.hypot(pose.m10(), pose.m11());
                            var radius = (widget == 1 ? new Vector4f(5, 9, 2, 7) : new Vector4f(5)).mul(sy);
                            int color = 0x90204080 + widget * 0x00102010;
                            var clip = widget == 1 ? new net.minecraft.client.gui.ScreenRect(18, 16, 79, 60) : null;
                            if (queued) {
                                nativePanel(draw, new org.joml.Matrix3x2f().scale(1 / guiScale).mul(pose), clip,
                                        0, 0, w, h, color, radius, w * sx, h * sy, 1, strength, mode,
                                        0.5F, 0.5F, 0.5F / sx, 0.5F / sy,
                                        source.getColorAttachment(), original.getColorAttachment(), 256, 192);
                                if (variant == 1) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                            } else {
                                vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                                // TargetProjection pairs the native GUI projection with model-view z=-11000.
                                // Replacing only its projection with a +/-1000 slice clips the reference entirely.
                                if (clip != null) RenderSystem.enableScissor((int) (18 * guiScale),
                                        192 - (int) (76 * guiScale), (int) (79 * guiScale), (int) (60 * guiScale));
                                BufferBuilder vertices = Render2DBuffers.begin(VertexFormats.POSITION_COLOR);
                                var guiPose = new org.joml.Matrix3x2f().scale(1 / guiScale).mul(pose);
                                vertices.vertex(vorga.phazeclient.base.util.render.GuiMatrix.mat4(guiPose), -0.5F / sx, -0.5F / sy, 0).color(color);
                                vertices.vertex(vorga.phazeclient.base.util.render.GuiMatrix.mat4(guiPose), -0.5F / sx, h + 0.5F / sy, 0).color(color);
                                vertices.vertex(vorga.phazeclient.base.util.render.GuiMatrix.mat4(guiPose), w + 0.5F / sx, h + 0.5F / sy, 0).color(color);
                                vertices.vertex(vorga.phazeclient.base.util.render.GuiMatrix.mat4(guiPose), w + 0.5F / sx, -0.5F / sy, 0).color(color);
                                { BuiltBuffer built = vertices.end();
                                    ClientGpu.drawBlurComposite(built, source.getColorAttachment(), original.getColorAttachment(),
                                            w * sx, h * sy, radius, 1, strength, mode, new Vector4f(0), 1, false, 0.5F, 0.5F, 256, 192);
                                }
                                RenderSystem.disableScissor();
                            }
                            draw.getMatrices().push();
                            try {
                                draw.getMatrices().scale(1 / guiScale, 1 / guiScale, 1);
                                draw.getMatrices().multiplyPositionMatrix(vorga.phazeclient.base.util.render.GuiMatrix.mat4(pose));
                                draw.drawText(client.textRenderer, "HUD 123", 7, 6, -1, true);
                                draw.drawItem(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_CHESTPLATE), 70, 19);
                            } finally { draw.getMatrices().pop(); }
                            if (variant < 2) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                        }
                        capture.commit();
                    }
                    byte[] pixels = read(target);
                    if (reference == null) {
                        boolean visible = false;
                        for (int alpha = 3; alpha < pixels.length; alpha += 4) visible |= pixels[alpha] != 0;
                        check(visible, "immediate blur reference produces visible pixels");
                        reference = pixels;
                    }
                    else {
                        int[] maxima = new int[4], differences = new int[4];
                        for (int i = 0; i < pixels.length; i++) {
                            int difference = Math.abs((reference[i] & 255) - (pixels[i] & 255));
                            maxima[i % 4] = Math.max(maxima[i % 4], difference);
                            if (difference > 1) differences[i % 4]++;
                        }
                        if (Arrays.stream(maxima).anyMatch(value -> value > 1)) try {
                            System.out.println("Deferred blur variant=" + variant + " mode=" + mode + " strength=" + strength
                                    + " maxRGBA=" + Arrays.toString(maxima) + " differencesOverOne=" + Arrays.toString(differences));
                            java.nio.file.Files.write(java.nio.file.Path.of("deferred-blur-reference.rgba"), reference);
                            java.nio.file.Files.write(java.nio.file.Path.of("deferred-blur-actual.rgba"), pixels);
                            java.nio.file.Files.write(java.nio.file.Path.of("deferred-blur-source.rgba"), read(source));
                        } catch (java.io.IOException e) { throw new AssertionError(e); }
                        compare(reference, pixels, 256, new HudBlurPlanner.Rect(0, 0, 256, 192), 1,
                                "deferred blur matches immediate kernel and item/text ordering, mode " + mode + " variant " + variant);
                    }
                }
            }
            check(GL11C.glGetError() == GL11C.GL_NO_ERROR, "deferred blur leaves no GL error");
            System.out.println("Deferred HUD blur passed: six kernels, asymmetric radii, transforms, scissor, alpha and real item/text overlap");
        } finally { target.delete(); source.delete(); original.delete(); }
    }

    private void movingPanelComposition(net.minecraft.client.MinecraftClient client) {
        SimpleFramebuffer target = framebuffer(256, 192), source = framebuffer(256, 192);
        try {
            ClientGpu.clear(source, 0xFF202020);
            float guiScale = (float) client.getWindow().getScaleFactor();
            for (int scale : new int[]{1, 2, 6}) for (int step = 0; step < 3; step++) {
                // HUD settings 0.5, 1 and 3 have a two-times conversion to panel pixels.
                int x = 8 + 4 * step, y = 10 + 3 * step;
                int fill = step == 1 ? 0x805030E0 : 0x80E03050;
                byte[] reference = null;
                for (boolean batched : new boolean[]{false, true}) {
                    clearRoundedTarget(target);
                    DrawContext draw = ClientGpu.gameContext(client);
                    try (TargetProjection ignored = new TargetProjection(256 / guiScale, 192 / guiScale);
                         HudCapture capture = HudCapture.begin(target)) {
                        var pose = draw.getMatrices();
                        pose.push();
                        try {
                            pose.scale(1 / guiScale, 1 / guiScale, 1); pose.translate(x, y, 0); pose.scale(scale, scale, 1);
                            nativePanel(draw, pose, null, 0, 0, 28, 16, -1, new Vector4f(4 * scale),
                                    28 * scale, 16 * scale, 1, 3, 4, 0.5F, 0.5F, 0.5F / scale, 0.5F / scale,
                                    source.getColorAttachment(), source.getColorAttachment(), 256, 192,
                                    fill, 0xFF40E020, Float.floatToIntBits(0.5F));
                            if (!batched) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                            draw.fill(3, 4, 26, 14, 0xFF00FF00);
                            if (!batched) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                            HudBlurBackground.drawSolid(draw, 10, 6, 28, 16, 0x80A0C020, 0xFFD040C0, 0.5F / scale, 4);
                            if (!batched) vorga.phazeclient.api.system.shape.batched.GuiBatch.flush();
                            draw.drawText(client.textRenderer, step == 1 ? "22" : "1", 13, 10, -1, true);
                            draw.fill(26, 10, 30, 14, 0xFF00FFFF);
                        } finally { pose.pop(); }
                        capture.commit();
                    }
                    byte[] actual = read(target);
                    if (reference == null) reference = actual;
                    else compare(reference, actual, 256, new HudBlurPlanner.Rect(0, 0, 256, 192), 1,
                            "moving panels retain text and layer order at scale " + scale + " step " + step);
                    int red = step == 1 ? 56 : 128, blue = step == 1 ? 128 : 56;
                    panelPixel(actual, x, y, 0, 0, 0, 0, "clear outside rounded corner");
                    panelPixel(actual, x + 14 * scale, y + 2, red, 40, blue, 255, "tint over opaque blur");
                    panelPixel(actual, x + 14 * scale, y, (red + 64) / 2, 132, (blue + 32) / 2, 255,
                            "half-pixel stroke over tint");
                    panelPixel(actual, x + 4 * scale, y + 5 * scale, 0, 255, 0, 255, "first widget content");
                    panelPixel(actual, x + 23 * scale, y + 8 * scale, 80, 223, 16, 255, "second tint covers first content");
                    panelPixel(actual, x + 32 * scale, y + 13 * scale, 80, 96, 16, 128, "solid panel premultiplication");
                    panelPixel(actual, x + 27 * scale, y + 11 * scale, 0, 255, 255, 255, "second widget content");
                }
            }
            check(GL11C.glGetError() == GL11C.GL_NO_ERROR, "moving panels leave no GL errors");
            System.out.println("Moving HUD panels passed at 0.5, 1 and 3 with blur, changing tint, border, text and overlap");
        } finally { target.delete(); source.delete(); }
    }

    private void panelPixel(byte[] rgba, int x, int y, int r, int g, int b, int a, String message) {
        int offset = ((191 - y) * 256 + x) * 4;
        int[] expected = {r, g, b, a};
        for (int channel = 0; channel < 4; channel++) {
            int value = rgba[offset + channel] & 255;
            check(Math.abs(value - expected[channel]) <= 1, message + " at " + x + "," + y
                    + " channel=" + channel + " expected=" + expected[channel] + " got=" + value);
        }
    }

    private static void mask(Framebuffer source, Framebuffer target, int width, int height, int mode, float radius) {
        mask(source, source, target, width, height, mode, radius);
    }

    private static void mask(Framebuffer source, Framebuffer original, Framebuffer target, int width, int height, int mode, float radius) {
        try (Render2DState state = Render2DState.capture()) {
            target.beginWrite(true);
            RenderSystem.disableScissor();
            RenderSystem.setProjectionMatrix(ClientGpu.orthoYUp(width, height), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().pushMatrix();
            RenderSystem.getModelViewStack().identity();
            BufferBuilder builder = Render2DBuffers.begin(VertexFormats.POSITION_COLOR);
            builder.vertex(0, 0, 0).color(-1); builder.vertex(width, 0, 0).color(-1);
            builder.vertex(width, height, 0).color(-1); builder.vertex(0, height, 0).color(-1);
            { BuiltBuffer built = builder.end();
                ClientGpu.drawBlurComposite(built, source.getColorAttachment(), original.getColorAttachment(),
                        width, height, new Vector4f(0), 0.0F, radius, mode, new Vector4f(0), 1.0F, true, 0.0F, 0.0F, width, height);
            }
        } catch (AssertionError missing) {
            throw new AssertionError("mask shader missing", missing);
        } finally {
            RenderSystem.getModelViewStack().popMatrix();

        }
    }

    private static void contour(Framebuffer source, Framebuffer target, float x, float y, float w, float h, float r, int mode, float strength) {
        try (Render2DState state = Render2DState.capture()) {
            target.beginWrite(true);
            RenderSystem.disableScissor();
            RenderSystem.setProjectionMatrix(ClientGpu.orthoYDown(256, 192), ProjectionType.ORTHOGRAPHIC);
            RenderSystem.getModelViewStack().pushMatrix();
            RenderSystem.getModelViewStack().identity();
            BufferBuilder builder = Render2DBuffers.begin(VertexFormats.POSITION_COLOR);
            builder.vertex(x - 0.5F, y - 0.5F, 0).color(-1); builder.vertex(x - 0.5F, y + h + 0.5F, 0).color(-1);
            builder.vertex(x + w + 0.5F, y + h + 0.5F, 0).color(-1); builder.vertex(x + w + 0.5F, y - 0.5F, 0).color(-1);
            { BuiltBuffer built = builder.end();
                ClientGpu.drawBlurComposite(built, source.getColorAttachment(), source.getColorAttachment(),
                        w, h, new Vector4f(r, r, r, r), 0.001F, strength, mode, new Vector4f(0), 1.0F, false, 0.5F, 0.5F, 256, 192);
            }
        } finally {
            RenderSystem.getModelViewStack().popMatrix();

        }
    }

    private void benchmarkSubmissions() throws Exception {
        var capabilities = org.lwjgl.opengl.GL.getCapabilities();
        if (!capabilities.OpenGL33 && !capabilities.GL_ARB_timer_query) {
            System.out.println("HUD blur GPU timings unavailable without timer queries");
            return;
        }
        Blur blur = new Blur();
        SimpleFramebuffer input = framebuffer(1920, 1080), half = framebuffer(960, 540);
        SimpleFramebuffer halfReference = framebuffer(960, 540);
        SimpleFramebuffer quarterA = framebuffer(480, 270), quarterB = framebuffer(480, 270);
        SimpleFramebuffer halfB = framebuffer(960, 540), oldOutput = framebuffer(1920, 1080), newOutput = framebuffer(960, 540);
        Object targets = field("targets").get(blur);
        Object hudPasses = field("hudPasses").get(blur);
        set(targets, "input", input); set(targets, "hudHalfInput", half);
        set(targets, "quarterA", quarterA); set(targets, "quarterB", quarterB); set(targets, "halfB", halfB);
        Class<?> rectType = Class.forName(Blur.class.getName() + "$BlurRegion");
        Constructor<?> rect = rectType.getDeclaredConstructor(int.class, int.class, int.class, int.class); rect.setAccessible(true);
        List<Object> regions = new ArrayList<>();
        List<HudBlurPlanner.Rect> nativeRegions = new ArrayList<>();
        for (int i = 0; i < 17; i++) regions.add(rect.newInstance(60 + i % 5 * 350, 60 + i / 5 * 230, 250, 150));
        for (int i = 0; i < 17; i++) nativeRegions.add(new HudBlurPlanner.Rect(60 + i % 5 * 350, 60 + i / 5 * 230, 250, 150));
        Method pass = method("runDualKawasePass", Framebuffer.class, Framebuffer.class, float.class, boolean.class, rectType);
        Method blit = method("blitColorRegion", Framebuffer.class, Framebuffer.class, rectType, int.class);
        Method grouped = method(hudPasses, "run", Framebuffer.class, Framebuffer.class, float.class, List.class);
        int samples = 24, repeats = 8;
        int[] queries = new int[samples * 2];
        double[][] cpu = new double[2][samples], gpu = new double[2][samples];
        try {
            pattern(input, 1);
            method("blitFramebuffer", Framebuffer.class, Framebuffer.class, int.class, rectType)
                    .invoke(null, input, halfReference, GL11C.GL_LINEAR, null);
            for (int warm = 0; warm < 40; warm++) {
                submitBaseline(blur, pass, blit, halfReference, quarterA, quarterB, halfB, oldOutput, regions);
                try (Render2DState state = Render2DState.capture()) {
                    grouped.invoke(hudPasses, input, newOutput, 24.0F, nativeRegions);
                }
            }
            for (int sample = 0; sample < samples; sample++) {
                for (int order = 0; order < 2; order++) {
                    int variant = (sample + order) % 2;
                    int query = GL15C.glGenQueries(); queries[sample * 2 + variant] = query;
                    GL15C.glBeginQuery(GL33C.GL_TIME_ELAPSED, query);
                    long start = System.nanoTime();
                    for (int repeat = 0; repeat < repeats; repeat++) {
                        if (variant == 0) submitBaseline(blur, pass, blit, halfReference, quarterA, quarterB, halfB, oldOutput, regions);
                        else try (Render2DState state = Render2DState.capture()) {
                            grouped.invoke(hudPasses, input, newOutput, 24.0F, nativeRegions);
                        }
                    }
                    cpu[variant][sample] = (System.nanoTime() - start) / (double) repeats / 1_000_000;
                    GL15C.glEndQuery(GL33C.GL_TIME_ELAPSED);
                }
            }
            for (int sample = 0; sample < samples; sample++) for (int variant = 0; variant < 2; variant++) {
                gpu[variant][sample] = GL33C.glGetQueryObjectui64(queries[sample * 2 + variant], GL15C.GL_QUERY_RESULT)
                        / (double) repeats / 1_000_000;
            }
            System.out.printf(Locale.ROOT, "HUD blur synthetic prepass A/B (1920x1080, 17 regions, radius 24, %s): "
                            + "CPU median %.4f -> %.4f ms; GL elapsed median %.4f -> %.4f ms; total draws 85 -> 5 (new includes source downsample)%n",
                    GL11C.glGetString(GL11C.GL_RENDERER), median(cpu[0]), median(cpu[1]), median(gpu[0]), median(gpu[1]));
        } finally {
            for (int query : queries) if (query != 0) GL15C.glDeleteQueries(query);
            blur.cleanup(); oldOutput.delete(); newOutput.delete(); halfReference.delete();
        }
    }

    private static void submitBaseline(Blur blur, Method pass, Method blit, Framebuffer half, Framebuffer quarterA,
            Framebuffer quarterB, Framebuffer halfB, Framebuffer output, List<Object> regions) throws Exception {
        for (Object region : regions) try (Render2DState state = Render2DState.capture()) {
            pass.invoke(blur, half, quarterA, 24.0F * 0.14F, true, region);
            pass.invoke(blur, quarterA, quarterB, 24.0F * 0.18F, true, region);
            pass.invoke(blur, quarterB, quarterA, 24.0F * (0.18F + 0.025F + 0.015F), true, region);
            pass.invoke(blur, quarterA, halfB, 24.0F * 0.10F, false, region);
            blit.invoke(blur, halfB, output, region, GL11C.GL_LINEAR);
        }
    }

    private static final class TargetProjection implements AutoCloseable {
        private final GuiProjection.TargetSize size;
        TargetProjection(float w, float h) { size = GuiProjection.targetSize(w, h); GuiProjection.begin(); }
        public void close() { try { GuiProjection.end(); } finally { size.close(); } }
    }
    private static void nativePanel(DrawContext context, net.minecraft.client.util.math.MatrixStack pose, ScreenRect clip,
                                   float x,float y,float w,float h,int color,Vector4f radius,float sx,float sy,
                                   float edge,float strength,int mode,float px,float py,float lx,float ly,
                                   Integer source,Integer original,int sw,int sh,int... extras) {
        nativePanel(context, vorga.phazeclient.base.util.render.GuiMatrix.mat4(pose), clip,x,y,w,h,color,radius,sx,sy,edge,strength,mode,px,py,lx,ly,source,original,sw,sh,extras);
    }
    private static void nativePanel(DrawContext context, org.joml.Matrix3x2fc pose, ScreenRect clip,
                                   float x,float y,float w,float h,int color,Vector4f radius,float sx,float sy,
                                   float edge,float strength,int mode,float px,float py,float lx,float ly,
                                   Integer source,Integer original,int sw,int sh,int... extras) {
        nativePanel(context,vorga.phazeclient.base.util.render.GuiMatrix.mat4(pose),clip,x,y,w,h,color,radius,sx,sy,edge,strength,mode,px,py,lx,ly,source,original,sw,sh,extras);
    }
    private static void nativePanel(DrawContext context, org.joml.Matrix4f pose, ScreenRect clip,
                                   float x,float y,float w,float h,int color,Vector4f radius,float sx,float sy,
                                   float edge,float strength,int mode,float px,float py,float lx,float ly,
                                   Integer source,Integer original,int sw,int sh,int... extras) {
        GuiBatch.flush(); context.draw();
        Blur blur = new Blur();
        try (Render2DState state = Render2DState.capture()) {
            set(field("targets").get(blur), "input", TARGETS.get(original));
            if (clip != null) {
                float gs=(float)net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaleFactor();
                RenderSystem.enableScissor((int)(clip.getLeft()*gs),sh-(int)(clip.getBottom()*gs),(int)(clip.width()*gs),(int)(clip.height()*gs));
            }
            BufferBuilder b=Render2DBuffers.begin(VertexFormats.POSITION_COLOR);
            b.vertex(pose,x-lx,y-ly,0).color(color); b.vertex(pose,x-lx,y+h+ly,0).color(color);
            b.vertex(pose,x+w+lx,y+h+ly,0).color(color); b.vertex(pose,x+w+lx,y-ly,0).color(color);
            Method draw=method("drawComposite",BuiltBuffer.class,Integer.class,Integer.class,float.class,float.class,Vector4f.class,
                    float.class,float.class,int.class,Vector4f.class,float.class,boolean.class,float.class,float.class,
                    boolean.class,int.class,int.class,float.class);
            BuiltBuffer built = b.end();
            boolean diagnose = !diagnosedNativeComposite && !java.util.Objects.equals(source, original);
            if (diagnose) {
                var vertex = built.getBuffer();
                try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                    var mask = stack.malloc(4);
                    GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, mask);
                    System.out.println("Native composite caller colorMask=" + Arrays.toString(new int[]{mask.get(0), mask.get(1), mask.get(2), mask.get(3)})
                            + " drawFbo=" + GL11C.glGetInteger(org.lwjgl.opengl.GL30C.GL_DRAW_FRAMEBUFFER_BINDING));
                }
                Framebuffer input = (Framebuffer) get(field("targets").get(blur), "input");
                System.out.println("Native composite input: source=" + source + " original=" + original
                        + " input=" + input.getColorAttachment() + " size=" + input.textureWidth + "x" + input.textureHeight
                        + " sourceAlive=" + GL11C.glIsTexture(source) + " rgba="
                        + Arrays.toString(new int[]{vertex.get(12)&255,vertex.get(13)&255,vertex.get(14)&255,vertex.get(15)&255}));
            }
            draw.invoke(blur,built,source,original,sx,sy,radius,edge,strength,mode,new Vector4f(0),1F,false,px,py,
                    extras.length>0,extras.length>0?extras[0]:0,extras.length>1?extras[1]:0,extras.length>2?Float.intBitsToFloat(extras[2]):0F);
            if (diagnose) {
                diagnosedNativeComposite = true;
                var key = (net.minecraft.client.gl.ShaderProgramKey) field("MASK_SHADER_KEY").get(null);
                var shader = net.minecraft.client.MinecraftClient.getInstance().getShaderLoader().getOrCreateProgram(key);
                int program = shader.getGlRef();
                for (String name : new String[]{"BlurScreenSize", "TintColor", "FrameMix", "Size", "CompositePanel", "Sampler0", "Sampler1"}) {
                    int location = org.lwjgl.opengl.GL20C.glGetUniformLocation(program, name);
                    float[] values = new float[16];
                    if (location >= 0) org.lwjgl.opengl.GL20C.glGetUniformfv(program, location, values);
                    System.out.println("Native composite uniform " + name + "=" + Arrays.toString(values));
                }
                System.out.println("Native composite sampler textures=" + get(shader, "samplerTextures"));
                int sampler = (int) get(get(field("hudPasses").get(blur), "sampling"), "sampler");
                if (sampler != 0) System.out.println("Native composite sampler=" + sampler + " min=" + GL33C.glGetSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER)
                        + " mag=" + GL33C.glGetSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER));
            }
        } catch (Exception error) { throw new AssertionError(error); }
        finally { try { set(field("targets").get(blur),"input",null); } catch(Exception error) { throw new AssertionError(error); } blur.cleanup(); }
    }
    private static double median(double[] values) {
        double[] sorted = values.clone(); Arrays.sort(sorted); return (sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2]) / 2;
    }

    private static SimpleFramebuffer framebuffer(int width, int height) {
        SimpleFramebuffer target = ClientGpu.framebuffer("phaze-hud-blur-test", width, height, false);
        TARGETS.put(target.getColorAttachment(), target); return target;
    }

    private static void pattern(Framebuffer target, int revision) {
        byte[] pixels = new byte[target.textureWidth * target.textureHeight * 4];
        for (int y = 0; y < target.textureHeight; y++) for (int x = 0; x < target.textureWidth; x++) {
            int index = (y * target.textureWidth + x) * 4;
            pixels[index] = (byte) ((x * 13 + y * 7 + revision * 47) & 255);
            pixels[index + 1] = (byte) (((x / 3 + y / 5 + revision) & 1) * 255);
            pixels[index + 2] = (byte) ((y * 23 + revision * 71) & 255);
            pixels[index + 3] = (byte) 255;
        }
        ClientGpu.uploadRgba(target, pixels);
    }

    private static void poison(Framebuffer target) {
        RenderSystem.disableScissor();
        ClientGpu.clear(target, 0xFFFF00FF);
    }

    private static byte[] read(Framebuffer target) {
        return ClientGpu.readRgba(target);
    }

    private void compare(byte[] expected, byte[] actual, int width, HudBlurPlanner.Rect rect, int tolerance, String label) {
        for (int y = rect.y(); y < rect.y() + rect.height(); y++) for (int x = rect.x(); x < rect.x() + rect.width(); x++) {
            for (int channel = 0; channel < 4; channel++) {
                int index = (y * width + x) * 4 + channel;
                int difference = Math.abs((expected[index] & 255) - (actual[index] & 255));
                largestDifference = Math.max(largestDifference, difference);
                check(difference <= tolerance, label + " at " + x + "," + y + ": " + difference);
            }
        }
    }

    private void check(boolean condition, String message) { checks++; if (!condition) throw new AssertionError(message); }
    private static Field field(String name) throws Exception { Field field = Blur.class.getDeclaredField(name); field.setAccessible(true); return field; }
    private static Object get(Object owner, String name) throws Exception {
        Field field = (owner instanceof Class<?> type ? type : owner.getClass()).getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }
    private static void set(Object owner, String name, Object value) throws Exception {
        Field field = (owner instanceof Class<?> type ? type : owner.getClass()).getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }
    private static Method method(Object owner, String name, Class<?>... parameters) throws Exception {
        Method method = owner.getClass().getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }
    private static Method method(String name, Class<?>... parameters) throws Exception {
        Method method = Blur.class.getDeclaredMethod(name, parameters); method.setAccessible(true); return method;
    }
}
