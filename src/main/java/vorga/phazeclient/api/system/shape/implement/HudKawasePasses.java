package vorga.phazeclient.api.system.shape.implement;
import com.mojang.blaze3d.systems.RenderSystem;
import vorga.phazeclient.api.system.hud.HudBlurPassPlan;
import vorga.phazeclient.api.system.hud.HudBlurPlanner;
import java.util.List;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.render.*;
import net.minecraft.util.Identifier;
import vorga.phazeclient.api.system.hud.Render2DState;
import vorga.phazeclient.api.system.hud.Render2DBuffers;

final class HudKawasePasses {
    private final BlurFramebuffers targets;
    private final BlurSampler sampling = new BlurSampler();
    BlurSampler.Binding sampleLinear(int... textures) { return sampling.bind(textures); }
    private final HudBlurPassPlan.Cache plans=new HudBlurPassPlan.Cache();
    HudKawasePasses(BlurFramebuffers targets) {this.targets=targets;}
    private final NativePlan[] hudGpuPlans = new NativePlan[HudBlurPassPlan.CACHE_CAPACITY];
    void clear() {
        for (int i = 0; i < hudGpuPlans.length; i++) {
            NativePlan old = hudGpuPlans[i]; hudGpuPlans[i] = null;
            if (old != null) old.close();
        }
        plans.clear();
        sampling.close();
    }
    void run(Framebuffer input,Framebuffer output,float radius,List<HudBlurPlanner.Rect> regions) {
        int index = plans.select(input.textureWidth,input.textureHeight,radius,regions);
        var logical = plans.get(index);
        NativePlan plan = hudGpuPlans[index];
        if (plan == null || plan.logical != logical) {
            if (plan != null) { hudGpuPlans[index] = null; plan.close(); }
            plan = new NativePlan(logical);
            hudGpuPlans[index] = plan;
        }
        int last=plan.passes.length-1;
        run(input,targets.hudHalfInput,plan.passes[0]);
        run(targets.hudHalfInput,targets.quarterA,plan.passes[1]);
        Framebuffer src=targets.quarterA,dst=targets.quarterB;
        for(int i=2;i<last;i++) { run(src,dst,plan.passes[i]);Framebuffer swap=src;src=dst;dst=swap; }
        run(src,output,plan.passes[last]);
    }
    private void run(Framebuffer source, Framebuffer target, NativePass pass) {
        try (Render2DState ignored = Render2DState.capture(); var filtering = sampleLinear(source.getColorAttachment())) {
            target.beginWrite(true);
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.disableCull(); RenderSystem.disableScissor();
            RenderSystem.setShaderTexture(0, source.getColorAttachment());
            var shader = RenderSystem.setShader(KEY);
            if (shader == null) throw new IllegalStateException("Missing dual Kawase shader");
            shader.getUniformOrDefault("TexelSize").set(1F / source.textureWidth, 1F / source.textureHeight);
            shader.getUniformOrDefault("Offset").set(pass.logical.offset());
            shader.getUniformOrDefault("Downsample").set(pass.logical.downsample() ? 1 : 0);
            pass.vertices.bind();
            pass.vertices.draw(new org.joml.Matrix4f(), new org.joml.Matrix4f(), shader);
        }
    }
    private static final class NativePlan implements AutoCloseable {
        final HudBlurPassPlan logical;
        final NativePass[] passes;
        NativePlan(HudBlurPassPlan logical) {
            this.logical = logical;
            passes = new NativePass[logical.passes.size()];
            try { for (int i = 0; i < passes.length; i++) passes[i] = new NativePass(logical.passes.get(i).compacted()); }
            catch (RuntimeException | Error failure) { close(); throw failure; }
        }
        public void close() { for (NativePass pass : passes) if (pass != null) pass.vertices.close(); }
    }
    private static final class NativePass {
        final HudBlurPassPlan.Pass logical;
        final net.minecraft.client.gl.VertexBuffer vertices;
        NativePass(HudBlurPassPlan.Pass logical) {
            this.logical = logical;
            vertices = new net.minecraft.client.gl.VertexBuffer(net.minecraft.client.gl.GlUsage.STATIC_WRITE);
            try (Render2DState ignored = Render2DState.capture()) {
                var builder = Render2DBuffers.begin(VertexFormats.POSITION);
                float[] points = logical.vertices();
                for (int i = 0; i < points.length; i += 3) builder.vertex(points[i], points[i + 1], points[i + 2]);
                vertices.bind();
                vertices.upload(builder.end()); // upload owns and closes BuiltBuffer exactly once
            } catch (RuntimeException | Error failure) {
                Render2DBuffers.discardImmediate(); vertices.close(); throw failure;
            }
        }
    }
    private static final ShaderProgramKey KEY=new ShaderProgramKey(Identifier.of("phaze","core/blur_dual_kawase"),VertexFormats.POSITION,Defines.EMPTY);
    void draw(Framebuffer source,Framebuffer target,float offset,boolean down,List<HudBlurPlanner.Rect> regions) {
        try(Render2DState ignored=Render2DState.capture(); var filtering = sampleLinear(source.getColorAttachment())) {
            target.beginWrite(true);
            RenderSystem.disableBlend();RenderSystem.disableDepthTest();RenderSystem.disableCull();RenderSystem.disableScissor();
            RenderSystem.setShaderTexture(0,source.getColorAttachment());
            var shader=RenderSystem.setShader(KEY);
            if(shader==null) throw new IllegalStateException("Missing dual Kawase shader");
            shader.getUniformOrDefault("TexelSize").set(1F/source.textureWidth,1F/source.textureHeight);
            shader.getUniformOrDefault("Offset").set(offset);
            shader.getUniformOrDefault("Downsample").set(down?1:0);
            BufferBuilder builder=Render2DBuffers.begin(VertexFormats.POSITION);
            for(var r:regions) {
                float l=r.x()*2F/target.textureWidth-1,b=r.y()*2F/target.textureHeight-1;
                float right=(r.x()+r.width())*2F/target.textureWidth-1,top=(r.y()+r.height())*2F/target.textureHeight-1;
                builder.vertex(l,b,0);builder.vertex(right,b,0);builder.vertex(right,top,0);builder.vertex(l,top,0);
            }
            BufferRenderer.drawWithGlobalProgram(builder.end());
        } catch(RuntimeException|Error failure) { Render2DBuffers.discardImmediate();throw failure; }
    }
}
