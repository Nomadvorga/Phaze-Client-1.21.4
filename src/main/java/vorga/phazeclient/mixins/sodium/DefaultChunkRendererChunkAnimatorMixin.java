package vorga.phazeclient.mixins.sodium;

import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.viewport.CameraTransform;
import net.caffeinemc.mods.sodium.client.util.iterator.ByteIterator;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import vorga.phazeclient.base.util.render.FogColorTracker;
import vorga.phazeclient.base.util.shader.ChunkAnimatorShaderPatcher;
import vorga.phazeclient.implement.features.modules.other.ChunkAnimator;

@Mixin(value = DefaultChunkRenderer.class, remap = false)
public abstract class DefaultChunkRendererChunkAnimatorMixin {

    private static ChunkShaderInterface phaze$cachedShader;
    private static int phaze$cachedBlockIdx     = GL31.GL_INVALID_INDEX;
    private static int phaze$cachedModeLoc      = -1;
    private static int phaze$cachedFadeStyleLoc = -1;
    private static int phaze$cachedFogMixColorLoc = -1;

    private static int phaze$uboBufferId = 0;

    private static int phaze$lastUploadedMode = -1;

    private static int phaze$lastUploadedFadeStyle = -1;
    private static float phaze$lastFogMixR = Float.NaN;
    private static float phaze$lastFogMixG = Float.NaN;
    private static float phaze$lastFogMixB = Float.NaN;

    private static boolean phaze$lastWasIdentity = false;

    private static final float[] PHAZE$VEC4 = new float[1024];

    private static final float[] PHAZE$SCALAR_SCRATCH = new float[256];

    private static final float[] PHAZE$DIR = new float[3];

    private static final int[] PHAZE$SLOT_BUFFER = new int[256];

    @ModifyArgs(
            method = "setModelMatrixUniforms",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/shader/ChunkShaderInterface;setRegionOffset(FFF)V",
                    remap = false
            ),
            remap = false
    )
    private static void phaze$fallbackRegionOffset(
            Args args,
            @Local(argsOnly = true) ChunkShaderInterface shader,
            @Local(argsOnly = true) RenderRegion region) {
        ChunkAnimator animator = ChunkAnimator.getInstance();
        if (animator == null || region == null || shader == null) {
            return;
        }

        if (shader != phaze$cachedShader) {
            int programId = GL20.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            if (programId == 0) {
                return;
            }
            phaze$cachedShader = shader;
            phaze$cachedBlockIdx = GL31.glGetUniformBlockIndex(
                    programId, "PhazeChunkAnimBlock");
            if (phaze$cachedBlockIdx != GL31.GL_INVALID_INDEX) {
                GL31.glUniformBlockBinding(programId,
                        phaze$cachedBlockIdx,
                        ChunkAnimatorShaderPatcher.CHUNK_ANIM_UBO_BINDING);
            }
            phaze$cachedModeLoc =
                    GL20.glGetUniformLocation(programId, "u_PhazeChunkAnimMode");
            phaze$cachedFadeStyleLoc =
                    GL20.glGetUniformLocation(programId, "u_PhazeFadeStyle");
            phaze$cachedFogMixColorLoc =
                    GL20.glGetUniformLocation(programId, "u_PhazeFogMixColor");
            phaze$lastUploadedFadeStyle = -1;
            phaze$lastUploadedMode = -1;
            phaze$lastFogMixR = Float.NaN;
            phaze$lastFogMixG = Float.NaN;
            phaze$lastFogMixB = Float.NaN;
            phaze$lastWasIdentity = false;
        }
        if (!animator.isEnabled()) {
            return;
        }
        if (phaze$cachedBlockIdx != GL31.GL_INVALID_INDEX) {
            return;
        }

        ChunkRenderList renderList = region.getRenderList();
        if (renderList == null) {
            return;
        }
        ByteIterator iter = renderList.sectionsWithGeometryIterator(false);
        if (iter == null) {
            return;
        }
        int slotCount = 0;
        while (iter.hasNext() && slotCount < PHAZE$SLOT_BUFFER.length) {
            PHAZE$SLOT_BUFFER[slotCount++] = iter.nextByteAsInt();
        }
        if (slotCount == 0) {
            return;
        }

        float magnitude = animator.getRegionMagnitude(
                region.getOriginX(), region.getOriginY(), region.getOriginZ(),
                PHAZE$SLOT_BUFFER, slotCount);
        if (magnitude == 0.0F) {
            return;
        }
        animator.writeAnimationDirection(PHAZE$DIR);
        if (PHAZE$DIR[0] != 0.0F) args.set(0, args.<Float>get(0) + magnitude * PHAZE$DIR[0]);
        if (PHAZE$DIR[1] != 0.0F) args.set(1, args.<Float>get(1) + magnitude * PHAZE$DIR[1]);
        if (PHAZE$DIR[2] != 0.0F) args.set(2, args.<Float>get(2) + magnitude * PHAZE$DIR[2]);
    }

    @Inject(
            method = "setModelMatrixUniforms",
            at = @At("TAIL"),
            remap = false
    )
    private static void phaze$uploadSectionAnimOffsets(
            ChunkShaderInterface shader,
            RenderRegion region,
            CameraTransform cameraTransform,
            CallbackInfo ci) {
        ChunkAnimator animator = ChunkAnimator.getInstance();
        if (animator == null || region == null) {
            return;
        }

        if (phaze$cachedBlockIdx == GL31.GL_INVALID_INDEX) {
            return;
        }

        int mode = animator.getAnimationModeIndex();

        if (mode == 0) {
            if (!phaze$lastWasIdentity) {
                phaze$fillIdentity(PHAZE$VEC4);
                phaze$uploadUbo(PHAZE$VEC4);
                phaze$lastWasIdentity = true;
            }
            if (phaze$lastUploadedMode != 0 && phaze$cachedModeLoc >= 0) {
                GL20.glUniform1i(phaze$cachedModeLoc, 0);
                phaze$lastUploadedMode = 0;
            }
            return;
        }

        ChunkRenderList renderList = region.getRenderList();
        if (renderList == null) {
            return;
        }
        ByteIterator iter = renderList.sectionsWithGeometryIterator(false);
        if (iter == null) {
            return;
        }
        int slotCount = 0;
        while (iter.hasNext() && slotCount < PHAZE$SLOT_BUFFER.length) {
            PHAZE$SLOT_BUFFER[slotCount++] = iter.nextByteAsInt();
        }
        if (slotCount == 0) {
            return;
        }

        boolean hasNonIdentity = phaze$packAnimData(
                animator, region, slotCount, mode, PHAZE$VEC4);

        if (hasNonIdentity || !phaze$lastWasIdentity) {
            phaze$uploadUbo(PHAZE$VEC4);
            phaze$lastWasIdentity = !hasNonIdentity;
        }

        if (phaze$cachedModeLoc >= 0 && mode != phaze$lastUploadedMode) {
            GL20.glUniform1i(phaze$cachedModeLoc, mode);
            phaze$lastUploadedMode = mode;
        }

        if (phaze$cachedFadeStyleLoc >= 0 && (animator.isFadeMode() || animator.isScaleMode())) {
            int currentStyle = animator.getFadeStyleIndex();
            if (currentStyle != phaze$lastUploadedFadeStyle) {
                GL20.glUniform1i(phaze$cachedFadeStyleLoc, currentStyle);
                phaze$lastUploadedFadeStyle = currentStyle;
            }
        }
        if (phaze$cachedFogMixColorLoc >= 0 && (animator.isFadeMode() || animator.isScaleMode())) {
            float r = FogColorTracker.red();
            float g = FogColorTracker.green();
            float b = FogColorTracker.blue();
            if (Float.compare(r, phaze$lastFogMixR) != 0
                    || Float.compare(g, phaze$lastFogMixG) != 0
                    || Float.compare(b, phaze$lastFogMixB) != 0) {
                GL20.glUniform3f(phaze$cachedFogMixColorLoc, r, g, b);
                phaze$lastFogMixR = r;
                phaze$lastFogMixG = g;
                phaze$lastFogMixB = b;
            }
        }
    }

    private static void phaze$fillIdentity(float[] vec4) {
        for (int i = 0; i < 256; i++) {
            int o = i * 4;
            vec4[o]     = 0.0F;
            vec4[o + 1] = 0.0F;
            vec4[o + 2] = 0.0F;
            vec4[o + 3] = 1.0F;
        }
    }

    private static boolean phaze$packAnimData(
            ChunkAnimator animator, RenderRegion region,
            int slotCount, int mode, float[] vec4) {
        phaze$fillIdentity(vec4);

        if (mode == 1) {
            boolean hasNonZero = animator.writeRegionSectionYOffsets(
                    region.getOriginX(), region.getOriginY(), region.getOriginZ(),
                    PHAZE$SLOT_BUFFER, slotCount, PHAZE$SCALAR_SCRATCH);
            if (!hasNonZero) {
                return false;
            }
            animator.writeAnimationDirectionPerSection(PHAZE$DIR);
            for (int i = 0; i < 256; i++) {
                float mag = PHAZE$SCALAR_SCRATCH[i];
                if (mag != 0.0F) {
                    int o = i * 4;
                    vec4[o]     = mag * PHAZE$DIR[0];
                    vec4[o + 1] = mag * PHAZE$DIR[1];
                    vec4[o + 2] = mag * PHAZE$DIR[2];
                }
            }
            return true;
        }

        if (mode == 2) {
            boolean hasNonOne = animator.writeRegionSectionFadeValues(
                    region.getOriginX(), region.getOriginY(), region.getOriginZ(),
                    PHAZE$SLOT_BUFFER, slotCount, PHAZE$SCALAR_SCRATCH);
            if (!hasNonOne) {
                return false;
            }
            for (int i = 0; i < 256; i++) {
                vec4[i * 4 + 3] = PHAZE$SCALAR_SCRATCH[i];
            }
            return true;
        }

        if (mode == 3) {
            boolean hasNonOne = animator.writeRegionSectionScaleValues(
                    region.getOriginX(), region.getOriginY(), region.getOriginZ(),
                    PHAZE$SLOT_BUFFER, slotCount, PHAZE$SCALAR_SCRATCH);
            if (!hasNonOne) {
                return false;
            }
            for (int i = 0; i < 256; i++) {
                vec4[i * 4 + 3] = PHAZE$SCALAR_SCRATCH[i];
            }
            return true;
        }

        return false;
    }

    private static void phaze$uploadUbo(float[] vec4) {
        if (phaze$uboBufferId == 0) {
            phaze$uboBufferId = GL15.glGenBuffers();
        }
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, phaze$uboBufferId);
        GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, vec4, GL15.GL_STREAM_DRAW);
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER,
                ChunkAnimatorShaderPatcher.CHUNK_ANIM_UBO_BINDING,
                phaze$uboBufferId);
    }
}
