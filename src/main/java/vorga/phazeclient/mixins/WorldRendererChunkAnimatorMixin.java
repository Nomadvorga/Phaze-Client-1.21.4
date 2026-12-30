package vorga.phazeclient.mixins;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import vorga.phazeclient.implement.features.modules.world.ChunkAnimator;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererChunkAnimatorMixin {

    private static final float[] PHAZE$DIR = new float[3];

    @ModifyArgs(
            method = "renderLayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gl/GlUniform;set(FFF)V",
                    ordinal = 0
            )
    )
    private void phaze$chunkAnimatorModelOffset(Args args, @Local ChunkBuilder.BuiltChunk builtChunk) {
        ChunkAnimator animator = ChunkAnimator.getInstance();
        if (animator == null || !animator.isEnabled() || builtChunk == null) {
            return;
        }
        float magnitude = animator.getYOffset(builtChunk.getOrigin());
        if (magnitude == 0.0F) {
            return;
        }
        animator.writeAnimationDirection(PHAZE$DIR);
        if (PHAZE$DIR[0] != 0.0F) args.set(0, args.<Float>get(0) + magnitude * PHAZE$DIR[0]);
        if (PHAZE$DIR[1] != 0.0F) args.set(1, args.<Float>get(1) + magnitude * PHAZE$DIR[1]);
        if (PHAZE$DIR[2] != 0.0F) args.set(2, args.<Float>get(2) + magnitude * PHAZE$DIR[2]);
    }

    // Vanilla 1.21.4 uploads ModelOffset per section; scale the actual draw around that section's centre.
    // Restore the bound shader immediately, including exceptional draws, so every other layer keeps its matrix.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "renderLayer(Lnet/minecraft/client/render/RenderLayer;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gl/VertexBuffer;draw()V"), require = 1)
    private void phaze$chunkAnimatorScale(net.minecraft.client.gl.VertexBuffer buffer,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
            @Local ChunkBuilder.BuiltChunk builtChunk,
            @Local(argsOnly = true, ordinal = 0) org.joml.Matrix4f view,
            @Local(argsOnly = true, ordinal = 0) double cameraX,
            @Local(argsOnly = true, ordinal = 1) double cameraY,
            @Local(argsOnly = true, ordinal = 2) double cameraZ) {
        ChunkAnimator animator = ChunkAnimator.getInstance();
        var shader = com.mojang.blaze3d.systems.RenderSystem.getShader();
        float scale = animator == null || !animator.isEnabled() || builtChunk == null
                ? 1.0F : animator.getScaleProgress(builtChunk.getOrigin());
        if (scale == 1.0F || shader == null || shader.modelViewMat == null) {
            original.call(buffer);
            return;
        }
        var origin = builtChunk.getOrigin();
        float x = (float) (origin.getX() + 8.0 - cameraX);
        float y = (float) (origin.getY() + 8.0 - cameraY);
        float z = (float) (origin.getZ() + 8.0 - cameraZ);
        org.joml.Matrix4f scaled = new org.joml.Matrix4f(view).translate(x, y, z).scale(scale).translate(-x, -y, -z);
        shader.modelViewMat.set(scaled);
        shader.modelViewMat.upload();
        try { original.call(buffer); }
        finally { shader.modelViewMat.set(view); shader.modelViewMat.upload(); }
    }
}
