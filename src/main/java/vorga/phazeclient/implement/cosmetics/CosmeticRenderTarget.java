package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import vorga.phazeclient.mixins.CosmeticsRenderSystemAccessor;
import vorga.phazeclient.api.system.render.FramebufferDisposal;
import org.lwjgl.opengl.*;

/** Version-native offscreen target. Every raster restores the caller's framebuffer, clip and projection. */
final class CosmeticRenderTarget implements AutoCloseable {
    private static final ShaderProgramKey COMPOSITE = new ShaderProgramKey(Identifier.of("phaze", "core/cosmetic_preview"),
            VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);
    private static CosmeticRenderTarget active;

    static Framebuffer activeFramebuffer() { return active == null ? null : active.framebuffer; }

    final SimpleFramebuffer framebuffer;
    CosmeticRenderTarget(int width, int height) {
        this(width, height, GL11C.GL_LINEAR);
    }
    CosmeticRenderTarget(int width, int height, int filter) {
        try (State ignored = new State()) {
            framebuffer = new SimpleFramebuffer(width, height, true);
            framebuffer.setClearColor(0, 0, 0, 0);
            framebuffer.setTexFilter(filter);
        }
    }
    void raster(float left, float top, float right, float bottom, Runnable draw) {
        try (State ignored = new State()) {
            CosmeticRenderTarget previous = active;
            active = this;
            try {
            framebuffer.beginWrite(true);
            CosmeticGuiElementRenderer.rasteriseUnclipped(() -> {
                RenderSystem.colorMask(true,true,true,true);
                RenderSystem.depthMask(true);
                framebuffer.clear();
                framebuffer.beginWrite(true);
                RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(left,right,bottom,top,-1000,1000), ProjectionType.ORTHOGRAPHIC);
                RenderSystem.getModelViewStack().identity();
                RenderSystem.setShaderColor(1,1,1,1);
                RenderSystem.setShaderFog(Fog.DUMMY);
                RenderSystem.enableDepthTest();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                DiffuseLighting.enableGuiDepthLighting();
                draw.run();
            });
            } finally { active = previous; }
        }
    }
    void draw(DrawContext context, float x, float y, float width, float height, float alpha, float saturation) {
        context.draw();
        try (State ignored = new State()) {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GL11C.GL_ONE,GL11C.GL_ONE_MINUS_SRC_ALPHA);
            RenderSystem.setShader(COMPOSITE);
            RenderSystem.setShaderTexture(0,framebuffer.getColorAttachment());
            RenderSystem.setShaderColor(1,1,1,1);
            int color=Math.round(Math.clamp(alpha,0,1)*255)<<24 | Math.round(Math.clamp(saturation,0,1)*255)<<16;
            var matrix=context.getMatrices().peek().getPositionMatrix();
            var buffer=Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
            buffer.vertex(matrix,x,y,0).texture(0,1).color(color);
            buffer.vertex(matrix,x,y+height,0).texture(0,0).color(color);
            buffer.vertex(matrix,x+width,y+height,0).texture(1,0).color(color);
            buffer.vertex(matrix,x+width,y,0).texture(1,1).color(color);
            BufferRenderer.drawWithGlobalProgram(buffer.end());
        }
    }
    @Override public void close(){FramebufferDisposal.delete(framebuffer);}

    static final class State implements AutoCloseable {
        final int read=GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING), draw=GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        final int[] viewport=new int[4], blend=new int[4];
        final java.nio.ByteBuffer colorMask=org.lwjgl.BufferUtils.createByteBuffer(4);
        final int depthFunction=GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
        final boolean depth=GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST), mask=GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK),
                blending=GL11C.glIsEnabled(GL11C.GL_BLEND), cull=GL11C.glIsEnabled(GL11C.GL_CULL_FACE);
        final Matrix4f projection=new Matrix4f(RenderSystem.getProjectionMatrix()),modelView=new Matrix4f(RenderSystem.getModelViewMatrix());
        final ProjectionType type=RenderSystem.getProjectionType();
        final ShaderProgram shader=RenderSystem.getShader();
        final Fog fog=RenderSystem.getShaderFog();
        final float[] color=RenderSystem.getShaderColor().clone();
        final int texture=RenderSystem.getShaderTexture(0);
        final Vector3f light0, light1;
        State(){
            Vector3f[] lights = CosmeticsRenderSystemAccessor.phaze$getShaderLightDirections();
            light0 = new Vector3f(lights[0]);
            light1 = new Vector3f(lights[1]);
            GL11C.glGetIntegerv(GL11C.GL_VIEWPORT,viewport);
            GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK,colorMask);
            blend[0]=GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB);blend[1]=GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB);
            blend[2]=GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA);blend[3]=GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA);
        }
        @Override public void close(){
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER,read);com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER,draw);
            RenderSystem.viewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            RenderSystem.setProjectionMatrix(projection,type);RenderSystem.getModelViewStack().set(modelView);
            RenderSystem.setShader(shader);RenderSystem.setShaderFog(fog);RenderSystem.setShaderColor(color[0],color[1],color[2],color[3]);
            RenderSystem.setShaderTexture(0,texture);RenderSystem.setShaderLights(light0,light1);RenderSystem.depthMask(mask);
            RenderSystem.depthFunc(depthFunction);
            RenderSystem.colorMask(colorMask.get(0)!=0,colorMask.get(1)!=0,colorMask.get(2)!=0,colorMask.get(3)!=0);
            if(depth)RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            if(blending)RenderSystem.enableBlend();else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(blend[0],blend[1],blend[2],blend[3]);
            if(cull)RenderSystem.enableCull();else RenderSystem.disableCull();
        }
    }
}
