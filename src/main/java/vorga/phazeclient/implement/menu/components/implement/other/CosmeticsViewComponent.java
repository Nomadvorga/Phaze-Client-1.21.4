package vorga.phazeclient.implement.menu.components.implement.other;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import vorga.phazeclient.api.system.animation.Animation;
import vorga.phazeclient.api.system.animation.Direction;
import vorga.phazeclient.api.system.animation.implement.DecelerateAnimation;
import vorga.phazeclient.api.system.font.msdf.MsdfFont;
import vorga.phazeclient.api.system.font.msdf.MsdfFonts;
import vorga.phazeclient.api.system.font.msdf.MsdfRenderer;
import vorga.phazeclient.api.system.shape.ShapeProperties;
import vorga.phazeclient.api.system.shape.batched.BatchedRectangle;
import vorga.phazeclient.api.system.snapshot.CardSnapshotCache;
import vorga.phazeclient.base.util.Lang;
import vorga.phazeclient.base.util.math.MathUtil;
import vorga.phazeclient.core.Main;
import vorga.phazeclient.implement.cosmetics.CosmeticsCatalog;
import vorga.phazeclient.implement.cosmetics.CosmeticsRenderer;
import vorga.phazeclient.implement.cosmetics.CosmeticsState;
import vorga.phazeclient.implement.menu.MenuStyle;
import vorga.phazeclient.implement.menu.UiMsdfIconAtlas;
import vorga.phazeclient.implement.menu.components.AbstractComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Standalone COSMETICS top-tab. It owns selection, preview and cosmetic
 * settings without exposing cosmetics as a module in the Mods catalog.
 */
public final class CosmeticsViewComponent extends AbstractComponent {
    // All page geometry uses the same four-unit rhythm. Layout owns both
    // drawing bounds and hit targets, including the compact minimum size.
    private static final float UNIT = 4.0F;
    private static final float GAP = UNIT * 2.0F;
    private static final float INSET = UNIT * 3.0F;
    private static final float HEADER_OFFSET = 44.0F;
    private static final float CATEGORY_HEIGHT = UNIT * 6.0F;
    private static final float CARD_HEIGHT = UNIT * 20.0F;
    private static final float ACTION_HEIGHT = UNIT * 5.0F;
    private static final String[] CATEGORIES = {"ALL", "WINGS", "HATS", "ACCESSORIES"};
    private static final float TITLE_SIZE = 8.4F;
    private static final float LABEL_SIZE = 5.8F;
    private static final float CARD_LABEL_SIZE = 5.9F;
    private static final Identifier ICON_ALL = Identifier.of("phaze", "textures/cosmetics/category_all.png");
    private static final Identifier ICON_WINGS = Identifier.of("phaze", "textures/cosmetics/category_wings.png");
    private static final Identifier ICON_HATS = Identifier.of("phaze", "textures/cosmetics/category_hats.png");

    private boolean open;
    private String category = "ALL";
    private String previewSelection = CosmeticsState.DEFAULT_WING;
    private float previewYaw = 18.0F;
    private double catalogScroll;
    private double smoothedCatalogScroll;
    private boolean draggingPreview;
    private boolean draggingMotion;
    private double sliderAnimation = -1.0D;
    private final Animation pageAnimation = new DecelerateAnimation().setMs(180).setValue(1);
    private final Animation[] categoryHoverAnimations = {
            new DecelerateAnimation().setMs(160).setValue(1).setDirectionAndFinish(Direction.BACKWARDS),
            new DecelerateAnimation().setMs(160).setValue(1).setDirectionAndFinish(Direction.BACKWARDS),
            new DecelerateAnimation().setMs(160).setValue(1).setDirectionAndFinish(Direction.BACKWARDS),
            new DecelerateAnimation().setMs(160).setValue(1).setDirectionAndFinish(Direction.BACKWARDS)
    };
    private final Animation actionHoverAnimation = new DecelerateAnimation()
            .setMs(170).setValue(1).setDirectionAndFinish(Direction.BACKWARDS);
    private final CheckComponent hideElytraToggle = new CheckComponent();
    private final Map<String, CardAnimations> cardAnimations = new HashMap<>();
    private final Map<String, Object> catalogPreviewCacheKeys = new HashMap<>();
    private final Set<String> livePreviewFallback = new HashSet<>();
    /** First-time snapshot captures allowed per frame; spreads scroll spikes. */
    private int catalogCaptureBudget;
    private static final long PLAYER_PREVIEW_REFRESH_NS = 1_000_000_000L / 60L;
    private static final float PLAYER_PREVIEW_HALF_WIDTH = 170.0F;
    private final Object playerPreviewCacheKey = new Object();
    private long lastPlayerPreviewCaptureNs;
    private boolean playerPreviewValidated;
    private boolean livePlayerPreview;

    public CosmeticsViewComponent() {
        pageAnimation.setDirectionAndFinish(Direction.BACKWARDS);
        hideElytraToggle.setRunnable(() -> {
            CosmeticsState state = CosmeticsState.getInstance();
            state.setHideElytra(!state.isHideElytra());
        });
    }

    public void open() {
        open = true;
        // Top-level pages switch instantly, like Mods/Settings/Configs.
        pageAnimation.setDirectionAndFinish(Direction.FORWARDS);
        CosmeticsState.getInstance().refreshCatalog();
        // Decode/parse catalog assets off the render thread so scrolling
        // never waits on a first-time model load or GIF decode.
        List<String> prewarmIds = new ArrayList<>();
        for (CosmeticsState.CosmeticEntry entry : CosmeticsState.getInstance().getCatalog()) {
            prewarmIds.add(entry.name());
        }
        CosmeticsRenderer.prewarmCatalog(prewarmIds);
        catalogScroll = 0.0D;
        smoothedCatalogScroll = 0.0D;
        livePreviewFallback.clear();
        previewSelection = CosmeticsState.getInstance().getSelectedWing();
        if (CosmeticsState.NONE.equalsIgnoreCase(previewSelection)
                || !CosmeticsState.getInstance().isAvailable(previewSelection)) {
            List<CosmeticsState.CosmeticEntry> catalog = CosmeticsState.getInstance().getCatalog();
            previewSelection = catalog.isEmpty() ? CosmeticsState.DEFAULT_WING : catalog.getFirst().name();
        }
    }

    public void close() {
        open = false;
        pageAnimation.setDirectionAndFinish(Direction.BACKWARDS);
        draggingPreview = false;
        draggingMotion = false;
        CosmeticsRenderer.discardPrewarmed();
    }

    public boolean isOpen() {
        return open;
    }

    public boolean shouldRender() {
        return open || pageAnimation.getOutputFloat() > 0.002F;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!shouldRender()) return;

        // Hand prewarmed (background-decoded) assets to the GL side a couple
        // at a time; keeps first-open frames free of upload spikes.
        CosmeticsRenderer.uploadPrewarmed(2);

        float inheritedAlpha = globalAlpha;
        globalAlpha *= pageAnimation.getOutputFloat();
        Layout layout = layout();
        try {
            renderTitle(context, layout);
            renderPreview(context, layout, mouseX, mouseY);
            renderCategories(context, layout, mouseX, mouseY);
            renderCatalog(context, layout, mouseX, mouseY);
        } finally {
            globalAlpha = inheritedAlpha;
        }
    }

    private void renderTitle(DrawContext context, Layout layout) {
        MatrixStack matrices = context.getMatrices();
        MsdfRenderer.renderText(
                MsdfFonts.bold(), Lang.t("cosmetics.title"), TITLE_SIZE, applyGlobalAlpha(MenuStyle.TEXT_PRIMARY),
                matrices.peek().getPositionMatrix(), layout.heading.x, layout.heading.y, 0.0F
        );
    }

    private void renderCategories(DrawContext context, Layout layout, int mouseX, int mouseY) {
        Rect strip = layout.categories;
        rectangle.render(ShapeProperties.create(context.getMatrices(), strip.x, strip.y, strip.width, strip.height)
                .round(UNIT).thickness(1.0F)
                .outlineColor(applyGlobalAlpha(MenuStyle.BORDER))
                .color(applyGlobalAlpha(MenuStyle.PANEL_CHIP)).build());
        for (int i = 0; i < CATEGORIES.length; i++) {
            String label = CATEGORIES[i];
            Rect tab = layout.categoryRect(i);
            boolean selected = label.equals(category);
            boolean hovered = tab.contains(mouseX, mouseY);
            Animation hoverAnimation = categoryHoverAnimations[i];
            hoverAnimation.setDirection(hovered ? Direction.FORWARDS : Direction.BACKWARDS);
            float hoverProgress = hoverAnimation.getOutputFloat();
            int fill = selected
                    ? MenuStyle.mix(MenuStyle.PANEL_CHIP, MenuStyle.CHIP_ACTIVE, 0.24F)
                    : MenuStyle.PANEL_CHIP;
            fill = MenuStyle.mix(fill,
                    MenuStyle.mix(MenuStyle.PANEL_CHIP, MenuStyle.TEXT_PRIMARY, 0.14F), hoverProgress);
            int outline = selected
                    ? MenuStyle.mix(MenuStyle.BORDER_LIGHT, MenuStyle.CHIP_ACTIVE, 0.64F)
                    : MenuStyle.mix(MenuStyle.BORDER, MenuStyle.BORDER_LIGHT, hoverProgress);
            outline = MenuStyle.mix(outline, MenuStyle.CHIP_ACTIVE, hoverProgress * (selected ? 0.28F : 0.48F));
            rectangle.render(ShapeProperties.create(context.getMatrices(), tab.x, tab.y, tab.width, tab.height)
                    .round(UNIT / 2.0F).thickness(1.0F)
                    .outlineColor(applyGlobalAlpha(outline)).color(applyGlobalAlpha(fill)).build());
            // At the minimum menu width, labels take priority over icons.
            boolean showIcon = tab.width >= 44.0F && !"ACCESSORIES".equals(label);
            float textSize = 5.2F;
            String text = fitText(MsdfFonts.bold(), categoryLabel(label), textSize,
                    tab.width - GAP - (showIcon ? INSET : 0.0F));
            float textWidth = MsdfFonts.bold().getWidth(text, textSize);
            float groupWidth = textWidth + (showIcon ? INSET : 0.0F);
            float groupX = tab.centerX() - groupWidth / 2.0F;
            if (showIcon) {
                drawCategoryGlyph(context, label, groupX, tab.centerY() - UNIT,
                        selected ? MenuStyle.CHIP_ACTIVE : MenuStyle.TEXT_MUTED);
            }
            MsdfRenderer.renderText(
                    MsdfFonts.bold(), text, textSize,
                    applyGlobalAlpha(selected ? MenuStyle.CHIP_ACTIVE : MenuStyle.TEXT_MUTED),
                    context.getMatrices().peek().getPositionMatrix(),
                    groupX + (showIcon ? INSET : 0.0F),
                    MenuStyle.centerMsdfTextY(textSize, tab.y, tab.height),
                    0.0F
            );
        }
    }

    private void drawCategoryGlyph(DrawContext context, String label, float x, float y, int color) {
        Identifier icon = switch (label) {
            case "WINGS" -> ICON_WINGS;
            case "HATS" -> ICON_HATS;
            case "ACCESSORIES" -> ICON_HATS;
            default -> ICON_ALL;
        };
        UiMsdfIconAtlas.renderIcon(context, icon, x, y, GAP, GAP,
                applyGlobalAlpha(color), true);
    }

    private static String categoryLabel(String category) {
        return switch (category) {
            case "WINGS" -> Lang.t("cosmetics.category.wings");
            case "HATS" -> Lang.t("cosmetics.category.hats");
            case "ACCESSORIES" -> Lang.t("cosmetics.category.accessories");
            default -> Lang.t("cosmetics.category.all");
        };
    }

    private void renderCatalog(DrawContext context, Layout layout, int mouseX, int mouseY) {
        List<CatalogItem> items = allCatalogItems();
        List<VisibleCard> visibleCards = new ArrayList<>(12);
        Rect viewport = layout.catalog;
        double maxScroll = catalogMaxScroll(layout, items.size());
        catalogScroll = Math.max(-maxScroll, Math.min(0.0D, catalogScroll));
        smoothedCatalogScroll = Math.max(-maxScroll, Math.min(0.0D, smoothedCatalogScroll));
        smoothedCatalogScroll = MathUtil.interpolateSmooth(
                3.2D, smoothedCatalogScroll, catalogScroll
        );
        if (Math.abs(smoothedCatalogScroll - catalogScroll) < 0.01D) {
            smoothedCatalogScroll = catalogScroll;
        }

        Main.getInstance().getScissorManager().push(
                context.getMatrices().peek().getPositionMatrix(),
                viewport.x, viewport.y, viewport.width, viewport.height
        );
        try {
            if (items.isEmpty()) {
                String empty = fitText(MsdfFonts.medium(), Lang.t("cosmetics.empty"), LABEL_SIZE,
                        viewport.width - INSET * 2.0F);
                MsdfRenderer.renderText(
                        MsdfFonts.medium(), empty, LABEL_SIZE, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                        context.getMatrices().peek().getPositionMatrix(),
                        MenuStyle.centerMsdfTextX(MsdfFonts.medium(), empty, LABEL_SIZE, viewport.x, viewport.width),
                        MenuStyle.centerMsdfTextY(LABEL_SIZE, viewport.y, viewport.height), 0.0F
                );
            }
            for (int i = 0; i < items.size(); i++) {
                CatalogItem item = items.get(i);
                Rect bounds = layout.cardRect(i, smoothedCatalogScroll);
                float cardX = bounds.x;
                float cardY = bounds.y;
                float cardW = bounds.width;
                float cardH = bounds.height;
                if (bounds.bottom() < viewport.y || bounds.y > viewport.bottom()) {
                    continue;
                }
                boolean available = CosmeticsState.getInstance().isAvailable(item.id);
                boolean selected = item.id.equalsIgnoreCase(previewSelection);
                boolean equipped = CosmeticsState.getInstance().isEquipped(item.id);
                boolean hovered = viewport.contains(mouseX, mouseY) && bounds.contains(mouseX, mouseY);
                CardAnimations animations = cardAnimations.computeIfAbsent(
                        item.id.toLowerCase(Locale.ROOT), ignored -> new CardAnimations(hovered, selected)
                );
                animations.hover.setDirection(hovered ? Direction.FORWARDS : Direction.BACKWARDS);
                animations.selection.setDirection(selected ? Direction.FORWARDS : Direction.BACKWARDS);
                float hoverProgress = animations.hover.getOutputFloat();
                float selectionProgress = animations.selection.getOutputFloat();

                int fill = !available ? MenuStyle.CARD_DISABLED : MenuStyle.CARD_BG;
                fill = MenuStyle.mix(fill, MenuStyle.TEXT_PRIMARY, hoverProgress * 0.055F);
                int selectedBorder = MenuStyle.mix(MenuStyle.BORDER_LIGHT, MenuStyle.CHIP_ACTIVE, 0.72F);
                int border = MenuStyle.mix(MenuStyle.BORDER, selectedBorder, selectionProgress);

                rectangle.render(ShapeProperties.create(context.getMatrices(), cardX, cardY, cardW, cardH)
                        .round(4.0F).thickness(1.5F + 0.7F * selectionProgress)
                        .outlineColor(applyGlobalAlpha(border)).color(applyGlobalAlpha(fill)).build());

                String label = fitText(MsdfFonts.medium(), catalogItemLabel(item), CARD_LABEL_SIZE, cardW - GAP * 2.0F);
                int textColor = !available ? MenuStyle.TEXT_MUTED : MenuStyle.TEXT_PRIMARY;
                visibleCards.add(new VisibleCard(
                        item, cardX, cardY, cardW, cardH,
                        available, selected, equipped, selectionProgress, label, textColor
                ));
            }

            // Retain the two-capture budget and static per-cosmetic cache.
            BatchedRectangle.flushIfBatching();
            catalogCaptureBudget = 2;
            for (VisibleCard card : visibleCards) {
                if (!card.available) continue;
                Rect thumbnail = layout.thumbnailRect(new Rect(card.x, card.y, card.width, card.height));
                renderCatalogModelPreview(
                        context, card.item.id,
                        thumbnail.x, thumbnail.y, thumbnail.width, thumbnail.height
                );
            }
            context.draw();

            // Submit text and markers after models so thumbnails cannot cover UI.
            for (VisibleCard card : visibleCards) {
                MsdfRenderer.renderText(
                        MsdfFonts.medium(), card.label, CARD_LABEL_SIZE,
                        applyGlobalAlpha(card.textColor),
                        context.getMatrices().peek().getPositionMatrix(),
                        card.x + GAP,
                        MenuStyle.centerMsdfTextY(CARD_LABEL_SIZE, card.y + card.height - INSET - GAP, INSET), 0.0F
                );

                if (!card.equipped && !card.available) {
                    String missing = fitText(MsdfFonts.bold(), Lang.t("cosmetics.missing_suffix"),
                            4.2F, card.width - GAP * 2.0F);
                    MsdfRenderer.renderText(
                            MsdfFonts.bold(), missing, 4.2F, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                            context.getMatrices().peek().getPositionMatrix(),
                            card.x + card.width - MsdfFonts.bold().getWidth(missing, 4.2F) - GAP,
                            card.y + UNIT, 0.0F
                    );
                } else if (card.selected && !card.equipped) {
                    rectangle.render(ShapeProperties.create(
                                    context.getMatrices(),
                                    card.x + card.width - INSET, card.y + UNIT,
                                    UNIT, UNIT)
                            .round(UNIT / 2.0F).color(applyGlobalAlpha(MenuStyle.withAlpha(
                                    MenuStyle.CHIP_ACTIVE, card.selectionProgress))).build());
                }
            }

            BatchedRectangle.flushIfBatching();
            RenderSystem.disableDepthTest();
            context.getMatrices().push();
            try {
                context.getMatrices().translate(0.0F, 0.0F, 600.0F);
                for (VisibleCard card : visibleCards) {
                    if (card.equipped) {
                        renderEquippedBadge(context, card.x, card.y, card.width);
                    }
                }
                BatchedRectangle.flushIfBatching();
            } finally {
                context.getMatrices().pop();
            }
        } finally {
            BatchedRectangle.flushIfBatching();
            Main.getInstance().getScissorManager().pop();
        }
        renderCatalogScrollbar(context, layout, maxScroll);
    }

    private void renderEquippedBadge(DrawContext context, float cardX, float cardY, float cardW) {
        String worn = Lang.t("cosmetics.equipped");
        float badgeW = MsdfFonts.bold().getWidth(worn, 3.9F) + GAP;
        float badgeX = cardX + cardW - badgeW - UNIT;
        rectangle.render(ShapeProperties.create(
                        context.getMatrices(), badgeX, cardY + UNIT, badgeW, GAP)
                .round(UNIT / 2.0F)
                .color(applyGlobalAlpha(MenuStyle.mix(MenuStyle.PANEL_CHIP, MenuStyle.TEXT_PRIMARY, 0.12F)))
                .build());
        MsdfRenderer.renderText(
                MsdfFonts.bold(), worn, 3.9F,
                applyGlobalAlpha(MenuStyle.TEXT_PRIMARY),
                context.getMatrices().peek().getPositionMatrix(),
                MenuStyle.centerMsdfTextX(
                        MsdfFonts.bold(), worn, 3.9F, badgeX, badgeW),
                MenuStyle.centerMsdfTextY(3.9F, cardY + UNIT, GAP),
                0.0F
        );
    }

    private void renderCatalogScrollbar(DrawContext context, Layout layout, double maxScroll) {
        if (maxScroll <= 0.0D) return;
        Rect viewport = layout.catalog;
        float thumbHeight = Math.max(INSET, viewport.height * viewport.height / (viewport.height + (float) maxScroll));
        float progress = (float) (-smoothedCatalogScroll / maxScroll);
        float thumbY = viewport.y + (viewport.height - thumbHeight) * progress;
        // The indicator lives in the standard outer gutter, leaving card
        // widths and the category strip on the same right alignment.
        rectangle.render(ShapeProperties.create(context.getMatrices(), viewport.right() + UNIT,
                        thumbY, UNIT / 2.0F, thumbHeight)
                .round(UNIT / 4.0F).color(applyGlobalAlpha(MenuStyle.BORDER_LIGHT)).build());
    }

    private static String catalogItemLabel(CatalogItem item) {
        return item.label;
    }

    private void renderCatalogModelPreview(DrawContext context, String selection,
                                           float previewX, float previewY, float previewW, float previewH) {
        if (globalAlpha < 0.02F) return;
        String normalizedSelection = selection.toLowerCase(Locale.ROOT);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) {
            CosmeticsRenderer.renderCatalogModel(
                    context, selection,
                    previewX, previewY, previewW, previewH,
                    globalAlpha
            );
            return;
        }
        if (livePreviewFallback.contains(normalizedSelection)) {
            CosmeticsRenderer.renderCatalogModel(
                    context, selection,
                    previewX, previewY, previewW, previewH,
                    globalAlpha
            );
            return;
        }

        float framebufferScale = (float) client.getWindow().getScaleFactor();
        Object cacheKey = catalogPreviewCacheKeys.computeIfAbsent(
                normalizedSelection, ignored -> new Object()
        );
        CardSnapshotCache.Snapshot snapshot = CardSnapshotCache.getOrCreate(
                cacheKey,
                Math.max(1, Math.round(previewW * framebufferScale)),
                Math.max(1, Math.round(previewH * framebufferScale)),
                true
        );
        int visualHash = 31 * normalizedSelection.hashCode()
                + CosmeticsState.typeOf(selection).ordinal();
        if (!snapshot.populated || snapshot.hash != visualHash) {
            // Several synchronous captures + GPU readbacks in a single frame
            // is what stuttered while scrolling; defer the rest to next frame.
            if (catalogCaptureBudget <= 0) return;
            catalogCaptureBudget--;
            boolean rendered = false;
            boolean captureCompleted = false;
            CardSnapshotCache.beginCapture(snapshot, previewW, previewH);
            try {
                // Use a genuinely card-local DrawContext. Mutating the
                // page's shared MatrixStack was not sufficient because its
                // provider retained the outer GUI pass state; that produced
                // transparent snapshots even for plain cape textures.
                DrawContext captureContext = new DrawContext(
                        client,
                        client.getBufferBuilders().getEntityVertexConsumers()
                );
                rendered = CosmeticsRenderer.renderCatalogModel(
                        captureContext, selection,
                        0.0F, 0.0F, previewW, previewH,
                        1.0F
                );
                captureContext.draw();
                captureCompleted = true;
            } finally {
                CardSnapshotCache.endCapture(captureCompleted && rendered);
            }
            // A model may still be loading/invalid on the first catalog
            // frame. Do not permanently cache that transparent attempt.
            if (rendered && CardSnapshotCache.hasVisiblePixels(snapshot)) {
                snapshot.hash = visualHash;
            } else {
                snapshot.populated = false;
                livePreviewFallback.add(normalizedSelection);
            }
        }
        CardSnapshotCache.blit(
                context, snapshot,
                previewX, previewY, previewW, previewH,
                globalAlpha
        );
    }

    private void renderPreview(DrawContext context, Layout layout, int mouseX, int mouseY) {
        Rect panel = layout.previewPanel;
        rectangle.render(ShapeProperties.create(context.getMatrices(), panel.x, panel.y, panel.width, panel.height)
                .round(UNIT).thickness(1.5F)
                .outlineColor(applyGlobalAlpha(MenuStyle.BORDER))
                .color(applyGlobalAlpha(MenuStyle.mix(MenuStyle.PANEL_BG, MenuStyle.CARD_BG, 0.42F))).build());

        String name = fitText(MsdfFonts.bold(), CosmeticsState.displayNameFor(previewSelection), 7.4F, layout.name.width);
        MsdfRenderer.renderText(
                MsdfFonts.bold(), name, 7.4F, applyGlobalAlpha(MenuStyle.TEXT_PRIMARY),
                context.getMatrices().peek().getPositionMatrix(), layout.name.x,
                MenuStyle.centerMsdfTextY(7.4F, layout.name.y, layout.name.height), 0.0F
        );

        renderPlayerPreview(context, layout);
        String rotate = Lang.t(draggingPreview ? "cosmetics.rotate" : "cosmetics.drag_to_rotate");
        rotate = fitText(MsdfFonts.medium(), rotate, 4.2F, layout.playerViewport.width - GAP * 2.0F);
        MsdfRenderer.renderText(
                MsdfFonts.medium(), rotate, 4.2F, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                context.getMatrices().peek().getPositionMatrix(),
                MenuStyle.centerMsdfTextX(MsdfFonts.medium(), rotate, 4.2F,
                        layout.playerViewport.x, layout.playerViewport.width),
                layout.playerViewport.bottom() + 1.0F, 0.0F
        );

        CosmeticsState state = CosmeticsState.getInstance();
        if (CosmeticsState.isWing(previewSelection)) {
            String hide = fitText(MsdfFonts.medium(), Lang.t("cosmetics.hide_elytra"), 5.1F,
                    layout.hideRow.width - layout.toggle.width - GAP);
            MsdfRenderer.renderText(
                    MsdfFonts.medium(), hide, 5.1F,
                    applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                    context.getMatrices().peek().getPositionMatrix(), layout.hideRow.x,
                    MenuStyle.centerMsdfTextY(5.1F, layout.hideRow.y, layout.hideRow.height), 0.0F
            );
            positionHideElytraToggle(layout);
            hideElytraToggle.setAlpha(globalAlpha);
            hideElytraToggle.setState(state.isHideElytra());
            hideElytraToggle.render(context, mouseX, mouseY, 0.0F);

            drawMotionSlider(context, layout, mouseX);
        }

        boolean equipped = state.isEquipped(previewSelection);
        boolean enabled = equipped || state.isAvailable(previewSelection);
        Rect actionBounds = layout.action;
        boolean hovered = enabled && actionBounds.contains(mouseX, mouseY);
        actionHoverAnimation.setDirection(hovered ? Direction.FORWARDS : Direction.BACKWARDS);
        float hoverProgress = actionHoverAnimation.getOutputFloat();
        int buttonColor = !enabled ? MenuStyle.CARD_DISABLED
                : equipped ? MenuStyle.PANEL_CHIP : MenuStyle.CHIP_ACTIVE;
        int hoverFill = equipped
                ? MenuStyle.mix(MenuStyle.PANEL_CHIP, MenuStyle.CHIP_ACTIVE, 0.34F)
                : MenuStyle.mix(MenuStyle.CHIP_ACTIVE, MenuStyle.TEXT_PRIMARY, 0.20F);
        if (enabled) buttonColor = MenuStyle.mix(buttonColor, hoverFill, hoverProgress);
        int outline = !enabled || equipped ? MenuStyle.BORDER_LIGHT : MenuStyle.CHIP_ACTIVE;
        int hoverOutline = equipped
                ? MenuStyle.mix(MenuStyle.BORDER_LIGHT, MenuStyle.CHIP_ACTIVE, 0.72F)
                : MenuStyle.mix(MenuStyle.CHIP_ACTIVE, MenuStyle.TEXT_PRIMARY, 0.24F);
        if (enabled) outline = MenuStyle.mix(outline, hoverOutline, hoverProgress);
        rectangle.render(ShapeProperties.create(context.getMatrices(), actionBounds.x, actionBounds.y,
                         actionBounds.width, actionBounds.height)
                .round(UNIT).thickness(1.0F + hoverProgress * 0.35F)
                .outlineColor(applyGlobalAlpha(outline))
                .color(applyGlobalAlpha(buttonColor)).build());
        String action = Lang.t(!enabled ? "cosmetics.unavailable" : equipped ? "cosmetics.remove" : "cosmetics.equip");
        MsdfRenderer.renderText(
                MsdfFonts.bold(), action, 6.2F, applyGlobalAlpha(enabled ? MenuStyle.TEXT_PRIMARY : MenuStyle.TEXT_MUTED),
                context.getMatrices().peek().getPositionMatrix(),
                MenuStyle.centerMsdfTextX(MsdfFonts.bold(), action, 6.2F, actionBounds.x, actionBounds.width),
                MenuStyle.centerMsdfTextY(6.2F, actionBounds.y, actionBounds.height), 0.0F
        );
    }

    private void positionHideElytraToggle(Layout layout) {
        hideElytraToggle.position(layout.toggle.x, layout.toggle.y);
    }

    private void renderPlayerPreview(DrawContext context, Layout layout) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        Rect viewport = layout.playerViewport;
        if (player == null || !CosmeticsState.getInstance().isAvailable(previewSelection)) {
            String unavailable = fitText(MsdfFonts.medium(), Lang.t(player == null
                    ? "cosmetics.enter_world" : "cosmetics.model_missing"), 4.8F, viewport.width - GAP * 2.0F);
            MsdfRenderer.renderText(
                    MsdfFonts.medium(), unavailable, 4.8F, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                    context.getMatrices().peek().getPositionMatrix(),
                    MenuStyle.centerMsdfTextX(MsdfFonts.medium(), unavailable, 4.8F,
                            viewport.x, viewport.width),
                    MenuStyle.centerMsdfTextY(4.8F, viewport.y, viewport.height), 0.0F
            );
            return;
        }

        // Clip the final cached quad AND the live fallback to the fitting
        // room. Snapshot capture itself keeps its own GL-state boundary.
        BatchedRectangle.flushIfBatching();
        Main.getInstance().getScissorManager().push(
                context.getMatrices().peek().getPositionMatrix(),
                viewport.x, viewport.y, viewport.width, viewport.height
        );
        try {
            renderPlayerPreviewEntity(context, player, viewport.centerX(), layout.previewBottom,
                    layout.previewScale, globalAlpha);
            context.draw();
        } finally {
            BatchedRectangle.flushIfBatching();
            Main.getInstance().getScissorManager().pop();
            RenderSystem.disableDepthTest();
        }
    }

    private void renderPlayerPreviewEntity(
            DrawContext context,
            ClientPlayerEntity player,
            float centerX,
            float bottomY,
            float previewScale,
            float alpha
    ) {
        BatchedRectangle.flushIfBatching();
        MinecraftClient client = MinecraftClient.getInstance();
        if (livePlayerPreview || client.getWindow() == null) {
            drawPlayerPreviewEntity(context, player, centerX, bottomY, previewScale, alpha);
            return;
        }
        // The player plus an imported cosmetic is the most expensive thing in
        // the menu; it is redrawn into a transparent snapshot at a fixed rate
        // (or at once on selection/rotation changes) and blitted otherwise.
        // The cache validates a small probe at the snapshot centre. Keep
        // that centre on the torso (one model unit above the feet) at every
        // layout scale; fixed vertical bounds miss the compact player.
        float boxAbove = previewScale * 3.0F;
        float boxBelow = previewScale;
        float boxX = centerX - PLAYER_PREVIEW_HALF_WIDTH;
        float boxY = bottomY - boxAbove;
        float boxW = PLAYER_PREVIEW_HALF_WIDTH * 2.0F;
        float boxH = boxAbove + boxBelow;
        float framebufferScale = (float) client.getWindow().getScaleFactor();
        CardSnapshotCache.Snapshot snapshot = CardSnapshotCache.getOrCreate(
                playerPreviewCacheKey,
                Math.max(1, Math.round(boxW * framebufferScale)),
                Math.max(1, Math.round(boxH * framebufferScale)),
                true
        );
        int hash = 31 * (31 * previewSelection.toLowerCase(Locale.ROOT).hashCode()
                + Float.floatToIntBits(previewYaw)) + Float.floatToIntBits(previewScale);
        long now = System.nanoTime();
        if (!snapshot.populated || snapshot.hash != hash
                || now - lastPlayerPreviewCaptureNs >= PLAYER_PREVIEW_REFRESH_NS) {
            boolean captured = false;
            CardSnapshotCache.beginCapture(snapshot, boxW, boxH);
            try {
                DrawContext captureContext = new DrawContext(
                        client, client.getBufferBuilders().getEntityVertexConsumers()
                );
                drawPlayerPreviewEntity(captureContext, player, centerX - boxX, bottomY - boxY, previewScale, 1.0F);
                captureContext.draw();
                captured = true;
            } finally {
                CardSnapshotCache.endCapture(captured);
            }
            snapshot.hash = hash;
            lastPlayerPreviewCaptureNs = now;
            if (!playerPreviewValidated) {
                playerPreviewValidated = true;
                if (!CardSnapshotCache.hasVisiblePixels(snapshot)) {
                    // A shader pipeline redirected the capture; stay live.
                    livePlayerPreview = true;
                    drawPlayerPreviewEntity(context, player, centerX, bottomY, previewScale, alpha);
                    return;
                }
            }
        }
        CardSnapshotCache.blitPremultiplied(context, snapshot, boxX, boxY, boxW, boxH, alpha);
    }

    private void drawPlayerPreviewEntity(
            DrawContext context,
            ClientPlayerEntity player,
            float centerX,
            float bottomY,
            float previewScale,
            float alpha
    ) {
        Quaternionf bodyRotation = new Quaternionf()
                .rotateZ((float) Math.PI)
                .rotateY((float) Math.toRadians(previewYaw));
        // Layout fits the available stage once; dragging never changes size.
        EntityPose previousPose = player.getPose();
        try {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
            player.setPose(EntityPose.STANDING);
            CosmeticsRenderer.renderPreview(previewSelection, alpha, previewYaw, () ->
                    InventoryScreen.drawEntity(
                            context, centerX, bottomY, previewScale,
                            new Vector3f(0.0F, 0.0F, 0.0F),
                            bodyRotation, new Quaternionf(), player
                    )
            );
        } finally {
            player.setPose(previousPose);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static String fitText(MsdfFont font, String text, float size, float maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0.0F) return "";
        if (font.getWidth(text, size) <= maxWidth) return text;
        String ellipsis = "…";
        if (font.getWidth(ellipsis, size) > maxWidth) return "";
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String clipped = text.substring(0, end).stripTrailing() + ellipsis;
            if (font.getWidth(clipped, size) <= maxWidth) return clipped;
        }
        return ellipsis;
    }

    private void drawMotionSlider(DrawContext context, Layout layout, int mouseX) {
        if (draggingMotion) updateMotion(mouseX, layout);
        CosmeticsState state = CosmeticsState.getInstance();
        float target = layout.slider.width * state.getWingMotion() / 16.0F;
        if (sliderAnimation < 0.0D) sliderAnimation = target;
        sliderAnimation = MathUtil.interpolateSmooth(2.5D, sliderAnimation, target);
        drawSliderControl(context, layout.motionRow, layout.slider, Lang.t("cosmetics.wing_motion"),
                String.format(Locale.ROOT, "%.1f°", state.getWingMotion()), (float) sliderAnimation);
    }

    private void drawSliderControl(DrawContext context, Rect row, Rect slider,
                                   String label, String value, float animatedPosition) {
        float textSize = 4.8F;
        float valueWidth = MsdfFonts.medium().getWidth(value, textSize);
        String fittedLabel = fitText(MsdfFonts.medium(), label, textSize, row.width - valueWidth - GAP);
        float labelY = MenuStyle.centerMsdfTextY(textSize, row.y, GAP);
        MsdfRenderer.renderText(MsdfFonts.medium(), fittedLabel, textSize, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                context.getMatrices().peek().getPositionMatrix(), row.x, labelY, 0.0F);
        MsdfRenderer.renderText(MsdfFonts.medium(), value, textSize, applyGlobalAlpha(MenuStyle.TEXT_MUTED),
                context.getMatrices().peek().getPositionMatrix(), row.right() - valueWidth, labelY, 0.0F);

        float trackY = slider.centerY();
        float fillWidth = MathHelper.clamp(animatedPosition, 0.0F, slider.width);
        int fill = applyGlobalAlpha(MenuStyle.mix(MenuStyle.BORDER_LIGHT, MenuStyle.TEXT_PRIMARY, 0.65F));
        rectangle.render(ShapeProperties.create(context.getMatrices(), slider.x, trackY - 1.0F, slider.width, 2.0F)
                .round(1.0F).color(applyGlobalAlpha(MenuStyle.BORDER_LIGHT)).build());
        if (fillWidth > 0.0F) {
            rectangle.render(ShapeProperties.create(context.getMatrices(), slider.x, trackY - 1.0F, fillWidth, 2.0F)
                    .round(1.0F).color(fill).build());
        }
        rectangle.render(ShapeProperties.create(context.getMatrices(), slider.x + fillWidth - UNIT, trackY - UNIT, GAP, GAP)
                .round(UNIT).thickness(1.0F)
                .outlineColor(applyGlobalAlpha(MenuStyle.PANEL_BG)).color(fill).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!open || button != 0) return false;
        Layout layout = layout();

        for (int i = 0; i < CATEGORIES.length; i++) {
            if (layout.categoryRect(i).contains(mouseX, mouseY)) {
                category = CATEGORIES[i];
                catalogScroll = 0.0D;
                smoothedCatalogScroll = 0.0D;
                playButtonClickSound();
                return true;
            }
        }

        List<CatalogItem> items = allCatalogItems();
        if (!layout.catalog.contains(mouseX, mouseY)) {
            items = List.of();
        }
        for (int i = 0; i < items.size(); i++) {
            CatalogItem item = items.get(i);
            if (layout.cardRect(i, smoothedCatalogScroll).contains(mouseX, mouseY)) {
                if (CosmeticsState.getInstance().isAvailable(item.id)) {
                    previewSelection = item.id;
                    draggingPreview = false;
                    draggingMotion = false;
                    playButtonClickSound();
                }
                return true;
            }
        }

        if (layout.playerViewport.contains(mouseX, mouseY)) {
            draggingPreview = true;
            return true;
        }

        if (CosmeticsState.isWing(previewSelection)) {
            positionHideElytraToggle(layout);
            if (hideElytraToggle.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (layout.slider.contains(mouseX, mouseY)) {
                draggingMotion = true;
                updateMotion(mouseX, layout);
                return true;
            }
        }

        if (layout.action.contains(mouseX, mouseY)) {
            CosmeticsState state = CosmeticsState.getInstance();
            boolean alreadyEquipped = state.isEquipped(previewSelection);
            if (!alreadyEquipped && !state.isAvailable(previewSelection)) return true;
            if (alreadyEquipped) {
                state.setEquipped(previewSelection, false);
            } else {
                state.setSelected(previewSelection);
                state.setEquipped(previewSelection, true);
            }
            playButtonClickSound();
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (!open || button != 0) return false;
        if (draggingPreview) {
            previewYaw += (float) deltaX * 2.2F;
            return true;
        }
        if (draggingMotion) {
            updateMotion(mouseX, layout());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingPreview || draggingMotion)) {
            draggingPreview = false;
            draggingMotion = false;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!open) return false;
        Layout layout = layout();
        if (!layout.catalog.contains(mouseX, mouseY)) {
            return false;
        }
        double maxScroll = catalogMaxScroll(layout, allCatalogItems().size());
        if (maxScroll <= 0.0D) return false;
        catalogScroll = Math.max(
                -maxScroll,
                Math.min(0.0D, catalogScroll + amount * (GAP * 4.0D))
        );
        return true;
    }

    private void updateMotion(double mouseX, Layout layout) {
        float progress = (float) ((mouseX - layout.slider.x) / layout.slider.width);
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float stepped = Math.round(progress * 32.0F) / 2.0F;
        CosmeticsState.getInstance().setWingMotion(stepped);
    }

    private static double catalogMaxScroll(Layout layout, int itemCount) {
        int rows = (itemCount + layout.columns - 1) / layout.columns;
        float contentHeight = rows <= 0
                ? 0.0F
                : rows * layout.cardHeight + (rows - 1) * GAP;
        return Math.max(0.0F, contentHeight - layout.catalog.height);
    }

    private List<CatalogItem> allCatalogItems() {
        List<CatalogItem> items = new java.util.ArrayList<>();
        for (CosmeticsState.CosmeticEntry entry : CosmeticsState.getInstance().getCatalog()) {
            if (!"ALL".equals(category) && !switch (category) {
                case "WINGS" -> entry.category() == CosmeticsCatalog.Category.WINGS;
                case "HATS" -> entry.category() == CosmeticsCatalog.Category.HATS;
                case "ACCESSORIES" -> entry.category() == CosmeticsCatalog.Category.ACCESSORIES;
                default -> false;
            }) continue;
            items.add(new CatalogItem(entry.name(), CosmeticsState.displayNameFor(entry.name())));
        }
        return items;
    }

    private Layout layout() {
        float contentX = x + INSET;
        float contentWidth = width - INSET * 2.0F;
        Rect heading = new Rect(contentX, y + HEADER_OFFSET, contentWidth, GAP);
        float bodyTop = heading.bottom() + GAP;
        float bodyHeight = y + height - INSET - bodyTop;
        float previewWidth = MathHelper.clamp(Math.round(contentWidth * 0.36F / UNIT) * UNIT,
                UNIT * 36.0F, UNIT * 40.0F);
        Rect panel = new Rect(contentX, bodyTop, previewWidth, bodyHeight);
        float catalogX = panel.right() + GAP;
        float catalogWidth = contentWidth - previewWidth - GAP;
        Rect categories = new Rect(catalogX, bodyTop, catalogWidth, CATEGORY_HEIGHT);
        Rect catalog = new Rect(catalogX, categories.bottom() + GAP, catalogWidth,
                panel.bottom() - categories.bottom() - GAP);
        int columns = catalogWidth >= UNIT * 60.0F + GAP * 2.0F ? 3 : 2;
        float cardWidth = (catalogWidth - GAP * (columns - 1)) / columns;

        float controlsX = panel.x + INSET;
        float controlsWidth = panel.width - INSET * 2.0F;
        Rect name = new Rect(controlsX, panel.y + INSET, controlsWidth, INSET);
        Rect action = new Rect(controlsX, panel.bottom() - INSET - ACTION_HEIGHT, controlsWidth, ACTION_HEIGHT);
        boolean wing = CosmeticsState.isWing(previewSelection);
        float controlsHeight = wing ? INSET + UNIT + ACTION_HEIGHT : 0.0F;
        float controlsTop = action.y - GAP - controlsHeight;
        Rect hideRow = new Rect(controlsX, controlsTop, controlsWidth, wing ? INSET : 0.0F);
        Rect toggle = new Rect(hideRow.right() - CheckComponent.getToggleWidth(),
                hideRow.y + (hideRow.height - CheckComponent.getToggleHeight()) / 2.0F,
                CheckComponent.getToggleWidth(), wing ? CheckComponent.getToggleHeight() : 0.0F);
        Rect motionRow = new Rect(controlsX, hideRow.bottom() + UNIT, controlsWidth, wing ? ACTION_HEIGHT : 0.0F);
        // Retain the empty slot for compatibility with the current layout
        // record while this direct-model catalog has no pet controls.
        Rect followRow = new Rect(controlsX, controlsTop, controlsWidth, 0.0F);
        Rect slider = new Rect(controlsX, motionRow.bottom() - INSET, controlsWidth, wing ? INSET : 0.0F);
        float playerTop = name.bottom() + UNIT;
        float playerBottom = controlsHeight > 0.0F ? controlsTop - GAP : action.y - GAP;
        Rect playerViewport = new Rect(panel.x + UNIT, playerTop, panel.width - GAP, playerBottom - playerTop);
        float previewScale = Math.min(43.0F, Math.min((playerViewport.height - GAP) / 2.0F,
                (playerViewport.width - GAP) / 3.0F));
        float previewBottom = Math.min(
                playerViewport.centerY() + previewScale * 1.45F,
                playerViewport.bottom() - GAP
        );
        return new Layout(
                heading, panel, categories, catalog, name, playerViewport,
                hideRow, toggle, motionRow, followRow, slider, action,
                columns, cardWidth, CARD_HEIGHT, previewScale, previewBottom
        );
    }

    private record CatalogItem(String id, String label) {
    }

    private record VisibleCard(
            CatalogItem item,
            float x,
            float y,
            float width,
            float height,
            boolean available,
            boolean selected,
            boolean equipped,
            float selectionProgress,
            String label,
            int textColor
    ) {
    }

    private record Rect(float x, float y, float width, float height) {
        private float right() { return x + width; }
        private float bottom() { return y + height; }
        private float centerX() { return x + width / 2.0F; }
        private float centerY() { return y + height / 2.0F; }
        private boolean contains(double mouseX, double mouseY) {
            return width > 0.0F && height > 0.0F && MathUtil.isHovered(mouseX, mouseY, x, y, width, height);
        }
    }

    private record Layout(
            Rect heading,
            Rect previewPanel,
            Rect categories,
            Rect catalog,
            Rect name,
            Rect playerViewport,
            Rect hideRow,
            Rect toggle,
            Rect motionRow,
            Rect followRow,
            Rect slider,
            Rect action,
            int columns,
            float cardWidth,
            float cardHeight,
            float previewScale,
            float previewBottom
    ) {
        private Rect categoryRect(int index) {
            float tabWidth = (categories.width - UNIT * 2.0F - UNIT * (CATEGORIES.length - 1)) / CATEGORIES.length;
            return new Rect(categories.x + UNIT + index * (tabWidth + UNIT), categories.y + UNIT,
                    tabWidth, categories.height - UNIT * 2.0F);
        }

        private Rect cardRect(int index, double scroll) {
            return new Rect(catalog.x + (index % columns) * (cardWidth + GAP),
                    catalog.y + (index / columns) * (cardHeight + GAP) + (float) scroll,
                    cardWidth, cardHeight);
        }

        private Rect thumbnailRect(Rect card) {
            return new Rect(card.x + GAP, card.y + INSET, card.width - GAP * 2.0F,
                    card.height - INSET * 3.0F);
        }
    }

    private static final class CardAnimations {
        private final Animation hover = new DecelerateAnimation().setMs(150).setValue(1);
        private final Animation selection = new DecelerateAnimation().setMs(180).setValue(1);

        private CardAnimations(boolean hovered, boolean selected) {
            hover.setDirectionAndFinish(hovered ? Direction.FORWARDS : Direction.BACKWARDS);
            selection.setDirectionAndFinish(selected ? Direction.FORWARDS : Direction.BACKWARDS);
        }
    }
}
