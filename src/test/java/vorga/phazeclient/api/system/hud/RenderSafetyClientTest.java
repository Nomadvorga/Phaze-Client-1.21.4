package vorga.phazeclient.api.system.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import vorga.phazeclient.api.system.hud.BatchedHudBuffer;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.testsupport.ClientGpu;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.util.Arrays;
import java.util.Objects;

public final class RenderSafetyClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitFor(client -> client.getOverlay() == null);
        context.runOnClient(client -> {
            HudRenderLifecycle.cleanup();
            try (Render2DState original = Render2DState.capture()) {
                SimpleFramebuffer draw = ClientGpu.framebuffer("safety-draw", 48, 48, true);
                SimpleFramebuffer read = ClientGpu.framebuffer("safety-read", 32, 32, true);
                HudBuffer nested = new HudBuffer();
                HudBuffer grandchild = new HudBuffer();
                Matrix4f savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
                ProjectionType savedProjectionType = RenderSystem.getProjectionType();
                try {
                    RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, 48, 48, 0, -1000, 1000), ProjectionType.ORTHOGRAPHIC);
                    RenderSystem.getModelViewStack().set(new Matrix4f().translation(3.0F, 4.0F, 0.0F).scale(0.5F, 0.75F, 1.0F));
                    GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, draw.fbo);
                    GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, read.fbo);
                    GlStateManager._viewport(3, 4, 25, 26);
                    RenderSystem.enableScissor(5, 6, 9, 10);
                    GlStateManager._scissorBox(5, 6, 9, 10);
                    GlStateManager._enableScissorTest();
                    GlStateManager._colorMask(false, true, false, true);
                    GlStateManager._depthMask(false);
                    GlStateManager._disableDepthTest();
                    GlStateManager._disableCull();
                    GlStateManager._enableBlend();
                    GlStateManager._blendFuncSeparate(GL11C.GL_ONE, GL11C.GL_ZERO, GL11C.GL_ZERO, GL11C.GL_ONE);
                    BatchedRectangle.restoreRenderTargetFbHeight(48);
                    Snapshot expected = Snapshot.read();

                    RuntimeException injected = new RuntimeException("injected capture render failure");
                    try (HudCapture capture = BatchedHudBuffer.INSTANCE.openCapture()) {
                        check(capture != null, "capture ready");
                        check(BatchedHudBuffer.INSTANCE.getActiveCaptureFramebuffer() != null, "batch redirect active");
                        check(client.getFramebuffer() == HudBuffer.getActiveCaptureFramebuffer(), "client getter redirects to the batch");
                        check(BatchedHudBuffer.INSTANCE.getRealMainFramebuffer() != client.getFramebuffer(), "clean blur source is separate from capture pixels");
                        check(!GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST), "full clear ignores old scissor");
                        throw injected;
                    } catch (RuntimeException failure) {
                        check(failure == injected, "original failure preserved");
                    }
                    expected.assertCurrent("abort");
                    check(!BatchedHudBuffer.INSTANCE.hasContent(), "partial capture is never cached");
                    check(HudBuffer.activeCaptureTarget == -1, "abort restores capture sentinel");
                    check(BatchedRectangle.getRenderTargetFbHeight() == 48, "abort restores parent height");

                    try (HudCapture batch = BatchedHudBuffer.INSTANCE.openCapture()) {
                        check(batch != null, "second capture ready after failure");
                        int parent = HudBuffer.activeCaptureTarget;
                        var parentFramebuffer = client.getFramebuffer();
                        float parentHeight = BatchedRectangle.getRenderTargetFbHeight();
                        Snapshot parentState = Snapshot.read();
                        try (HudCapture child = nested.openCapture()) {
                            check(child != null, "nested capture ready");
                            check(HudBuffer.getActiveCaptureFramebuffer() != parentFramebuffer, "child owns its target");
                            check(BatchedHudBuffer.INSTANCE.getActiveCaptureFramebuffer() == null, "unrelated per-HUD target cannot redirect to global batch FBO");
                            var childFramebuffer = client.getFramebuffer();
                            check(childFramebuffer == HudBuffer.getActiveCaptureFramebuffer() && childFramebuffer != parentFramebuffer,
                                    "client getter follows the child instead of rebinding main or batch");
                            try (HudCapture inner = grandchild.openCapture()) {
                                check(inner != null && client.getFramebuffer() != childFramebuffer, "third level redirects to the innermost target");
                                throw injected;
                            } catch (RuntimeException failure) {
                                check(failure == injected, "nested capture preserves the original exception");
                            }
                            check(client.getFramebuffer() == childFramebuffer, "grandchild abort restores the child framebuffer reference");
                            check(!grandchild.hasContent(), "failed grandchild is not published");
                            child.commit();
                        }
                        parentState.assertCurrent("nested close");
                        check(HudBuffer.activeCaptureTarget == parent, "nested close restores parent redirect");
                        check(client.getFramebuffer() == parentFramebuffer, "nested close restores the parent client getter");
                        check(BatchedRectangle.getRenderTargetFbHeight() == parentHeight, "nested close restores parent height");
                        batch.commit();
                    }
                    expected.assertCurrent("commit");
                    check(BatchedHudBuffer.INSTANCE.hasContent(), "completed capture published");
                    BatchedHudBuffer.INSTANCE.blit();
                    expected.assertCurrent("blit");

                    BatchedRectangle.beginScope();
                    try {
                        throw injected;
                    } catch (RuntimeException failure) {
                        check(failure == injected, "batch failure propagated");
                    } finally {
                        BatchedRectangle.endScope();
                    }
                    check(!BatchedRectangle.isBatching(), "batch scope unwound");
                    expected.assertCurrent("batch scope");
                    BufferBuilder builder = Render2DBuffers.begin(VertexFormats.POSITION);
                    builder.vertex(0, 0, 0); builder.vertex(0, 1, 0); builder.vertex(1, 1, 0); builder.vertex(1, 0, 0);
                    try (BuiltBuffer built = builder.end()) { check(built.getDrawParameters().vertexCount() == 4, "tessellator usable after capture failure"); }

                    HudRenderLifecycle.cleanup();
                    try (HudCapture batch = BatchedHudBuffer.INSTANCE.openCapture();
                         HudCapture child = nested.openCapture();
                         HudCapture inner = grandchild.openCapture()) {
                        check(batch != null && child != null && inner != null, "lifecycle interrupt has three live scopes");
                        HudRenderLifecycle.cleanup();
                        check(HudBuffer.getActiveCaptureFramebuffer() == null && BatchedHudBuffer.INSTANCE.getRealMainFramebuffer() == null,
                                "interrupted lifecycle clears every framebuffer reference");
                        expected.assertCurrent("interrupted lifecycle");
                    }
                    HudRenderLifecycle.cleanup();
                    check(HudBuffer.activeCaptureTarget == -1, "repeated lifecycle clears redirect");
                    check(BatchedRectangle.getRenderTargetFbHeight() == -1, "lifecycle clears height override");
                    check(!BatchedHudBuffer.INSTANCE.hasContent() && !nested.hasContent(), "lifecycle invalidates all HUD caches");
                } finally {
                    nested.cleanup();
                    grandchild.cleanup();
                    BatchedHudBuffer.INSTANCE.cleanup();
                    BatchedRectangle.restoreRenderTargetFbHeight(-1);
                    if (savedProjection != null) RenderSystem.setProjectionMatrix(savedProjection, savedProjectionType);
                    draw.delete();
                    read.delete();
                }
            }
        });
        System.out.println("HUD/2D GL render safety checks passed");
    }

    record Snapshot(int draw, int readTarget, int[] viewport, int[] scissorBox, boolean scissor,
                            boolean depth, boolean depthMask, boolean cull, boolean blend,
                            int srcRgb, int dstRgb, int srcAlpha, int dstAlpha, int program,
                            byte[] colorMask, Matrix4f projection, ProjectionType projectionType,
                            Matrix4f modelView, Object fog, org.joml.Vector3f[] lights) {
        static Snapshot read() {
            int[] viewport = new int[4], box = new int[4];
            GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
            GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX, box);
            byte[] mask = new byte[4];
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var buffer = stack.malloc(4);
                GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, buffer);
                buffer.get(mask);
            }
            return new Snapshot(GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING), GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING),
                    viewport, box, GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST), GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST),
                    GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK), GL11C.glIsEnabled(GL11C.GL_CULL_FACE),
                    GL11C.glIsEnabled(GL11C.GL_BLEND), GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB),
                    GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB), GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA),
                    GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA), GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM),
                    mask, new Matrix4f(RenderSystem.getProjectionMatrix()), RenderSystem.getProjectionType(),
                    new Matrix4f(RenderSystem.getModelViewMatrix()), RenderSystem.getShaderFog(), shaderLights());
        }

        void assertCurrent(String stage) {
            Snapshot actual = read();
            check(draw == actual.draw && readTarget == actual.readTarget, stage + " restores independent read/draw targets");
            check(Arrays.equals(viewport, actual.viewport) && Arrays.equals(scissorBox, actual.scissorBox)
                            && scissor == actual.scissor, stage + " restores viewport and scissor state");
            check(depth == actual.depth && depthMask == actual.depthMask && cull == actual.cull && blend == actual.blend
                            && srcRgb == actual.srcRgb && dstRgb == actual.dstRgb && srcAlpha == actual.srcAlpha
                            && dstAlpha == actual.dstAlpha && program == actual.program && Arrays.equals(colorMask, actual.colorMask),
                    stage + " restores depth/cull/blend factors, active program and channel masks");
            assertCacheCoherent(stage);
            check(Objects.equals(projection, actual.projection) && projectionType == actual.projectionType
                            && modelView.equals(actual.modelView),
                    stage + " restores projection and model-view");
            check(Objects.equals(fog, actual.fog) && Arrays.equals(lights, actual.lights),
                    stage + " restores fog and light uniforms");
        }
    }

    private static org.joml.Vector3f[] shaderLights() {
        org.joml.Vector3f[] values = (org.joml.Vector3f[]) member(null, RenderSystem.class, "shaderLightDirections");
        return Arrays.stream(values).map(v -> v == null ? null : new org.joml.Vector3f(v)).toArray(org.joml.Vector3f[]::new);
    }

    private static void assertCacheCoherent(String stage) {
        Object blend = cached("BLEND"), depth = cached("DEPTH"), cull = cached("CULL"), mask = cached("COLOR_MASK");
        check(capability(blend) == GL11C.glIsEnabled(GL11C.GL_BLEND)
                        && capability(depth) == GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST)
                        && capability(cull) == GL11C.glIsEnabled(GL11C.GL_CULL_FACE),
                stage + " keeps GlStateManager's enable cache equal to GL");
        check((boolean) member(depth, "mask") == GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK),
                stage + " keeps the cached depth mask equal to GL");
        check((int) member(blend, "srcFactorRGB") == GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB)
                        && (int) member(blend, "dstFactorRGB") == GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB)
                        && (int) member(blend, "srcFactorAlpha") == GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA)
                        && (int) member(blend, "dstFactorAlpha") == GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA),
                stage + " keeps cached blend factors equal to GL");
        byte[] hardware = new byte[4];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var buffer = stack.malloc(4);
            GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, buffer);
            buffer.get(hardware);
        }
        check((boolean) member(mask, "red") == (hardware[0] != 0) && (boolean) member(mask, "green") == (hardware[1] != 0)
                        && (boolean) member(mask, "blue") == (hardware[2] != 0) && (boolean) member(mask, "alpha") == (hardware[3] != 0),
                stage + " keeps the cached colour mask equal to GL");
    }

    private static Object cached(String name) {
        return member(null, GlStateManager.class, name);
    }

    private static boolean capability(Object state) {
        return (boolean) member(member(state, "capState"), "state");
    }

    private static Object member(Object owner, String name) {
        return member(owner, owner.getClass(), name);
    }

    private static Object member(Object owner, Class<?> type, String name) {
        try {
            var field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect GlStateManager." + name, failure);
        }
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
