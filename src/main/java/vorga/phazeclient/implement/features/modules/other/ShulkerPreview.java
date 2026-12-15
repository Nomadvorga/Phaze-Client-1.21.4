package vorga.phazeclient.implement.features.modules.other;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BasicBakedModel;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.crash.CrashException;
import net.minecraft.util.crash.CrashReport;
import net.minecraft.util.crash.CrashReportSection;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import vorga.phazeclient.api.feature.module.Module;
import vorga.phazeclient.api.feature.module.ModuleCategory;
import vorga.phazeclient.api.feature.module.setting.implement.BindSetting;
import vorga.phazeclient.api.feature.module.setting.implement.BooleanSetting;
import vorga.phazeclient.api.feature.module.setting.implement.SectionSetting;
import vorga.phazeclient.mixins.ItemLayerRenderStateAccessor;

import java.util.IdentityHashMap;

public final class ShulkerPreview extends Module {
    private static final ShulkerPreview INSTANCE = new ShulkerPreview();

    private static final Identifier PANEL_SPRITE =
            Identifier.of("phaze", "shulker_box_tooltip");

    private static final int UNCOLORED_SHULKER_RGB = 9922455;

    private static final Identifier SLOT_HIGHLIGHT_BACK =
            Identifier.ofVanilla("container/slot_highlight_back");
    private static final Identifier SLOT_HIGHLIGHT_FRONT =
            Identifier.ofVanilla("container/slot_highlight_front");

    private static final int SLOT_SIZE = 18;
    private static final int GRID_COLS = 9;
    private static final int GRID_ROWS = 3;
    private static final int SLOT_OFFSET_X = 8;
    private static final int SLOT_OFFSET_Y = 8;

    private static final int PREVIEW_W = 14 + GRID_COLS * SLOT_SIZE;
    private static final int PREVIEW_H = 14 + GRID_ROWS * SLOT_SIZE;

    private static final int HIGHLIGHT_SIZE = 24;
    private static final int HIGHLIGHT_OFFSET = 4;

    private static final int CURSOR_OFFSET = 14;

    private static final ItemStack[] CACHED_STACKS = new ItemStack[GRID_COLS * GRID_ROWS];
    private static final boolean[] CACHED_OVERLAYS = new boolean[GRID_COLS * GRID_ROWS];
    private static final int[] CACHED_MODEL_SLOTS = new int[GRID_COLS * GRID_ROWS];
    private static final ItemRenderState[] CACHED_MODELS = new ItemRenderState[GRID_COLS * GRID_ROWS];
    private static final int[] DRAW_ORDER = new int[GRID_COLS * GRID_ROWS];
    private static final boolean[] REORDERABLE_MODELS = new boolean[GRID_COLS * GRID_ROWS];
    private static final IdentityHashMap<BakedModel, Boolean> MODEL_FITS_SLOT = new IdentityHashMap<>();
    private static final Direction[] QUAD_FACES = {null, Direction.DOWN, Direction.UP,
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static int cachedSlotsToDraw = 0;
    private static ItemStack lastHoveredStack = null;
    private static ContainerComponent lastContainer = null;
    private static int lastTick = Integer.MIN_VALUE;

    public final SectionSetting generalSection = new SectionSetting("General");
    public final BooleanSetting alwaysShow = new BooleanSetting(
            "Always Show",
            "Always show shulker contents while hovering, without holding a key"
    ).setValue(false);
    public final BindSetting showBind = new BindSetting(
            "Show Bind",
            "Hold this key to show the preview while Always Show is off"
    );
    public final BooleanSetting colorByShulker = new BooleanSetting(
            "Color By Shulker",
            "Tint the chest preview background with the shulker box's dye colour"
    ).setValue(true);

    private ShulkerPreview() {
        super("shulker_preview", "Shulker Preview", ModuleCategory.UTILITIES);
        alwaysShow.setFullWidth(true);
        showBind.setFullWidth(true);
        showBind.visible(() -> !alwaysShow.isValue());
        colorByShulker.setFullWidth(true);
        setup(generalSection, alwaysShow, showBind, colorByShulker);
    }

    public static ShulkerPreview getInstance() {
        return INSTANCE;
    }

    @Override
    public String getDescription() {
        return "Shows shulker box contents in a tooltip while hovering it in any inventory";
    }

    @Override
    public String getIcon() {
        return "shulker_preview.png";
    }

    @Override
    public float getIconSize() {
        return 21.0F;
    }

    public boolean shouldShow() {
        if (alwaysShow.isValue()) {
            return true;
        }
        int key = showBind.getKey();
        if (key == GLFW.GLFW_KEY_UNKNOWN) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return false;
        }
        return InputUtil.isKeyPressed(mc.getWindow().getHandle(), key);
    }

    public ContainerComponent extractContainer(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return null;
        }
        Block block = blockItem.getBlock();
        if (!(block instanceof ShulkerBoxBlock)) {
            return null;
        }
        return stack.get(DataComponentTypes.CONTAINER);
    }

    private static DyeColor resolveShulkerColor(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof BlockItem blockItem)) {
            return null;
        }
        if (blockItem.getBlock() instanceof ShulkerBoxBlock shulker) {
            return shulker.getColor();
        }
        return null;
    }

    private static boolean isShulkerBox(ItemStack stack) {
        return stack != null
                && stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof ShulkerBoxBlock;
    }

    private static int clampDyeChannel(int channel) {
        return channel < 38 ? 38 : channel;
    }

    public void renderPreview(DrawContext context, int mouseX, int mouseY, ContainerComponent container) {
        renderPreview(context, mouseX, mouseY, container, null);
    }

    public void renderPreview(DrawContext context, int mouseX, int mouseY,
                              ContainerComponent container, ItemStack hoveredStack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.currentScreen == null) {
            return;
        }

        int screenW = mc.currentScreen.width;
        int screenH = mc.currentScreen.height;

        int x = mouseX + CURSOR_OFFSET;
        if (x + PREVIEW_W > screenW) {
            x = mouseX - CURSOR_OFFSET - PREVIEW_W;
        }
        int y = mouseY - PREVIEW_H / 2;
        if (y < 4) y = 4;
        if (y + PREVIEW_H > screenH - 4) y = screenH - 4 - PREVIEW_H;

        context.draw();
        context.getMatrices().push();
        context.getMatrices().translate(0.0F, 0.0F, 500.0F);

        int tintArgb = -1;
        if (colorByShulker.isValue()) {
            DyeColor dye = resolveShulkerColor(hoveredStack);
            if (dye != null) {
                int rgb = dye.getEntityColor();
                int rr = clampDyeChannel((rgb >> 16) & 0xFF);
                int gg = clampDyeChannel((rgb >> 8) & 0xFF);
                int bb = clampDyeChannel(rgb & 0xFF);
                tintArgb = 0xFF000000 | (rr << 16) | (gg << 8) | bb;
            } else if (isShulkerBox(hoveredStack)) {
                tintArgb = 0xFF000000 | UNCOLORED_SHULKER_RGB;
            }
        }

        context.drawGuiTexture(RenderLayer::getGuiTextured, PANEL_SPRITE,
                x, y, PREVIEW_W, PREVIEW_H, tintArgb);
        context.draw();

        int tick = mc.inGameHud != null ? mc.inGameHud.getTicks() : 0;
        if (hoveredStack != lastHoveredStack || container != lastContainer || tick != lastTick) {
            lastHoveredStack = hoveredStack;
            lastContainer = container;
            lastTick = tick;
            int idx = 0;
            int cap = GRID_COLS * GRID_ROWS;
            java.util.Iterator<ItemStack> iter = container.streamNonEmpty().iterator();
            while (iter.hasNext() && idx < cap) {
                ItemStack stack = iter.next();
                CACHED_STACKS[idx] = stack;
                CACHED_OVERLAYS[idx] = computeOverlayFlag(stack, mc);
                int modelSlot = idx;
                for (int previous = 0; previous < idx; previous++) {
                    if (ItemStack.areEqual(stack, CACHED_STACKS[previous])) {
                        modelSlot = CACHED_MODEL_SLOTS[previous];
                        break;
                    }
                }
                CACHED_MODEL_SLOTS[idx] = modelSlot;
                if (modelSlot == idx && CACHED_MODELS[idx] == null) {
                    CACHED_MODELS[idx] = new ItemRenderState();
                }
                idx++;
            }
            cachedSlotsToDraw = idx;
            for (int i = idx; i < cap; i++) {
                CACHED_STACKS[i] = null;
                CACHED_OVERLAYS[i] = false;
                if (CACHED_MODELS[i] != null) CACHED_MODELS[i].clear();
            }
        }

        int gridOriginX = x + SLOT_OFFSET_X;
        int gridOriginY = y + SLOT_OFFSET_Y;

        int hoveredSlot = -1;
        int relX = mouseX + 1 - x - SLOT_OFFSET_X;
        int relY = mouseY + 1 - y - SLOT_OFFSET_Y;
        if (relX >= 0 && relY >= 0) {
            int sx = relX / SLOT_SIZE;
            int sy = relY / SLOT_SIZE;
            if (sx >= 0 && sx < GRID_COLS && sy >= 0 && sy < GRID_ROWS) {
                hoveredSlot = sy * GRID_COLS + sx;
            }
        }

        boolean mixedLighting = false;
        boolean firstFlat = false;
        for (int i = 0; i < cachedSlotsToDraw; i++) {
            int modelSlot = CACHED_MODEL_SLOTS[i];
            ItemRenderState model = CACHED_MODELS[modelSlot];
            if (modelSlot == i) {
                mc.getItemModelManager().update(model, CACHED_STACKS[i], ModelTransformationMode.GUI,
                        false, mc.world, mc.player, 0);
            }
            boolean flat = !model.isSideLit();
            if (i == 0) firstFlat = flat;
            else mixedLighting |= flat != firstFlat;
            DRAW_ORDER[i] = i;
        }
        prepareDrawOrder(mc, hoveredSlot, mixedLighting);

        resetItemRenderState();
        boolean flatLighting = false;
        boolean pendingBatch = false;
        try {
            for (int draw = 0; draw < cachedSlotsToDraw; draw++) {
                int i = DRAW_ORDER[draw];
                ItemStack stack = CACHED_STACKS[i];
                if (stack == null || stack.isEmpty()) continue;
                int row = i / GRID_COLS;
                int col = i % GRID_COLS;
                int slotX = gridOriginX + col * SLOT_SIZE;
                int slotY = gridOriginY + row * SLOT_SIZE;
                boolean highlighted = i == hoveredSlot;
                boolean isolated = highlighted || !REORDERABLE_MODELS[i];
                int modelSlot = CACHED_MODEL_SLOTS[i];
                ItemRenderState model = CACHED_MODELS[modelSlot];

                if (isolated) {
                    if (pendingBatch) context.draw();
                    pendingBatch = false;
                    if (flatLighting) {
                        DiffuseLighting.enableGuiDepthLighting();
                        flatLighting = false;
                    }
                }
                if (highlighted) {
                    context.drawGuiTexture(RenderLayer::getGuiTexturedOverlay,
                            SLOT_HIGHLIGHT_BACK,
                            slotX - HIGHLIGHT_OFFSET, slotY - HIGHLIGHT_OFFSET,
                            HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
                }

                if (isolated) {
                    drawIsolatedItem(context, model, stack, slotX, slotY);
                } else {
                    boolean needsFlatLighting = !model.isSideLit();
                    if (flatLighting != needsFlatLighting) {
                        context.draw();
                        if (needsFlatLighting) DiffuseLighting.disableGuiDepthLighting();
                        else DiffuseLighting.enableGuiDepthLighting();
                        flatLighting = needsFlatLighting;
                    }
                    drawBatchedItem(context, model, stack, slotX, slotY);
                    pendingBatch = true;
                }
                if (CACHED_OVERLAYS[i]) {
                    context.drawStackOverlay(mc.textRenderer, stack, slotX, slotY);
                }

                if (highlighted) {
                    context.drawGuiTexture(RenderLayer::getGuiTextured,
                            SLOT_HIGHLIGHT_FRONT,
                            slotX - HIGHLIGHT_OFFSET, slotY - HIGHLIGHT_OFFSET,
                            HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
                }
                if (highlighted) context.draw();
            }
            context.draw();
        } finally {
            if (flatLighting) DiffuseLighting.enableGuiDepthLighting();
            context.getMatrices().pop();
        }
    }

    private static void prepareDrawOrder(MinecraftClient mc, int hoveredSlot, boolean mixedLighting) {
        for (int i = 0; i < cachedSlotsToDraw; i++) {
            int modelSlot = CACHED_MODEL_SLOTS[i];
            if (modelSlot == i) {
                ItemStack stack = CACHED_STACKS[i];
                REORDERABLE_MODELS[i] = fitsSlot(CACHED_MODELS[i])
                        && (stack.getCount() == 1 || mc.textRenderer.getWidth(Integer.toString(stack.getCount())) <= 16);
            }
            REORDERABLE_MODELS[i] = REORDERABLE_MODELS[modelSlot];
        }
        if (!mixedLighting) return;
        for (int start = 0; start < cachedSlotsToDraw;) {
            if (start == hoveredSlot || !REORDERABLE_MODELS[start]) {
                start++;
                continue;
            }
            int end = start + 1;
            while (end < cachedSlotsToDraw && end != hoveredSlot && REORDERABLE_MODELS[end]) end++;
            boolean sideLit = CACHED_MODELS[CACHED_MODEL_SLOTS[start]].isSideLit();
            int out = start;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = start; i < end; i++) {
                    if (CACHED_MODELS[CACHED_MODEL_SLOTS[i]].isSideLit() == (pass == 0 ? sideLit : !sideLit)) {
                        DRAW_ORDER[out++] = i;
                    }
                }
            }
            start = end;
        }
    }

    private static boolean fitsSlot(ItemRenderState state) {
        for (int layer = 0; layer < state.layerCount; layer++) {
            var part = state.layers[layer];
            if (((ItemLayerRenderStateAccessor) part).phaze$getSpecialModelType() != null || part.model == null) return false;
            Boolean fits = MODEL_FITS_SLOT.get(part.model);
            if (fits == null) {
                fits = modelFitsSlot(part.model);
                if (MODEL_FITS_SLOT.size() >= 256) MODEL_FITS_SLOT.clear();
                MODEL_FITS_SLOT.put(part.model, fits);
            }
            if (!fits) return false;
        }
        return true;
    }

    private static boolean modelFitsSlot(BakedModel model) {
        if (model.getClass() != BasicBakedModel.class) return false;
        MatrixStack transform = new MatrixStack();
        model.getTransformation().getTransformation(ModelTransformationMode.GUI).apply(false, transform);
        transform.translate(-0.5F, -0.5F, -0.5F);
        var matrix = transform.peek().getPositionMatrix();
        Vector3f vertex = new Vector3f();
        Random random = Random.create(42L);
        for (Direction face : QUAD_FACES) {
            random.setSeed(42L);
            for (var quad : model.getQuads(null, face, random)) {
                int[] data = quad.getVertexData();
                int stride = data.length / 4;
                if (stride < 3) return false;
                for (int offset = 0; offset < data.length; offset += stride) {
                    matrix.transformPosition(Float.intBitsToFloat(data[offset]), Float.intBitsToFloat(data[offset + 1]),
                            Float.intBitsToFloat(data[offset + 2]), vertex);
                    if (!Float.isFinite(vertex.x) || !Float.isFinite(vertex.y)
                            || vertex.x < -0.5F || vertex.x > 0.5F || vertex.y < -0.5F || vertex.y > 0.5F) return false;
                }
            }
        }
        return true;
    }

    private static void resetItemRenderState() {
        float alpha = RenderSystem.getShaderColor()[3];
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
    }

    private static void drawIsolatedItem(DrawContext context, ItemRenderState model,
                                         ItemStack stack, int x, int y) {
        resetItemRenderState();
        boolean flat = !model.isSideLit();
        if (flat) {
            context.draw();
            DiffuseLighting.disableGuiDepthLighting();
        }
        try {
            drawBatchedItem(context, model, stack, x, y);
            context.draw();
        } finally {
            if (flat) DiffuseLighting.enableGuiDepthLighting();
        }
    }

    private static void drawBatchedItem(DrawContext context, ItemRenderState model,
                                        ItemStack stack, int x, int y) {
        var matrices = context.getMatrices();
        matrices.push();
        try {
            matrices.translate(x + 8.0F, y + 8.0F, 150.0F);
            matrices.scale(16.0F, -16.0F, 16.0F);
            model.render(matrices, context.vertexConsumers, 15728880, OverlayTexture.DEFAULT_UV);
        } catch (Throwable error) {
            CrashReport report = CrashReport.create(error, "Rendering shulker preview item");
            CrashReportSection section = report.addElement("Item being rendered");
            section.add("Item Type", () -> String.valueOf(stack.getItem()));
            section.add("Item Components", () -> String.valueOf(stack.getComponents()));
            section.add("Item Foil", () -> String.valueOf(stack.hasGlint()));
            throw new CrashException(report);
        } finally {
            matrices.pop();
        }
    }

    private static boolean computeOverlayFlag(ItemStack stack, MinecraftClient mc) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getCount() != 1) return true;
        if (stack.isItemBarVisible()) return true;
        if (mc != null && mc.player != null
                && mc.player.getItemCooldownManager().getCooldownProgress(stack, 0.0F) > 0.0F) {
            return true;
        }
        return false;
    }
}
