package vorga.phazeclient.mixins;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.client.util.Handle;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vorga.phazeclient.api.system.render.Render3DUtil;
import vorga.phazeclient.api.system.render.WorldOverlayRenderer;
import vorga.phazeclient.api.system.shape.implement.Blur;
import vorga.phazeclient.implement.features.modules.hud.NametagHud;
import vorga.phazeclient.implement.features.modules.world.BlockOverlay;
import vorga.phazeclient.implement.features.modules.overlay.HitRange;
import vorga.phazeclient.implement.features.modules.graphics.MotionBlur;
import vorga.phazeclient.implement.features.modules.world.WeatherChanger;
import vorga.phazeclient.implement.hitrange.HitRangeCircleRenderer;

import java.util.List;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Box;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {

    @Shadow @Final private EntityRenderDispatcher entityRenderDispatcher;

    @ModifyExpressionValue(method = "method_62215", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/world/ClientWorld;getRainGradient(F)F"), require = 1)
    private float phaze$skyRain(float original) {
        return WeatherChanger.visualRain(original);
    }

    @Inject(method = "render", at = @At("HEAD"), require = 1)
    private void phaze$motionBlurSetMatrices(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, Matrix4f positionMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
        WorldOverlayRenderer.beginFrame(positionMatrix, projectionMatrix, camera, tickCounter);
        vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.beginWorldFrame(
                positionMatrix, projectionMatrix, camera, tickCounter.getTickDelta(false));

    }

    @Inject(method = "render", at = @At("RETURN"))
    private void phaze$motionBlurSetOldMatrices(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, Matrix4f positionMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
        vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.endWorldFrame();

    }

    @Inject(method = "renderEntities", at = @At("TAIL"))
    private void phaze$renderCompanions(MatrixStack matrices, VertexConsumerProvider.Immediate immediate,
                                       Camera camera, RenderTickCounter tickCounter, List<Entity> entities, CallbackInfo ci) {
        vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.renderWorldCosmetics(
                matrices, immediate, camera, tickCounter.getTickDelta(false));
        vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.endEntityBatch();
    }

    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void phaze$prepareNametagBlurFrame(
            MatrixStack matrices,
            VertexConsumerProvider.Immediate immediate,
            Camera camera,
            RenderTickCounter tickCounter,
            List<Entity> entities,
            CallbackInfo ci
    ) {
        vorga.phazeclient.implement.cosmetics.CosmeticsRenderer.beginEntityBatch(immediate);
        NametagHud module = NametagHud.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        boolean hidden = client != null
                && client.options != null
                && module.hideInF1.isValue()
                && client.options.hudHidden;
        boolean capture = !entities.isEmpty()
                && module.isEnabled()
                && module.background.isValue()
                && module.backgroundBlurRadius.getValue() > 0.0f
                && !hidden;
        Blur.INSTANCE.beginWorldSpaceFrame(capture ? module.backgroundBlurRadius.getValue() : 0);
    }

    @Inject(method = "renderEntities", at = @At(value = "TAIL"))
    private void phaze$drawHitRangeSelf(
            MatrixStack matrices,
            VertexConsumerProvider.Immediate immediate,
            Camera camera,
            RenderTickCounter tickCounter,
            List<Entity> entities,
            CallbackInfo ci
    ) {
        HitRange config = HitRange.getInstance();
        if (!config.isEnabled() || !config.showSelf.isValue()) {
            return;
        }

        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }

        float tickDelta = tickCounter.getTickDelta(false);
        double px = MathHelper.lerp(tickDelta, player.lastRenderX, player.getX());
        double py = MathHelper.lerp(tickDelta, player.lastRenderY, player.getY());
        double pz = MathHelper.lerp(tickDelta, player.lastRenderZ, player.getZ());

        matrices.push();
        try {
            Vec3d cameraPos = camera.getPos();
            matrices.translate(px - cameraPos.x, py - cameraPos.y, pz - cameraPos.z);
            HitRangeCircleRenderer.drawCircle(matrices, px, py, pz, player.getId(),
                    player.getGameProfile().getName(), 0.0F);
        } finally {
            matrices.pop();
        }
    }

    @Redirect(
            method = {
                    "getEntityOutlinesFramebuffer",
                    "getTranslucentFramebuffer",
                    "getEntityFramebuffer",
                    "getParticlesFramebuffer",
                    "getWeatherFramebuffer",
                    "getCloudsFramebuffer"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/util/Handle;get()Ljava/lang/Object;"
            ),
            require = 0
    )
    private Object phaze$safeFabulousFramebufferHandle(Handle<?> handle) {
        try {
            return handle.get();
        } catch (NullPointerException ignored) {
            return null;
        }
    }

    @ModifyArg(method = "renderTargetBlockOutline",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/entity/Entity;DDDLnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"),
            index = 8)
    private int phaze$tintOutline(int original) {
        BlockOverlay module = BlockOverlay.getInstance();
        if (module == null || !module.isEnabled()) {
            return original;
        }
        return module.outlineColor.getColor();
    }

    @WrapOperation(method = "renderTargetBlockOutline", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/entity/Entity;DDDLnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"), require = 1)
    private void phaze$bufferBlockOutline(WorldRenderer renderer, MatrixStack matrices, VertexConsumer vanilla,
                                         Entity entity, double x, double y, double z, BlockPos pos, BlockState state,
                                         int color, Operation<Void> original, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) boolean translucent) {
        BlockOverlay module = BlockOverlay.getInstance();
        if (!WorldOverlayRenderer.isRecording() || module == null || !module.isEnabled()) {
            original.call(renderer, matrices, vanilla, entity, x, y, z, pos, state, color);
            return;
        }
        // These are the exact state/position selected by vanilla for this outline invocation.
        VoxelShape shape = state.getOutlineShape(MinecraftClient.getInstance().world, pos,
                net.minecraft.block.ShapeContext.of(entity));
        boolean shapeTranslucent = net.minecraft.client.render.RenderLayers.getBlockLayer(state)
                == net.minecraft.client.render.RenderLayer.getTranslucent();
        module.writeFill(WorldOverlayRenderer.buffer(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR, 1, true),
                shape, pos, new Vec3d(x, y, z), shapeTranslucent, translucent);
        VertexConsumer output = WorldOverlayRenderer.buffer(VertexFormat.DrawMode.LINES, VertexFormats.LINES, 1, true);
        original.call(renderer, matrices, output, entity, x, y, z, pos, state, color);
    }
}
