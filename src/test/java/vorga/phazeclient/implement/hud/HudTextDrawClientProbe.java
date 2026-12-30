package vorga.phazeclient.implement.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import vorga.phazeclient.api.system.draw.GuiProjection;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.hud.HudBuffer;
import net.minecraft.client.render.VertexConsumerProvider;
import vorga.phazeclient.testsupport.ClientGpu;

import java.util.ArrayList;
import java.util.Arrays;

public final class HudTextDrawClientProbe {
    private HudTextDrawClientProbe() {}

    public static void verify(MinecraftClient client) {
        int scale = (int) client.getWindow().getScaleFactor();
        var target = ClientGpu.framebuffer("hud-ordered-labels", 128 * scale, 80 * scale, true);
        byte[] reference = null;
        OrderedText firstLayout = null;
        HudTextDraw.invalidateWidths();
        try (GuiProjection.TargetSize ignored = GuiProjection.targetSize(128, 80)) {
            GuiProjection.begin();
            try {
                nativeObserverControl(client, target);
                for (int pass = 0; pass < 13; pass++) {
                    // Initial reference, two replays, then fresh reference/replay pairs for each changed scene.
                    boolean cached = pass == 1 || (pass > 0 && pass % 2 == 0);
                    int variant = Math.max(0, (pass - 1) / 2);
                    target.setClearColor(0, 0, 0, 0);
                    target.clear();
                    var context = ClientGpu.gameContext(client);
                    try (HudCapture capture = HudCapture.begin(target)) {
                        var matches = new ArrayList<OrderedText>();
                        scene(context, client, capture, cached, variant, matches);
                        if (cached) {
                            if (matches.size() != 1 || pass == 2 && matches.getFirst() != firstLayout)
                                throw new AssertionError("HUD layout pass " + pass + ", matching submissions " + matches.size());
                            var current = matches.getFirst();
                            if (pass == 1) firstLayout = current;
                            if (current != HudTextDraw.orderedText(client.textRenderer, "Скорость 121"))
                                throw new AssertionError("Native ordering must be reused across pose, clip and color changes");
                            if (firstLayout != null && current != firstLayout)
                                throw new AssertionError("Color-independent native glyph stream was rebuilt");
                        }
                        context.draw();
                        capture.commit();
                    }
                    byte[] pixels = ClientGpu.readRgba(target);
                    if (!cached) {
                        reference = pixels;
                        // Only the translated labels occupy the bottom half of the framebuffer (GL origin is bottom-left).
                        boolean visible = false;
                        for (int i = 3; i < pixels.length / 2; i += 4) visible |= pixels[i] != 0;
                        if (!visible) {
                            saveEmptyReference(client, target.textureWidth, target.textureHeight, pass, variant, scale, pixels);
                            throw new AssertionError("Empty vanilla HUD text reference");
                        }
                    } else {
                        int mismatch = Arrays.mismatch(reference, pixels);
                        if (mismatch >= 0) {
                            saveMismatch(client.runDirectory.toPath(), target.textureWidth, target.textureHeight,
                                    pass, mismatch, reference, pixels);
                            throw new AssertionError("HUD label pass " + pass + " differs at byte " + mismatch);
                        }
                    }
                }
            } finally { GuiProjection.end(); }
        } finally {
            target.delete();
            HudTextDraw.invalidateWidths();
        }
        System.out.println("HUD label ordering matches vanilla RGBA on replay, motion, clipping and color changes");
    }

    /** Failure-only CPU diagnostics. Snapshots are Java caches after capture close, never GL queries. */
    private static void saveEmptyReference(MinecraftClient client, int width, int height, int pass, int variant,
                                           int scale, byte[] pixels) {
        try {
            var metadata = new com.google.gson.JsonObject();
            metadata.addProperty("kind", "empty-reference");
            metadata.addProperty("format", "RGBA8");
            metadata.addProperty("rawOrigin", "lower-left");
            metadata.addProperty("pngOrigin", "top-left, rows flipped from raw");
            metadata.addProperty("width", width);
            metadata.addProperty("height", height);
            metadata.addProperty("pass", pass);
            metadata.addProperty("variant", variant);
            metadata.addProperty("scale", scale);
            metadata.addProperty("cached", false);
            metadata.addProperty("sampledAlphaByteStart", 3);
            metadata.addProperty("sampledAlphaByteEndExclusive", pixels.length / 2);
            metadata.addProperty("snapshotTiming", "after readRgba and HudCapture.close; before GuiProjection.end; clip cache is NOT draw-time GL state");
            metadata.addProperty("targetGuiWidthHint", GuiProjection.width(-1));
            metadata.addProperty("targetGuiHeightHint", GuiProjection.height(-1));
            metadata.add("projectionColumnMajor", new com.google.gson.Gson().toJsonTree(
                    RenderSystem.getProjectionMatrix().get(new float[16])));
            metadata.add("modelViewColumnMajor", new com.google.gson.Gson().toJsonTree(
                    RenderSystem.getModelViewStack().get(new float[16])));
            metadata.addProperty("postCaptureClipCacheEnabled", vorga.phazeclient.api.system.shape.batched.GuiClipState.isEnabled());
            metadata.add("postCaptureClipCacheBox", new com.google.gson.Gson().toJsonTree(new int[]{
                    vorga.phazeclient.api.system.shape.batched.GuiClipState.boxX(),
                    vorga.phazeclient.api.system.shape.batched.GuiClipState.boxY(),
                    vorga.phazeclient.api.system.shape.batched.GuiClipState.boxWidth(),
                    vorga.phazeclient.api.system.shape.batched.GuiClipState.boxHeight()}));
            metadata.addProperty("sceneTranslatedScissorEnabled", variant > 0);
            metadata.add("sceneTranslatedScissorLogicalBounds", new com.google.gson.Gson().toJsonTree(
                    new int[]{34 + variant, 38, 98, 78}));
            int alphaPixels = 0, sampledAlphaPixels = 0;
            for (int i = 3; i < pixels.length; i += 4) if (pixels[i] != 0) {
                alphaPixels++;
                if (i < pixels.length / 2) sampledAlphaPixels++;
            }
            metadata.addProperty("nonzeroAlphaPixels", alphaPixels);
            metadata.addProperty("sampledNonzeroAlphaPixels", sampledAlphaPixels);
            metadata.addProperty("referenceBytes", pixels.length);
            metadata.addProperty("referenceSha256", java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(pixels)));
            var parent = client.runDirectory.toPath().resolve("diagnostics/hud-ordered-labels");
            java.nio.file.Files.createDirectories(parent);
            var output = java.nio.file.Files.createTempDirectory(parent, "empty-pass-" + pass + "-");
            java.nio.file.Files.write(output.resolve("reference.rgba"), pixels, java.nio.file.StandardOpenOption.CREATE_NEW);
            java.nio.file.Files.writeString(output.resolve("metadata.json"), metadata.toString() + "\n",
                    java.nio.charset.StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW);
            writeMismatchPng(output.resolve("reference.png"), width, height, pixels);
            System.out.println("HUD empty reference diagnostics: " + output.toAbsolutePath());
        } catch (Throwable failure) {
            System.err.println("HUD empty reference diagnostics failed: " + failure);
        }
    }

    /** Failure-only CPU diagnostics of the arrays already compared; never reads or changes GL state. */
    private static void saveMismatch(java.nio.file.Path sandbox, int width, int height, int pass, int mismatch,
                                     byte[] reference, byte[] current) {
        try {
            var parent = sandbox.resolve("diagnostics/hud-ordered-labels");
            java.nio.file.Files.createDirectories(parent);
            var output = java.nio.file.Files.createTempDirectory(parent, "pass-" + pass + "-");
            java.nio.file.Files.write(output.resolve("reference.rgba"), reference, java.nio.file.StandardOpenOption.CREATE_NEW);
            java.nio.file.Files.write(output.resolve("current.rgba"), current, java.nio.file.StandardOpenOption.CREATE_NEW);
            int pixel = mismatch / 4;
            var metadata = new com.google.gson.JsonObject();
            metadata.addProperty("format", "RGBA8");
            metadata.addProperty("rawOrigin", "lower-left");
            metadata.addProperty("pngOrigin", "top-left, rows flipped from raw");
            metadata.addProperty("width", width);
            metadata.addProperty("height", height);
            metadata.addProperty("pass", pass);
            metadata.addProperty("mismatchByte", mismatch);
            metadata.addProperty("pixelX", pixel % width);
            metadata.addProperty("pixelYLowerLeft", pixel / width);
            metadata.addProperty("pixelYTopLeft", height - 1 - pixel / width);
            metadata.addProperty("channelRGBA", mismatch % 4);
            metadata.addProperty("referenceValue", mismatch < reference.length ? reference[mismatch] & 255 : -1);
            metadata.addProperty("currentValue", mismatch < current.length ? current[mismatch] & 255 : -1);
            metadata.addProperty("referenceBytes", reference.length);
            metadata.addProperty("currentBytes", current.length);
            metadata.addProperty("referenceSha256", java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(reference)));
            metadata.addProperty("currentSha256", java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(current)));
            java.nio.file.Files.writeString(output.resolve("metadata.json"), metadata.toString() + "\n",
                    java.nio.charset.StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW);
            writeMismatchPng(output.resolve("reference.png"), width, height, reference);
            writeMismatchPng(output.resolve("current.png"), width, height, current);
            System.out.println("HUD label mismatch diagnostics: " + output.toAbsolutePath());
        } catch (Throwable failure) {
            // Diagnostic IO must not replace the original exact-pixel AssertionError below the caller.
            System.err.println("HUD label mismatch diagnostics failed: " + failure);
        }
    }

    private static void writeMismatchPng(java.nio.file.Path path, int width, int height, byte[] rgba)
            throws java.io.IOException {
        var image = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int i = (y * width + x) * 4;
            int argb = (rgba[i + 3] & 255) << 24 | (rgba[i] & 255) << 16
                    | (rgba[i + 1] & 255) << 8 | rgba[i + 2] & 255;
            image.setRGB(x, height - 1 - y, argb);
        }
        if (!javax.imageio.ImageIO.write(image, "PNG", path.toFile()))
            throw new java.io.IOException("No PNG writer");
    }


    private static NativeSubmission recording;

    private static final class NativeSubmission implements AutoCloseable {
        final NativeSubmission previous;
        final DrawContext expectedContext;
        final HudCapture expectedOwner;
        final OrderedText expectedText;
        final int expectedTarget;
        int submissions, routes;
        DrawContext currentContext, routedContext;
        HudCapture routedOwner;
        VertexConsumerProvider.Immediate original, routed;
        int routedTarget;
        boolean valid = true, closed;

        NativeSubmission(DrawContext context, HudCapture owner, OrderedText text) {
            expectedContext = java.util.Objects.requireNonNull(context);
            expectedOwner = java.util.Objects.requireNonNull(owner);
            expectedText = java.util.Objects.requireNonNull(text, "Native ordered-label fast path unavailable");
            expectedTarget = HudBuffer.activeCaptureTarget;
            previous = recording;
            recording = this;
        }

        @Override public void close() {
            if (!closed) {
                recording = previous;
                closed = true;
            }
        }
    }

    /** Observes the real production routing return; never calls or creates a route. */
    public static void nativeRoute(HudCapture owner, DrawContext context,
                                   VertexConsumerProvider.Immediate original,
                                   VertexConsumerProvider.Immediate routed) {
        NativeSubmission scope = recording;
        if (scope == null || context != scope.expectedContext) return;
        scope.routes++;
        scope.routedContext = context;
        scope.routedOwner = owner;
        scope.original = original;
        scope.routed = routed;
        scope.routedTarget = HudBuffer.activeCaptureTarget;
    }

    /** Called only after the actual native OrderedText TextRenderer invocation succeeds. */
    public static void nativeText(DrawContext context, OrderedText text, VertexConsumerProvider consumers) {
        NativeSubmission scope = recording;
        if (scope == null || context != scope.expectedContext) return;
        scope.submissions++;
        scope.valid &= text == scope.expectedText && scope.routes == 1
                && scope.routedContext == context && scope.routedOwner == scope.expectedOwner
                && scope.expectedTarget >= 0 && scope.routedTarget == scope.expectedTarget
                && HudBuffer.activeCaptureTarget == scope.expectedTarget && !scope.expectedOwner.isClosed()
                && scope.original == context.vertexConsumers && scope.routed != scope.original
                && consumers == scope.routed;
        scope.currentContext = scope.valid ? context : null;
    }

    private static void nativeObserverControl(MinecraftClient client, net.minecraft.client.gl.Framebuffer target) {
        target.setClearColor(0, 0, 0, 0);
        target.clear();
        var context = ClientGpu.gameContext(client);
        OrderedText text = net.minecraft.text.Text.literal("Native ordered observer control").asOrderedText();
        try (HudCapture capture = HudCapture.begin(target)) {
            try (NativeSubmission control = new NativeSubmission(context, capture, text)) {
                context.drawText(client.textRenderer, text, 1, 1, -1, false);
                if (control.submissions != 1 || control.currentContext != context)
                    throw new AssertionError("Native OrderedText observer positive control missed exact capture routing");
            }
            context.draw();
            capture.commit();
        }
        // The original first pass clears the control pixels before rendering its reference.
    }

    private static void scene(DrawContext context, MinecraftClient client, HudCapture capture, boolean cached, int variant,
                              ArrayList<OrderedText> matches) {
        String text = "Скорость 120";
        if (cached) {
            try (NativeSubmission submission = new NativeSubmission(context, capture,
                    HudTextDraw.orderedText(client.textRenderer, text))) {
                int before = submission.submissions;
                HudTextDraw.renderHudTextColoredWithAlpha(context, client, text, 8.4f, 7.6f, 8, true, 0x59C6EE, 213);
                if (submission.submissions != before + 1 || submission.currentContext != context)
                    throw new AssertionError("Ordered label missed native submission/capture routing. Draws="
                            + (submission.submissions - before) + ", current context=" + (submission.currentContext == context));
            }
        } else context.drawText(client.textRenderer, text, 8, 8, 0xD559C6EE, true);
        context.fill(10, 12, 64, 15, 0xAB341EBA);
        context.enableScissor(16, 10, 75, 41);
        try {
            if (cached) HudTextDraw.renderHudTextColoredWithAlpha(context, client, text, 6.25f, 11.5f, 12, false, 0xFFD152, 179);
            else {
                context.getMatrices().push();
                try {
                    context.getMatrices().translate(6.25f, 11.5f, 0);
                    context.getMatrices().scale(1.5f, 1.5f, 1);
                    context.drawText(client.textRenderer, text, 0, 0, 0xB3FFD152, false);
                } finally { context.getMatrices().pop(); }
            }
        } finally { context.disableScissor(); }
        if (variant > 0) context.enableScissor(34 + variant, 38, 98, 78);
        context.getMatrices().push();
        try {
            context.getMatrices().translate(19.25f + 3 * variant, 35.75f, 0);
            float zoom = variant == 0 ? 0.875f : 1.125f;
            context.getMatrices().scale(zoom, zoom, 1);
            int tint = switch (variant) {
                case 2 -> 0xFFBA579A;
                case 4 -> 0x992675A3;
                case 5 -> 0x5F9026A3;
                default -> 0xFFAAF57D;
            };
            for (String label : new String[]{text, "Скорость 121", "FPS 120 שלום", "§aFPS 120"}) {
                if (cached) HudTextDraw.renderHudTextColoredWithAlpha(context, client, label, 3, 1, 8, true, tint, tint >>> 24);
                else context.drawText(client.textRenderer, label, 3, 1, tint, true);
                context.getMatrices().translate(0, 11, 0);
            }
            // Disabling the scissor submits and clears the queue. Inspect while its layer is still active.
            if (cached) {
                var ordered = HudTextDraw.orderedText(client.textRenderer, "Скорость 121");
                if (ordered == null) throw new AssertionError("Native ordered-label fast path unavailable");
                matches.add(ordered);
            }
        } finally {
            context.getMatrices().pop();
            if (variant > 0) context.disableScissor();
        }
    }
}
