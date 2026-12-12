package vorga.phazeclient.implement.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Arm;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vorga.phazeclient.base.util.MessengerService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.LongAdder;

/** Client-side renderer for the curated Blockbench wing and head-cosmetic catalog. */
public final class CosmeticsRenderer {
    private static final Logger LOG = LoggerFactory.getLogger("PhazeCosmetics");
    private static final Map<String, CachedModel> MODELS = new HashMap<>();
    private static final Map<String, CosmeticsState.CosmeticEntry> ENTRIES = new ConcurrentHashMap<>();
    private static final double REMOTE_CUTOFF_DISTANCE_SQ = 64.0D * 64.0D;
    private static final double ANIMATION_LOD_NEAR_DISTANCE_SQ = 16.0D * 16.0D;
    private static final double DETAIL_LOD_DISTANCE_SQ = 28.0D * 28.0D;
    private static final double ANIMATION_LOD_FAR_DISTANCE_SQ = 32.0D * 32.0D;
    private static final double BASE_FOV_PROJ_M11 = 1.428148D; // 1 / tan(35 deg) at 70 deg FOV
    private static final ThreadLocal<Float> TRAIL_ALPHA_OVERRIDE = new ThreadLocal<>();
    private static final net.minecraft.util.math.BlockPos.Mutable TRAIL_LIGHT_POS = new net.minecraft.util.math.BlockPos.Mutable();
    private static int cachedEntityId = Integer.MIN_VALUE;
    private static long cachedFrameEpochMs = Long.MIN_VALUE;
    private static PlayerEntity cachedPlayer;
    private static double cachedEffectiveDistSq;
    private static boolean cachedRemoteAllowed;
    private static final CosmeticsState.CosmeticType[] LIMB_COSMETIC_TYPES = {
            CosmeticsState.CosmeticType.GLOVES,
            CosmeticsState.CosmeticType.HAND_EFFECT,
            CosmeticsState.CosmeticType.BOOTS
    };
    private static final CosmeticsState.CosmeticType[] EXTRA_ATTACHMENT_TYPES = {
            CosmeticsState.CosmeticType.HALO,
            CosmeticsState.CosmeticType.BACK,
            CosmeticsState.CosmeticType.TAIL,
            CosmeticsState.CosmeticType.NECK,
            CosmeticsState.CosmeticType.AURA
    };
    private static final CosmeticsState.CosmeticType[] PREVIEW_WORLD_TYPES = {
            CosmeticsState.CosmeticType.PET,
            CosmeticsState.CosmeticType.TRAIL
    };
    private static final Set<String> FAILED_MODELS = ConcurrentHashMap.newKeySet();
    private static final boolean PROFILE_RENDER_COSTS = Boolean.getBoolean("phaze.cosmetics.performance");
    private static final Map<String, RenderCostCounter> RENDER_COSTS = new ConcurrentHashMap<>();
    private static final ThreadLocal<PreviewOptions> PREVIEW = new ThreadLocal<>();
    private static PlayerEntityModel catalogMannequin;
    private static PlayerEntityRenderState catalogMannequinState;
    private static Set<String> friendNames = Set.of();
    private static long friendNamesCheckedMs = Long.MIN_VALUE / 2;
    private static final Map<ModelKey, BlockbenchWingModel> PREWARMED_MODELS = new ConcurrentHashMap<>();
    private static final Set<String> PREWARM_IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ExecutorService PREWARM_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "phaze-cosmetics-prewarm");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile long prewarmGeneration;
    private static final long ANIMATION_EPOCH_NANOS = System.nanoTime();

    static final CosmeticsPhysics.Pose STATIC_POSE =
            new CosmeticsPhysics.Pose(0.0F, 0.0F, 0.0F, 0.0F);

    private CosmeticsRenderer() { }

    static double currentZoomScale() {
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return 1.0D;
        float m11 = com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        if (!(m11 > 0.0F) || !Float.isFinite(m11)) return 1.0D;
        return Math.max(1.0D, m11 / BASE_FOV_PROJ_M11);
    }

    static double effectiveDistanceSq(double rawDistSq) {
        double zoom = currentZoomScale();
        return zoom <= 1.0D ? rawDistSq : rawDistSq / (zoom * zoom);
    }

    private static PlayerEntity resolvePlayerCached(MinecraftClient client, int entityId) {
        long nowMs = Util.getMeasuringTimeMs();
        if (cachedEntityId == entityId && cachedFrameEpochMs == nowMs && cachedPlayer != null
                && !cachedPlayer.isRemoved()) {
            return cachedPlayer;
        }
        Entity entity = client.world.getEntityById(entityId);
        if (!(entity instanceof PlayerEntity player)) {
            cachedEntityId = Integer.MIN_VALUE;
            cachedPlayer = null;
            return null;
        }
        cachedEntityId = entityId;
        cachedFrameEpochMs = nowMs;
        cachedPlayer = player;
        ClientPlayerEntity self = client.player;
        if (self != null && player.getId() != self.getId()) {
            cachedEffectiveDistSq = effectiveDistanceSq(player.squaredDistanceTo(self));
            cachedRemoteAllowed = cachedEffectiveDistSq <= REMOTE_CUTOFF_DISTANCE_SQ
                    && shouldRenderRemoteCosmeticsInternal(player);
        } else {
            cachedEffectiveDistSq = 0.0D;
            cachedRemoteAllowed = true;
        }
        return player;
    }

    public static void renderLocalPlayer(MatrixStack matrices, VertexConsumerProvider consumers,
                                         PlayerEntityRenderState state, int light,
                                         MatrixStack.Entry stableLightingEntry) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world == null) return;
        PlayerEntity player = resolvePlayerCached(client, state.id);
        if (player == null) return;
        boolean local = player.getId() == self.getId();
        PreviewOptions preview = PREVIEW.get();
        if (preview != null) {
            if (local) renderBodySelection(matrices, consumers, state, light,
                    stableLightingEntry, player, previewSelection(CosmeticsState.CosmeticType.WING), true, 0.0D);
            return;
        }
        if (local) {
            if (client.options.getPerspective().isFirstPerson()) return;
            CosmeticsState settings = CosmeticsState.getInstance();
            if (settings.isWingEquipped()) {
                renderBodySelection(matrices, consumers, state, light,
                        stableLightingEntry, player, settings.getSelectedWing(), false, 0.0D);
            }
        } else if (cachedRemoteAllowed) {
            String selection = CosmeticsSyncService.getInstance().wingSelectionFor(player.getUuid());
            if (selection != null) {
                renderBodySelection(matrices, consumers, state, light,
                        stableLightingEntry, player, selection, false, cachedEffectiveDistSq);
            }
        }
    }

    public static void renderHeadCosmetic(MatrixStack matrices, VertexConsumerProvider consumers,
                                          PlayerEntityRenderState state, int light,
                                          MatrixStack.Entry stableLightingEntry) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world == null) return;
        PlayerEntity player = resolvePlayerCached(client, state.id);
        if (player == null) return;
        boolean local = player.getId() == self.getId();
        String selection;
        PreviewOptions preview = PREVIEW.get();
        double effectiveDistSq = 0.0D;
        boolean allowPreview = false;
        if (preview != null) {
            if (!local) return;
            selection = previewSelection(CosmeticsState.CosmeticType.HAT);
            allowPreview = true;
        } else if (local) {
            CosmeticsState settings = CosmeticsState.getInstance();
            if (!settings.isHatEquipped() || client.options.getPerspective().isFirstPerson()) return;
            selection = settings.getSelectedHat();
        } else {
            if (!cachedRemoteAllowed) return;
            selection = CosmeticsSyncService.getInstance().hatSelectionFor(player.getUuid());
            effectiveDistSq = cachedEffectiveDistSq;
        }
        renderHeadSelection(matrices, consumers, light, stableLightingEntry, selection, allowPreview, effectiveDistSq);
    }

    /** Shares the visibility gate with vanilla equipment features so hidden wings cannot hide elytra. */
    public static boolean shouldRenderRemoteCosmetics(PlayerEntity player) {
        if (player == null || !vorga.phazeclient.implement.features.modules.client.Theme.getInstance()
                .renderOtherPlayerCosmetics.isValue()) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && effectiveDistanceSq(player.squaredDistanceTo(client.player)) > REMOTE_CUTOFF_DISTANCE_SQ) {
            return false;
        }
        return shouldRenderRemoteCosmeticsInternal(player);
    }

    private static boolean shouldRenderRemoteCosmeticsInternal(PlayerEntity player) {
        if (player == null || !vorga.phazeclient.implement.features.modules.client.Theme.getInstance()
                .renderOtherPlayerCosmetics.isValue()) return false;
        CosmeticsState.Visibility visibility = CosmeticsState.getInstance().getVisibility();
        if (visibility == CosmeticsState.Visibility.EVERYONE) return true;
        if (visibility == CosmeticsState.Visibility.MINE) return false;
        // Messenger friends are keyed by chat account id; usernames are their Minecraft identity.
        // Snapshot once per second rather than sorting/copying the friend list per cosmetic draw.
        long now = Util.getMeasuringTimeMs();
        if (now - friendNamesCheckedMs >= 1_000L) {
            Set<String> names = new java.util.HashSet<>();
            for (MessengerService.Friend friend : MessengerService.getInstance().getFriends()) {
                if (friend.username() != null) names.add(friend.username().toLowerCase(Locale.ROOT));
            }
            friendNames = Set.copyOf(names);
            friendNamesCheckedMs = now;
        }
        return friendNames.contains(player.getGameProfile().getName().toLowerCase(Locale.ROOT));
    }

    static double effectiveAnimationTime(double distSq, double rawTime) {
        if (distSq <= ANIMATION_LOD_NEAR_DISTANCE_SQ) return rawTime;
        double rate = distSq <= ANIMATION_LOD_FAR_DISTANCE_SQ ? 30.0D : 15.0D;
        return Math.floor(rawTime * rate) / rate;
    }

    private static double playerAnimationTime(PlayerEntity player) {
        double raw = animationTime();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || player == null || player.getId() == client.player.getId()) return raw;
        return effectiveAnimationTime(player.squaredDistanceTo(client.player), raw);
    }

    private static void renderBodySelection(MatrixStack matrices, VertexConsumerProvider consumers,
                                            PlayerEntityRenderState state, int light,
                                            MatrixStack.Entry stableLightingEntry,
                                            PlayerEntity player, String selection,
                                            boolean preview, double effectiveDistSq) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null || entry.type() != CosmeticsState.CosmeticType.WING) return;
        BlockbenchWingModel model = model(entry);
        if (model == null) return;

        boolean nearLod = preview || effectiveDistSq <= ANIMATION_LOD_NEAR_DISTANCE_SQ;
        boolean includeDetail = preview || effectiveDistSq <= DETAIL_LOD_DISTANCE_SQ;
        CosmeticsPhysics.Pose physics = nearLod
                ? CosmeticsPhysics.getInstance().sample(player, state, preview, CosmeticsState.getInstance().getWingMotion())
                : STATIC_POSE;
        model.animate("idle", nearLod ? animationTime() : effectiveAnimationTime(effectiveDistSq, animationTime()));
        matrices.push();
        try {
            // Normalize the authored vertical bounds around the same point on
            // the upper back: wing packs differ in how far their feathers
            // extend above/below their hinge.
            model.transformToAttachment(matrices, 0.0F,
                    model.attachmentYForVisualCenter(wingCenterY(entry)),
                    0.14F + entry.attachmentDepthAdjustment(),
                    1.0F, true, 0.0F);
            model.rotateAroundRootX(matrices, physics.rootPitch());
            model.rotateAroundRootY(matrices, physics.rootYaw());
            long started = PROFILE_RENDER_COSTS ? System.nanoTime() : 0L;
            try {
                model.render(matrices, consumers, light, physics, stableLightingEntry, includeDetail);
                if (preview && isPreviewHighlighted(selection)) {
                    model.renderOutline(matrices, consumers, physics, 0xFF66EE87);
                }
            } finally {
                if (PROFILE_RENDER_COSTS) recordRenderCost(entry.name(), started);
            }
        } finally {
            matrices.pop();
        }
    }

    private static void renderHeadSelection(MatrixStack matrices, VertexConsumerProvider consumers,
                                            int light, MatrixStack.Entry stableLightingEntry,
                                            String selection, boolean preview, double effectiveDistSq) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null || entry.type() != CosmeticsState.CosmeticType.HAT) return;
        BlockbenchWingModel model = model(entry);
        if (model == null) return;
        boolean includeDetail = preview || effectiveDistSq <= DETAIL_LOD_DISTANCE_SQ;
        model.animate("idle", effectiveAnimationTime(effectiveDistSq, animationTime()));
        matrices.push();
        try {
            // Blockbench cosmetics use either a player-rig base near Y=30 or an
            // origin-local head_attachment marker. Both pivots align with the
            // top of the vanilla head; placing them at the head origin drops
            // the hat over the eyes.
            model.transformToAttachment(matrices, 0.0F, -0.5F, 0.0F,
                    1.0F, true, 0.0F);
            long started = PROFILE_RENDER_COSTS ? System.nanoTime() : 0L;
            try {
                model.render(matrices, consumers, light, STATIC_POSE, stableLightingEntry, includeDetail);
                if (preview && isPreviewHighlighted(selection)) {
                    model.renderOutline(matrices, consumers, STATIC_POSE, 0xFF66EE87);
                }
            } finally {
                if (PROFILE_RENDER_COSTS) recordRenderCost(entry.name(), started);
            }
        } finally {
            matrices.pop();
        }
    }

    private static float wingCenterY(CosmeticsState.CosmeticEntry entry) {
        // Long tentacles pull visualCenter down, lifting the coral crown into the head unless lowered.
        return "abyssal_jellyfish_wings".equals(entry.name()) ? 0.48F : 0.20F;
    }

    private static CosmeticsState.CosmeticEntry resolve(String selection) {
        if (selection == null || selection.isBlank()
                || CosmeticsState.NONE.equalsIgnoreCase(selection)) return null;
        CosmeticsState.CosmeticEntry cached = ENTRIES.get(selection);
        if (cached != null) return cached;
        CosmeticsState.CosmeticEntry resolved = CosmeticsState.getInstance().resolveEntry(selection);
        if (resolved != null) ENTRIES.put(selection, resolved);
        return resolved;
    }

    public static void renderLimbCosmetics(MatrixStack matrices, VertexConsumerProvider consumers,
                                           PlayerEntityRenderState state, PlayerEntityModel playerModel, int light) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || state.id != client.player.getId() || state.spectator
                || state.invisibleToPlayer || (PREVIEW.get() == null && client.options.getPerspective().isFirstPerson())) return;
        boolean slim = state.skinTextures != null && state.skinTextures.model()
                == net.minecraft.client.util.SkinTextures.Model.SLIM;
        for (CosmeticsState.CosmeticType type : LIMB_COSMETIC_TYPES) {
            String selection = PREVIEW.get() == null ? CosmeticsState.getInstance().equippedSelection(type) : previewSelection(type);
            renderLimbSelection(matrices, consumers, light, playerModel, selection, slim);
        }
        for (CosmeticsState.CosmeticType type : EXTRA_ATTACHMENT_TYPES) {
            String selection = PREVIEW.get() == null ? CosmeticsState.getInstance().equippedSelection(type) : previewSelection(type);
            renderExtraAttachment(matrices, consumers, light, playerModel, selection);
        }
        String jacketSelection = PREVIEW.get() == null
                ? CosmeticsState.getInstance().equippedSelection(CosmeticsState.CosmeticType.JACKET)
                : previewSelection(CosmeticsState.CosmeticType.JACKET);
        renderJacketSelection(matrices, consumers, light, playerModel, jacketSelection, slim);
        if (PREVIEW.get() != null) {
            for (CosmeticsState.CosmeticType type : PREVIEW_WORLD_TYPES) {
                CosmeticsState.CosmeticEntry entry = resolve(previewSelection(type));
                if (entry == null) continue;
                BlockbenchWingModel cosmetic = model(entry);
                if (cosmetic == null) continue;
                matrices.push();
                try {
                    cosmetic.transformToAttachment(matrices, type == CosmeticsState.CosmeticType.PET ? .85F : 0,
                            1.5F, type == CosmeticsState.CosmeticType.TRAIL ? .4F : 0, 1, true, 0);
                    cosmetic.animate("idle", animationTime());
                    cosmetic.render(matrices, consumers, light, STATIC_POSE, matrices.peek());
                } finally { matrices.pop(); }
            }
        }
    }

    private static void renderExtraAttachment(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                               PlayerEntityModel playerModel, String selection) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null) return;
        BlockbenchWingModel cosmetic = model(entry);
        if (cosmetic == null) return;
        matrices.push();
        try {
            if (entry.type() == CosmeticsState.CosmeticType.HALO) playerModel.head.rotate(matrices);
            else playerModel.body.rotate(matrices);
            float y = switch (entry.type()) {
                case HALO -> -.5F;
                case TAIL -> .65F;
                case NECK -> 0.0F;
                case AURA -> 0.0F;
                default -> .22F;
            };
            float z = entry.type() == CosmeticsState.CosmeticType.TAIL || entry.type() == CosmeticsState.CosmeticType.BACK ? .15F : 0;
            cosmetic.transformToAttachment(matrices, 0, y, z, 1, true, 0);
            cosmetic.animate("idle", animationTime());
            cosmetic.render(matrices, consumers, light, STATIC_POSE, matrices.peek());
            if (isPreviewHighlighted(selection)) cosmetic.renderOutline(matrices, consumers, STATIC_POSE, 0xFF66EE87);
        } finally { matrices.pop(); }
    }

    private static net.minecraft.client.world.ClientWorld companionWorld;
    private static java.util.UUID companionOwner;
    private static net.minecraft.util.math.Vec3d petPosition;
    private static net.minecraft.util.math.Vec3d lastTrailPosition;
    private static long companionFrame;
    private static float petYaw;
    private static final java.util.ArrayDeque<TrailStamp> TRAIL_STAMPS = new java.util.ArrayDeque<>();
    private record TrailStamp(net.minecraft.util.math.Vec3d position, float yaw, double born) { }

    /** World coordinates keep companions and lingering trails independent of body/camera rotation. */
    public static void renderWorldCosmetics(MatrixStack matrices, VertexConsumerProvider consumers,
                                            net.minecraft.client.render.Camera camera, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            companionWorld = null; petPosition = null; lastTrailPosition = null; TRAIL_STAMPS.clear();
            return;
        }
        var player = client.player;
        if (companionWorld != client.world || !player.getUuid().equals(companionOwner)) {
            companionWorld = client.world; companionOwner = player.getUuid();
            petPosition = null; lastTrailPosition = null; TRAIL_STAMPS.clear(); companionFrame = 0;
        }
        if (player.isSpectator() || player.isInvisible() || PREVIEW.get() != null) return;
        long now = System.nanoTime();
        double dt = companionFrame == 0 || client.isPaused() ? 0 : Math.min(.1, (now - companionFrame) / 1_000_000_000.0);
        companionFrame = now;
        double time = animationTime();
        var pos = player.getLerpedPos(tickDelta);
        float yaw = player.getYaw(tickDelta);
        double radians = Math.toRadians(yaw);
        CosmeticsState settings = CosmeticsState.getInstance();
        CosmeticsState.CosmeticEntry pet = resolve(settings.equippedSelection(CosmeticsState.CosmeticType.PET));
        if (pet == null) petPosition = null;
        else {
            var target = pos.add(Math.cos(radians) * .85 + Math.sin(radians) * .45, .03,
                    Math.sin(radians) * .85 - Math.cos(radians) * .45);
            var ground = client.world.raycast(new net.minecraft.world.RaycastContext(target.add(0, 1, 0), target.add(0, -2, 0),
                    net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
            if (ground.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) target = new net.minecraft.util.math.Vec3d(target.x, ground.getPos().y + .025, target.z);
            if (petPosition == null || petPosition.squaredDistanceTo(target) > 64) { petPosition = target; petYaw = yaw; }
            var previous = petPosition;
            petPosition = petPosition.lerp(target, 1 - Math.exp(-dt * (3 + settings.getPetFollowIntensity() * 9)));
            var motion = petPosition.subtract(previous);
            boolean moving = motion.horizontalLengthSquared() > dt * dt * .012;
            if (moving) {
                float desired = (float) Math.toDegrees(Math.atan2(-motion.x, motion.z));
                petYaw += net.minecraft.util.math.MathHelper.wrapDegrees(desired - petYaw) * (float) (1 - Math.exp(-dt * 12));
            }
            renderWorldSelection(matrices, consumers, camera, pet, petPosition, petYaw, 1, moving ? "walk" : "idle", time);
        }
        CosmeticsState.CosmeticEntry trail = resolve(settings.equippedSelection(CosmeticsState.CosmeticType.TRAIL));
        if (trail == null) { TRAIL_STAMPS.clear(); lastTrailPosition = null; return; }
        if (lastTrailPosition == null || lastTrailPosition.squaredDistanceTo(pos) > 64) {
            TRAIL_STAMPS.clear(); lastTrailPosition = pos;
        }
        if (!client.isPaused() && lastTrailPosition.squaredDistanceTo(pos) > .04) {
            TRAIL_STAMPS.addLast(new TrailStamp(pos.add(0, .035, 0), yaw, time));
            lastTrailPosition = pos;
        }
        while (!TRAIL_STAMPS.isEmpty() && (time - TRAIL_STAMPS.getFirst().born > .65 || TRAIL_STAMPS.size() > 10)) TRAIL_STAMPS.removeFirst();
        for (TrailStamp stamp : TRAIL_STAMPS) {
            float fade = (float) Math.max(0, 1 - (time - stamp.born) / .65);
            TRAIL_ALPHA_OVERRIDE.set(fade);
            try { renderWorldSelection(matrices, consumers, camera, trail, stamp.position, stamp.yaw, .55F, "idle", time); }
            finally { TRAIL_ALPHA_OVERRIDE.remove(); }
        }
    }

    private static void renderWorldSelection(MatrixStack matrices, VertexConsumerProvider consumers,
                                              net.minecraft.client.render.Camera camera, CosmeticsState.CosmeticEntry entry,
                                              net.minecraft.util.math.Vec3d position, float yaw, float scale, String clip, double time) {
        BlockbenchWingModel cosmetic = model(entry);
        if (cosmetic == null) return;
        var cameraPosition = camera.getPos();
        matrices.push();
        try {
            matrices.translate(position.x - cameraPosition.x, position.y - cameraPosition.y, position.z - cameraPosition.z);
            cosmetic.transformToAttachment(matrices, 0, 0, 0, scale, false, 180 - yaw);
            cosmetic.animate(clip, time);
            TRAIL_LIGHT_POS.set(position.x, position.y, position.z);
            int light = net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(MinecraftClient.getInstance().world,
                    TRAIL_LIGHT_POS);
            cosmetic.render(matrices, consumers, light, STATIC_POSE, matrices.peek());
        } finally { matrices.pop(); }
    }

    private static void renderLimbSelection(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                            PlayerEntityModel playerModel, String selection, boolean slim) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null) return;
        BlockbenchWingModel cosmetic = model(entry);
        if (cosmetic == null) return;
        boolean boots = entry.type() == CosmeticsState.CosmeticType.BOOTS;
        cosmetic.animate("idle", animationTime());
        renderAttachedLimb(matrices, consumers, light, cosmetic,
                boots ? playerModel.rightLeg : playerModel.rightArm, boots ? "right_leg_attachment" : "right_arm_attachment", !boots && slim);
        renderAttachedLimb(matrices, consumers, light, cosmetic,
                boots ? playerModel.leftLeg : playerModel.leftArm, boots ? "left_leg_attachment" : "left_arm_attachment", !boots && slim);
    }

    private static void renderJacketSelection(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                              PlayerEntityModel playerModel, String selection, boolean slim) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null || entry.type() != CosmeticsState.CosmeticType.JACKET) return;
        BlockbenchWingModel cosmetic = model(entry);
        if (cosmetic == null) return;
        cosmetic.animate("idle", animationTime());
        matrices.push();
        try {
            playerModel.body.rotate(matrices);
            cosmetic.renderBodyAttachment("body_attachment", matrices, consumers, light);
        } finally {
            matrices.pop();
        }
        renderAttachedLimb(matrices, consumers, light, cosmetic, playerModel.rightArm, "right_arm_attachment", slim);
        renderAttachedLimb(matrices, consumers, light, cosmetic, playerModel.leftArm, "left_arm_attachment", slim);
    }

    /** Uses the arm pose that vanilla just rendered, including its first-person roll. */
    public static void renderFirstPersonArm(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                            net.minecraft.client.model.ModelPart arm, boolean right) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.isInvisible() || client.player.isSpectator()) return;
        boolean slim = client.player.getSkinTextures().model() == net.minecraft.client.util.SkinTextures.Model.SLIM;
        CosmeticsState settings = CosmeticsState.getInstance();
        for (CosmeticsState.CosmeticType type : new CosmeticsState.CosmeticType[]{
                CosmeticsState.CosmeticType.GLOVES, CosmeticsState.CosmeticType.HAND_EFFECT, CosmeticsState.CosmeticType.JACKET}) {
            CosmeticsState.CosmeticEntry entry = resolve(settings.equippedSelection(type));
            if (entry == null) continue;
            BlockbenchWingModel cosmetic = model(entry);
            if (cosmetic == null) continue;
            cosmetic.animate("idle", animationTime());
            renderAttachedLimb(matrices, consumers, light, cosmetic, arm,
                    right ? "right_arm_attachment" : "left_arm_attachment", slim);
        }
    }

    private static void renderAttachedLimb(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                           BlockbenchWingModel cosmetic, net.minecraft.client.model.ModelPart part,
                                           String marker, boolean slim) {
        matrices.push();
        try {
            part.rotate(matrices);
            cosmetic.renderLimb(marker, matrices, consumers, light, slim);
        } finally {
            matrices.pop();
        }
    }

    public static void renderPreview(String selection, float alpha, Runnable renderer) {
        renderPreview(selection, alpha, 0.0F, renderer);
    }

    /** Makes preview selection, alpha and GUI body yaw visible to renderer hooks. */
    public static void renderPreview(String selection, float alpha, float bodyYaw, Runnable renderer) {
        renderPreview(selection, alpha, bodyYaw, true, false, null, renderer);
    }

    /**
     * Scopes GUI-only options without changing the player's inventory, skin or saved cosmetics.
     * hideEquipped suppresses the other equipped slots; the selected cosmetic stays visible.
     * A null heldItem retains the player's items; EMPTY explicitly previews empty hands.
     */
    public static void renderPreview(String selection, float alpha, float bodyYaw,
                                     boolean hideEquipped, boolean highlight,
                                     ItemStack heldItem, Runnable renderer) {
        PreviewOptions previous = PREVIEW.get();
        PREVIEW.set(new PreviewOptions(selection, Math.max(0.0F, Math.min(1.0F, alpha)),
                bodyYaw, hideEquipped, highlight, heldItem == null ? null : heldItem.copy()));
        try {
            renderer.run();
        } finally {
            if (previous == null) PREVIEW.remove();
            else PREVIEW.set(previous);
        }
    }

    public static float previewAlpha() {
        Float trailAlpha = TRAIL_ALPHA_OVERRIDE.get();
        if (trailAlpha != null) return trailAlpha;
        PreviewOptions preview = PREVIEW.get();
        return preview == null ? 1.0F : preview.alpha;
    }

    public static Float previewBodyYaw() {
        PreviewOptions preview = PREVIEW.get();
        return preview == null ? null : preview.bodyYaw;
    }

    private static String previewSelection(CosmeticsState.CosmeticType slot) {
        PreviewOptions preview = PREVIEW.get();
        if (preview == null) return null;
        CosmeticsState.CosmeticEntry selected = resolve(preview.selection);
        if (selected != null && selected.type() == slot) return selected.name();
        if (preview.hideEquipped) return null;
        CosmeticsState equipped = CosmeticsState.getInstance();
        return equipped.equippedSelection(slot);
    }

    private static boolean isPreviewHighlighted(String selection) {
        PreviewOptions preview = PREVIEW.get();
        return preview != null && preview.highlight && selection != null
                && selection.equalsIgnoreCase(preview.selection);
    }

    /** Called after vanilla populates a fresh player render state; never edits the entity. */
    public static boolean applyPreviewRenderState(AbstractClientPlayerEntity player,
                                                PlayerEntityRenderState state) {
        PreviewOptions preview = PREVIEW.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (preview == null || client == null || player != client.player || preview.heldItem == null) return false;
        // A detached standing pose, independent of the player's current look, movement or action.
        state.bodyYaw = 180.0F;
        float idleTime = previewIdleTime();
        state.age = idleTime * 20.0F;
        state.yawDegrees = (float) Math.sin(idleTime * 0.7F) * 3.0F;
        state.pitch = (float) Math.sin(idleTime * 0.9F) * 1.4F;
        state.pose = net.minecraft.entity.EntityPose.STANDING;
        state.limbFrequency = 0.0F;
        state.limbAmplitudeMultiplier = 0.0F;
        state.leaningPitch = 0.0F;
        state.isInSneakingPose = false;
        state.isGliding = false;
        state.isSwimming = false;
        state.hasVehicle = false;
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.rightArmPose = BipedEntityModel.ArmPose.EMPTY;
        state.leftArmPose = BipedEntityModel.ArmPose.EMPTY;
        state.isUsingItem = false;
        state.itemUseTime = 0;
        state.itemUseTimeLeft = 0;
        state.handSwinging = false;
        state.handSwingProgress = 0.0F;
        state.spyglassState.clear();
        boolean leftHanded = state.mainArm == Arm.LEFT;
        client.getItemModelManager().updateForLivingEntity(state.getMainHandItemState(),
                preview.heldItem, leftHanded ? ModelTransformationMode.THIRD_PERSON_LEFT_HAND
                        : ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, leftHanded, player);
        if (!preview.heldItem.isEmpty()) {
            if (leftHanded) state.leftArmPose = BipedEntityModel.ArmPose.ITEM;
            else state.rightArmPose = BipedEntityModel.ArmPose.ITEM;
        }
        return true;
    }

    public static boolean renderCatalogModel(DrawContext context, String selection,
                                             float x, float y, float width, float height,
                                             float alpha) {
        beginCatalogModelBatch(alpha);
        try {
            return renderCatalogWingBatched(context, selection, x, y, width, height);
        } finally {
            endCatalogModelBatch();
        }
    }

    public static void beginCatalogModelBatch(float alpha) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        client.getBufferBuilders().getEntityVertexConsumers().draw();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F,
                Math.max(0.0F, Math.min(1.0F, alpha)));
    }

    /** Draws cosmetics on Steve; hats use a close portrait and wings face the back. */
    public static boolean renderCatalogWingBatched(DrawContext context, String selection,
                                                   float x, float y, float width, float height) {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        BlockbenchWingModel model = entry == null ? null : model(entry);
        MinecraftClient client = MinecraftClient.getInstance();
        if (model == null || client == null || width <= 1.0F || height <= 1.0F) return false;
        return renderCatalogMannequin(context, entry, model, x, y, width, height);
    }

    /** Detached classic Steve rig: cards never borrow the local player's skin or equipment. */
    private static boolean renderCatalogMannequin(DrawContext context, CosmeticsState.CosmeticEntry entry,
                                                  BlockbenchWingModel cosmetic,
                                                  float x, float y, float width, float height) {
        if (catalogMannequin == null) {
            catalogMannequin = new PlayerEntityModel(TexturedModelData.of(
                    PlayerEntityModel.getTexturedModelData(Dilation.NONE, false), 64, 64)
                    .createModel(), false);
        }
        PlayerEntityModel mannequin = catalogMannequin;
        float idleTime = previewIdleTime() + (entry.name().hashCode() & 1023) * 0.013F;
        if (catalogMannequinState == null) catalogMannequinState = new PlayerEntityRenderState();
        catalogMannequinState.age = idleTime * 20.0F;
        catalogMannequinState.yawDegrees = (float) Math.sin(idleTime * 0.7F) * 2.0F;
        catalogMannequinState.pitch = (float) Math.sin(idleTime * 0.9F) * 1.0F;
        mannequin.setAngles(catalogMannequinState);
        mannequin.rightArm.visible = true;
        mannequin.leftArm.visible = true;
        mannequin.rightLeg.visible = true;
        mannequin.leftLeg.visible = true;
        mannequin.rightPants.visible = true;
        mannequin.leftPants.visible = true;
        mannequin.rightArm.roll = 0.0F;
        mannequin.leftArm.roll = 0.0F;
        mannequin.rightArm.yaw = 0.0F;
        mannequin.leftArm.yaw = 0.0F;
        mannequin.rightLeg.roll = 0.0F;
        mannequin.leftLeg.roll = 0.0F;

        CosmeticsState.CosmeticType type = entry.type();
        switch (type) {
            case GLOVES, HAND_EFFECT -> {
                mannequin.rightArm.pitch = -0.45F;
                mannequin.rightArm.yaw = -0.18F;
                mannequin.rightArm.roll = 0.14F;
                mannequin.leftArm.pitch = -0.22F;
                mannequin.leftArm.yaw = 0.10F;
                mannequin.leftArm.roll = -0.14F;
            }
            case JACKET -> {
                mannequin.rightArm.pitch = -0.10F;
                mannequin.leftArm.pitch = -0.10F;
                mannequin.rightArm.roll = 0.08F;
                mannequin.leftArm.roll = -0.08F;
            }
            case BOOTS -> {
                mannequin.rightLeg.pitch = -0.16F;
                mannequin.leftLeg.pitch = 0.14F;
            }
            default -> {
                mannequin.rightArm.pitch -= 0.08F;
                mannequin.leftArm.pitch -= 0.08F;
            }
        }

        CatalogFraming framing = catalogFraming(entry, cosmetic);
        Matrix4f rotation = new Matrix4f().rotateX((float) Math.toRadians(framing.tiltX))
                .rotateY((float) Math.toRadians(framing.yaw));
        float projectedMinX = Float.POSITIVE_INFINITY;
        float projectedMaxX = Float.NEGATIVE_INFINITY;
        float projectedMinY = Float.POSITIVE_INFINITY;
        float projectedMaxY = Float.NEGATIVE_INFINITY;
        Vector3f corner = new Vector3f();
        for (int i = 0; i < 8; i++) {
            rotation.transformPosition((i & 1) == 0 ? framing.minX : framing.maxX,
                    (i & 2) == 0 ? framing.minY : framing.maxY,
                    (i & 4) == 0 ? framing.minZ : framing.maxZ, corner);
            projectedMinX = Math.min(projectedMinX, corner.x);
            projectedMaxX = Math.max(projectedMaxX, corner.x);
            projectedMinY = Math.min(projectedMinY, corner.y);
            projectedMaxY = Math.max(projectedMaxY, corner.y);
        }
        float scale = Math.min(width * framing.fill / (projectedMaxX - projectedMinX),
                height * framing.fill / (projectedMaxY - projectedMinY));
        MatrixStack matrices = context.getMatrices();
        VertexConsumerProvider.Immediate consumers = MinecraftClient.getInstance()
                .getBufferBuilders().getEntityVertexConsumers();
        matrices.push();
        try {
            matrices.translate(x + width * 0.5F, y + height * 0.5F, 260.0F);
            matrices.scale(scale, scale, scale);
            matrices.translate(-(projectedMinX + projectedMaxX) * 0.5F,
                    -(projectedMinY + projectedMaxY) * 0.5F, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(framing.tiltX));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(framing.yaw));
            mannequin.render(matrices, consumers.getBuffer(RenderLayer.getEntityTranslucent(
                    DefaultSkinHelper.getSteve().texture())), 0x00F000F0, OverlayTexture.DEFAULT_UV,
                    0xFFFFFFFF);
            cosmetic.animate("idle", animationTime());
            renderCatalogCosmeticOnMannequin(matrices, consumers, mannequin, entry, cosmetic,
                    framing.targetY, framing.targetZ);
        } finally {
            matrices.pop();
        }
        return true;
    }

    private static void renderCatalogCosmeticOnMannequin(MatrixStack matrices, VertexConsumerProvider consumers,
                                                         PlayerEntityModel mannequin,
                                                         CosmeticsState.CosmeticEntry entry,
                                                         BlockbenchWingModel cosmetic,
                                                         float targetY, float targetZ) {
        switch (entry.type()) {
            case HAT, HALO -> {
                matrices.push();
                try {
                    mannequin.head.rotate(matrices);
                    cosmetic.transformToAttachment(matrices, 0.0F, -0.5F, 0.0F, 1.0F, true, 0.0F);
                    cosmetic.renderCatalog(matrices, consumers, 0x00F000F0, matrices.peek());
                } finally {
                    matrices.pop();
                }
            }
            case WING, TAIL, BACK, NECK, AURA -> {
                matrices.push();
                try {
                    mannequin.body.rotate(matrices);
                    cosmetic.transformToAttachment(matrices, 0.0F, targetY, targetZ, 1.0F, true, 0.0F);
                    cosmetic.renderCatalog(matrices, consumers, 0x00F000F0, matrices.peek());
                } finally {
                    matrices.pop();
                }
            }
            case JACKET -> {
                matrices.push();
                try {
                    mannequin.body.rotate(matrices);
                    cosmetic.renderBodyAttachment("body_attachment", matrices, consumers, 0x00F000F0);
                } finally {
                    matrices.pop();
                }
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.rightArm, "right_arm_attachment", false);
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.leftArm, "left_arm_attachment", false);
            }
            case GLOVES, HAND_EFFECT -> {
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.rightArm, "right_arm_attachment", false);
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.leftArm, "left_arm_attachment", false);
            }
            case BOOTS -> {
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.rightLeg, "right_leg_attachment", false);
                renderAttachedLimb(matrices, consumers, 0x00F000F0, cosmetic, mannequin.leftLeg, "left_leg_attachment", false);
            }
            case PET, TRAIL -> {
                matrices.push();
                try {
                    float tx = entry.type() == CosmeticsState.CosmeticType.PET ? 0.85F : 0.0F;
                    float tz = entry.type() == CosmeticsState.CosmeticType.TRAIL ? 0.40F : 0.0F;
                    cosmetic.transformToAttachment(matrices, tx, 1.5F, tz, 1.0F, true, 0.0F);
                    cosmetic.renderCatalog(matrices, consumers, 0x00F000F0, matrices.peek());
                } finally {
                    matrices.pop();
                }
            }
        }
    }

    private static CatalogFraming catalogFraming(CosmeticsState.CosmeticEntry entry, BlockbenchWingModel cosmetic) {
        return switch (entry.type()) {
            case WING -> {
                float targetY = cosmetic.attachmentYForVisualCenter(wingCenterY(entry));
                float targetZ = 0.14F + entry.attachmentDepthAdjustment();
                yield unionWithBounds(cosmetic.attachedBounds(targetY, targetZ),
                        -0.50F, 0.50F, -0.50F, 1.50F, -0.30F, 0.30F, -8.0F, 0.0F, 0.96F, targetY, targetZ);
            }
            case HAT, HALO -> unionWithBounds(cosmetic.attachedBounds(-0.5F, 0.0F),
                    -0.50F, 0.50F, -0.50F, 0.80F, -0.30F, 0.30F, -8.0F, 150.0F, 0.96F, -0.5F, 0.0F);
            case GLOVES -> new CatalogFraming(-0.56F, 0.48F, -0.08F, 0.86F, -0.48F, 0.28F,
                    -10.0F, 148.0F, 0.92F, 0.0F, 0.0F);
            case HAND_EFFECT -> new CatalogFraming(-0.64F, 0.58F, -0.14F, 0.96F, -0.56F, 0.34F,
                    -10.0F, 148.0F, 0.90F, 0.0F, 0.0F);
            case BOOTS -> new CatalogFraming(-0.42F, 0.42F, 0.52F, 1.72F, -0.44F, 0.34F,
                    -10.0F, 146.0F, 0.92F, 0.0F, 0.0F);
            case JACKET -> new CatalogFraming(-0.58F, 0.58F, -0.44F, 1.18F, -0.36F, 0.36F,
                    -9.0F, 156.0F, 0.92F, 0.0F, 0.0F);
            case TAIL -> unionWithBounds(cosmetic.attachedBounds(0.65F, 0.15F),
                    -0.42F, 0.42F, 0.14F, 1.28F, -0.24F, 0.30F, -10.0F, 32.0F, 0.88F, 0.65F, 0.15F);
            case NECK -> {
                if ("shoulder_owl_pet".equalsIgnoreCase(entry.name())) {
                    // Owl faces -Z on Steve's right (-X) shoulder; yaw 158 frames Steve's face + owl's face.
                    yield unionWithBounds(cosmetic.attachedBounds(0.0F, 0.0F),
                            -0.45F, 0.38F, -0.55F, 0.45F, -0.30F, 0.28F, -8.0F, 158.0F, 0.90F, 0.0F, 0.0F);
                }
                yield unionWithBounds(cosmetic.attachedBounds(0.0F, 0.0F),
                        -0.45F, 0.45F, -0.48F, 0.85F, -0.32F, 0.30F, -9.0F, 154.0F, 0.92F, 0.0F, 0.0F);
            }
            case AURA -> unionWithBounds(cosmetic.attachedBounds(0.0F, 0.0F),
                    -0.50F, 0.50F, -0.50F, 1.50F, -0.30F, 0.30F, -10.0F, 152.0F, 0.92F, 0.0F, 0.0F);
            case BACK -> unionWithBounds(cosmetic.attachedBounds(0.22F, 0.15F),
                    -0.50F, 0.50F, -0.40F, 1.40F, -0.30F, 0.30F, -8.0F, 22.0F, 0.92F, 0.22F, 0.15F);
            case PET -> unionWithBounds(cosmetic.attachedBounds(1.5F, 0.0F),
                    -0.50F, 0.50F, -0.50F, 1.50F, -0.30F, 0.30F, -8.0F, 152.0F, 0.92F, 1.5F, 0.0F);
            case TRAIL -> unionWithBounds(cosmetic.attachedBounds(1.5F, 0.40F),
                    -0.50F, 0.50F, -0.50F, 1.50F, -0.30F, 0.30F, -8.0F, 25.0F, 0.92F, 1.5F, 0.40F);
        };
    }

    private static CatalogFraming unionWithBounds(BlockbenchWingModel.Bounds attached,
                                                float minX, float maxX, float minY, float maxY,
                                                float minZ, float maxZ, float tiltX, float yaw,
                                                float fill, float targetY, float targetZ) {
        return new CatalogFraming(
                Math.min(minX, attached.minX()), Math.max(maxX, attached.maxX()),
                Math.min(minY, attached.minY()), Math.max(maxY, attached.maxY()),
                Math.min(minZ, attached.minZ()), Math.max(maxZ, attached.maxZ()),
                tiltX, yaw, fill, targetY, targetZ
        );
    }

    private record CatalogFraming(float minX, float maxX, float minY, float maxY,
                                  float minZ, float maxZ, float tiltX, float yaw,
                                  float fill, float targetY, float targetZ) { }

    private static float previewIdleTime() {
        // Keep float precision without a discontinuity in the slow periodic poses.
        return (System.nanoTime() % 62_831_853_071_796L) / 1_000_000_000.0F;
    }

    private static double animationTime() {
        // Reduce to each clip's duration in double precision before sampling float curves.
        return (System.nanoTime() - ANIMATION_EPOCH_NANOS) / 1_000_000_000.0D;
    }

    public static void endCatalogModelBatch() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null) client.getBufferBuilders().getEntityVertexConsumers().draw();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableDepthTest();
        RenderSystem.disableBlend();
    }

    public static boolean isRenderingPreview() {
        return PREVIEW.get() != null;
    }

    private static void recordRenderCost(String selection, long started) {
        RenderCostCounter counter = RENDER_COSTS.computeIfAbsent(selection,
                ignored -> new RenderCostCounter());
        counter.calls.increment();
        counter.totalNanos.add(System.nanoTime() - started);
    }

    /** Test-only player-render profile, enabled only by the client benchmark. */
    public static void resetRenderCosts() {
        if (PROFILE_RENDER_COSTS) RENDER_COSTS.clear();
    }

    /** CPU time spent emitting each cosmetic during real player rendering. */
    public static Map<String, RenderCost> renderCostSnapshot() {
        if (!PROFILE_RENDER_COSTS) return Map.of();
        Map<String, RenderCost> snapshot = new HashMap<>();
        RENDER_COSTS.forEach((id, counter) -> snapshot.put(id,
                new RenderCost(counter.calls.sum(), counter.totalNanos.sum())));
        return Map.copyOf(snapshot);
    }

    /** Compatibility stubs while the native cape mixins are removed. */
    @Deprecated
    public static String capeSelectionFor(PlayerEntityRenderState state) { return null; }
    @Deprecated
    public static String capeSelectionFor(PlayerEntity player) { return null; }
    @Deprecated
    public static net.minecraft.util.Identifier capeTexture(String selection) { return null; }
    @Deprecated
    public static net.minecraft.util.Identifier capePreviewTexture(String selection) { return null; }

    private static synchronized BlockbenchWingModel model(CosmeticsState.CosmeticEntry entry) {
        try {
            CachedModel cached = MODELS.get(entry.name());
            if (cached != null) return cached.model;
            if (FAILED_MODELS.contains(entry.name())) return null;

            Path file = entry.file().toAbsolutePath().normalize();
            ModelKey key = key(entry, file);
            if (!Files.isRegularFile(file)) return null;

            BlockbenchWingModel prewarmed = PREWARMED_MODELS.remove(key);
            if (prewarmed != null) {
                try {
                    prewarmed.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                    MODELS.put(entry.name(), new CachedModel(prewarmed));
                    return prewarmed;
                } catch (Throwable error) {
                    prewarmed.close();
                    FAILED_MODELS.add(entry.name());
                    throw error;
                }
            }
            BlockbenchWingModel loaded = null;
            try {
                loaded = BlockbenchWingModel.load(
                        file, key.textureVariant, key.type, key.attachmentGroup);
                loaded.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                MODELS.put(entry.name(), new CachedModel(loaded));
                return loaded;
            } catch (Throwable error) {
                if (loaded != null) loaded.close();
                FAILED_MODELS.add(entry.name());
                LOG.error("Failed to load cosmetic '{}' from {}", entry.name(), file, error);
                return null;
            }
        } catch (Throwable error) {
            LOG.error("Failed to resolve cosmetic '{}'", entry.name(), error);
            return null;
        }
    }

    private static ModelKey key(CosmeticsState.CosmeticEntry entry, Path file) {
        String variant = entry.textureVariant() == null ? "" : entry.textureVariant();
        String attachment = entry.attachmentGroup() == null ? "" : entry.attachmentGroup();
        return new ModelKey(entry.name(), file, variant, entry.type(), attachment);
    }

    /** CPU decode/parse is performed by a daemon worker; GL work is deferred to uploadPrewarmed. */
    public static void prewarmCatalog(List<String> selections) {
        long generation = prewarmGeneration;
        for (String selection : selections) {
            if (selection == null || selection.isBlank()) continue;
            String normalized = selection.toLowerCase(Locale.ROOT);
            String flightKey = normalized + "#" + generation;
            if (!PREWARM_IN_FLIGHT.add(flightKey)) continue;
            PREWARM_EXECUTOR.execute(() -> {
                try {
                    prewarmOne(selection, generation);
                } catch (Throwable error) {
                    LOG.debug("Cosmetic prewarm skipped for '{}'", selection, error);
                } finally {
                    PREWARM_IN_FLIGHT.remove(flightKey);
                }
            });
        }
    }

    private static void prewarmOne(String selection, long generation) throws Exception {
        CosmeticsState.CosmeticEntry entry = resolve(selection);
        if (entry == null) return;
        Path file = entry.file().toAbsolutePath().normalize();
        if (!Files.isRegularFile(file)) return;
        ModelKey key = key(entry, file);
        synchronized (CosmeticsRenderer.class) {
            if (MODELS.containsKey(entry.name()) || PREWARMED_MODELS.containsKey(key)
                    || FAILED_MODELS.contains(entry.name())) return;
        }
        BlockbenchWingModel decoded = BlockbenchWingModel.load(
                file, key.textureVariant, key.type, key.attachmentGroup);
        BlockbenchWingModel duplicate;
        synchronized (CosmeticsRenderer.class) {
            if (generation != prewarmGeneration) {
                decoded.close();
                return;
            }
            duplicate = PREWARMED_MODELS.putIfAbsent(key, decoded);
        }
        if (duplicate != null) decoded.close();
    }

    /** Render-thread handoff for parsed textures and cached catalog VBOs. */
    public static synchronized int uploadPrewarmed(int budget) {
        if (MinecraftClient.getInstance() == null || budget <= 0) return 0;
        int uploaded = 0;
        for (ModelKey key : List.copyOf(PREWARMED_MODELS.keySet())) {
            if (uploaded >= budget) break;
            BlockbenchWingModel prewarmed = PREWARMED_MODELS.remove(key);
            if (prewarmed == null) continue;
            CachedModel existing = MODELS.get(key.id);
            if (existing != null) {
                prewarmed.close();
                continue;
            }
            try {
                prewarmed.registerTextures(Integer.toUnsignedString(key.hashCode(), 16));
                MODELS.put(key.id, new CachedModel(prewarmed));
                FAILED_MODELS.remove(key.id);
                uploaded++;
            } catch (Throwable error) {
                prewarmed.close();
                FAILED_MODELS.add(key.id);
                LOG.error("Failed to upload prewarmed cosmetic model {}", key.file, error);
            }
        }
        return uploaded;
    }

    /** Frees CPU-decoded textures which have not yet reached the render thread. */
    public static synchronized void discardPrewarmed() {
        prewarmGeneration++;
        for (BlockbenchWingModel prewarmed : PREWARMED_MODELS.values()) prewarmed.close();
        PREWARMED_MODELS.clear();
    }

    private record ModelKey(String id, Path file, String textureVariant,
                            CosmeticsState.CosmeticType type, String attachmentGroup) { }

    private record CachedModel(BlockbenchWingModel model) { }

    private record PreviewOptions(String selection, float alpha, float bodyYaw,
                                  boolean hideEquipped, boolean highlight, ItemStack heldItem) { }

    public record RenderCost(long calls, long totalNanos) { }

    private static final class RenderCostCounter {
        private final LongAdder calls = new LongAdder();
        private final LongAdder totalNanos = new LongAdder();
    }
}
