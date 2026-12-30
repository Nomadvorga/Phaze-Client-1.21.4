package vorga.phazeclient.implement.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import vorga.phazeclient.api.system.hud.HudCapture;
import vorga.phazeclient.api.system.render.FramebufferDisposal;
import vorga.phazeclient.testsupport.ClientGpu;

import java.util.ArrayList;
import java.util.Arrays;

/** Exercises the actual production raster and unchanged native MAIN_TARGET layer, without retargeting either. */
public final class CosmeticTargetOwnershipClientTest implements FabricClientGameTest {
    private static final int SIZE = 128;
    private static final Identifier TEXTURE = Identifier.of("phaze", "test/cosmetic-target-ownership");
    private final ArrayList<String> failures = new ArrayList<>();
    private int checks;

    @Override public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> verify(client));
    }

    private void verify(MinecraftClient client) {
        check(!HudCapture.isActive(), "probe starts outside parent capture");
        Framebuffer main = client.getFramebuffer();
        byte[] mainPixels = ClientGpu.readRgba(main);
        SimpleFramebuffer parent = null;
        boolean registered = false;
        try (CosmeticGpuScope caller = CosmeticGpuScope.capture();
             CosmeticRenderTarget own = new CosmeticRenderTarget(SIZE, SIZE);
             CosmeticRenderTarget inner = new CosmeticRenderTarget(SIZE, SIZE);
             BufferAllocator allocator = new BufferAllocator(1 << 20)) {
            parent = ClientGpu.framebuffer("cosmetic ownership parent", SIZE, SIZE, true);
            ClientGpu.clear(parent, 0xFF315779);
            byte[] parentPixels = ClientGpu.readRgba(parent);
            NativeImageBackedTexture texture = new NativeImageBackedTexture(1, 1, false);
            texture.getImage().setColorArgb(0, 0, 0xFFFFFFFF);
            client.getTextureManager().registerTexture(TEXTURE, texture);
            registered = true;
            texture.upload();
            ModelData data = new ModelData();
            data.getRoot().addChild("cube", ModelPartBuilder.create().uv(0, 0)
                    .cuboid(-8, -8, -8, 16, 16, 16), ModelTransform.NONE);
            ModelPart cube = TexturedModelData.of(data, 1, 1).createModel();

            int beforeDraw = drawBinding(), beforeRead = readBinding();
            own.raster(0, 0, SIZE, SIZE, () -> draw(client, own, cube, allocator, "outside"));
            positive(own, "outside");
            unchanged(main, mainPixels, "outside preserves actual main pixels");
            unchanged(parent, parentPixels, "outside preserves unrelated parent pixels");
            check(client.getFramebuffer() == main, "outside logical main restored");
            bindings(beforeDraw, beforeRead, "outside physical bindings restored");
            ClientGpu.uploadRgba(main, mainPixels);

            try (HudCapture capture = HudCapture.begin(parent)) {
                check(client.getFramebuffer() == parent, "real parent capture routes native main");
                int parentDraw = drawBinding(), parentRead = readBinding();
                own.raster(0, 0, SIZE, SIZE, () -> draw(client, own, cube, allocator, "parent"));
                positive(own, "parent");
                unchanged(parent, parentPixels, "own raster preserves parent pixels");
                unchanged(main, mainPixels, "parent raster preserves actual main pixels");
                check(client.getFramebuffer() == parent, "parent logical owner restored");
                bindings(parentDraw, parentRead, "parent physical bindings restored");
                capture.commit();
            }
            check(client.getFramebuffer() == main, "parent capture closes to original main");
            ClientGpu.uploadRgba(main, mainPixels);
            ClientGpu.uploadRgba(parent, parentPixels);

            own.raster(0, 0, SIZE, SIZE, () -> {
                draw(client, own, cube, allocator, "outer");
                byte[] outerPixels = ClientGpu.readRgba(own.framebuffer);
                int outerDraw = drawBinding(), outerRead = readBinding();
                inner.raster(0, 0, SIZE, SIZE, () -> draw(client, inner, cube, allocator, "nested"));
                positive(inner, "nested");
                unchanged(own.framebuffer, outerPixels, "nested raster preserves outer pixels");
                check(client.getFramebuffer() == own.framebuffer, "nested restores outer logical owner");
                bindings(outerDraw, outerRead, "nested restores outer physical bindings");
            });
            positive(own, "outer");
            unchanged(main, mainPixels, "nested raster preserves actual main pixels");
            check(client.getFramebuffer() == main, "nested closes to original main");
            ClientGpu.uploadRgba(main, mainPixels);

            RuntimeException innerFailure = new RuntimeException("owned inner sentinel");
            RuntimeException outerFailure = new RuntimeException("owned outer sentinel");
            try (HudCapture capture = HudCapture.begin(parent)) {
                int parentDraw = drawBinding(), parentRead = readBinding();
                try {
                    own.raster(0, 0, SIZE, SIZE, () -> {
                        draw(client, own, cube, allocator, "throw outer");
                        byte[] outerPixels = ClientGpu.readRgba(own.framebuffer);
                        int outerDraw = drawBinding(), outerRead = readBinding();
                        try {
                            inner.raster(0, 0, SIZE, SIZE, () -> {
                                draw(client, inner, cube, allocator, "throw inner");
                                throw innerFailure;
                            });
                            check(false, "inner callback throws");
                        } catch (RuntimeException actual) {
                            check(actual == innerFailure, "inner exception identity preserved");
                        }
                        positive(inner, "throw inner");
                        unchanged(own.framebuffer, outerPixels, "throw inner preserves outer pixels");
                        check(client.getFramebuffer() == own.framebuffer, "throw inner restores outer logical owner");
                        bindings(outerDraw, outerRead, "throw inner restores outer physical bindings");
                        throw outerFailure;
                    });
                    check(false, "outer callback throws");
                } catch (RuntimeException actual) {
                    check(actual == outerFailure, "outer exception identity preserved");
                }
                positive(own, "throw outer");
                unchanged(parent, parentPixels, "throw outer preserves parent pixels");
                unchanged(main, mainPixels, "throw outer preserves actual main pixels");
                check(client.getFramebuffer() == parent, "throw outer restores parent logical owner");
                bindings(parentDraw, parentRead, "throw outer restores parent physical bindings");
                capture.commit();
            }
            check(client.getFramebuffer() == main, "exceptional capture closes to original main");
        } finally {
            // The intentionally failing pre-fix control must not leave modified main pixels behind.
            ClientGpu.uploadRgba(main, mainPixels);
            if (registered) client.getTextureManager().destroyTexture(TEXTURE);
            if (parent != null) FramebufferDisposal.delete(parent);
        }
        if (!failures.isEmpty()) throw new AssertionError("Cosmetic target ownership: " + failures);
        System.out.println("Cosmetic production target ownership GPU checks passed: " + checks);
    }

    private void draw(MinecraftClient client, CosmeticRenderTarget target, ModelPart cube,
                      BufferAllocator allocator, String label) {
        check(client.getFramebuffer() == target.framebuffer, label + " native logical target is own raster");
        MatrixStack matrices = new MatrixStack();
        matrices.translate(SIZE * .5f, SIZE * .5f, 0);
        matrices.scale(60, 60, -60);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-12));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(24));
        VertexConsumerProvider.Immediate consumers = VertexConsumerProvider.immediate(allocator);
        cube.render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)),
                0x00F000F0, OverlayTexture.DEFAULT_UV, -1);
        consumers.draw();
    }

    private void positive(CosmeticRenderTarget target, String label) {
        byte[] pixels = ClientGpu.readRgba(target.framebuffer);
        int visible = 0;
        for (int i = 3; i < pixels.length; i += 4) if ((pixels[i] & 255) > 100) visible++;
        System.out.println("COSMETIC_TARGET_PIXELS case=" + label + " visible=" + visible);
        check(visible > 1000, label + " actual native raster has >1000 positive pixels: " + visible);
    }
    private void unchanged(Framebuffer target, byte[] expected, String label) {
        check(Arrays.equals(expected, ClientGpu.readRgba(target)), label);
    }
    private static int drawBinding() { return GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING); }
    private static int readBinding() { return GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING); }
    private void bindings(int draw, int read, String label) {
        check(drawBinding() == draw && readBinding() == read, label);
    }
    private void check(boolean condition, String label) {
        checks++;
        if (!condition) { failures.add(label); System.out.println("COSMETIC_TARGET_FAILURE " + label); }
    }
}
