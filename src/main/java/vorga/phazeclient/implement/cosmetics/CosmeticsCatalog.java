package vorga.phazeclient.implement.cosmetics;

import java.util.List;

/** Explicit metadata for the bundled Blockbench models; local files are never discovered. */
public final class CosmeticsCatalog {
    private static final List<Definition> ENTRIES = List.of(
            // Wings
            new Definition("amber_monarch_wings", "Amber_Monarch_Wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
            new Definition("angel_wings", "angel_wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
            new Definition("butterfly_wings", "butterfly_wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
            new Definition("demon_wings", "demon_wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
            // This model includes a wraparound harness. The generic wing pivot
            // puts its chest straps inside the torso; move them just past its front.
            new Definition("red_dragon_wings", "Red_Dragon_Wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, "", -0.28F),
            new Definition("skeleton_wings", "skeleton_wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
            new Definition("small_angel_wings", "small_angel_wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),

            // Hats
            new Definition("beanie_snow", "beanie_snow.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("bunny", "bunny.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("dark_crown", "dark_crown.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("frog", "frog.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("gold_crown", "gold_crown.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("pumpkin", "pumpkin.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("raccoon_hat", "Raccoon_Hat.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            new Definition("rainy_day_frog_hood", "Rainy_Day_Frog_Hood.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            new Definition("reindeer", "reindeer.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("santa", "santa.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("shark", "shark.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("snowman", "snowman.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),
            new Definition("witch", "witch.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.HATS, ""),

            // Accessories are represented as HAT models for attachment/rendering.
            new Definition("angel", "angel.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.ACCESSORIES, ""),
            new Definition("cat_black", "cat_black.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.ACCESSORIES, ""),
            new Definition("cat_headphones", "cat_headphones.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.ACCESSORIES, ""),
            new Definition("devil", "devil.bbmodel",
                    CosmeticsState.CosmeticType.HAT, Category.ACCESSORIES, "")
    );

    private CosmeticsCatalog() {
    }

    public static List<Definition> entries() {
        return ENTRIES;
    }

    public static Definition find(String id) {
        if (id == null) return null;
        for (Definition entry : ENTRIES) {
            if (entry.id().equalsIgnoreCase(id)) return entry;
        }
        return null;
    }

    public record Definition(
            String id,
            String fileName,
            CosmeticsState.CosmeticType type,
            Category category,
            String attachmentGroup,
            float attachmentDepthAdjustment
    ) {
        public Definition(String id, String fileName, CosmeticsState.CosmeticType type,
                          Category category, String attachmentGroup) {
            this(id, fileName, type, category, attachmentGroup, 0.0F);
        }
    }

    public enum Category {
        WINGS,
        HATS,
        ACCESSORIES
    }
}
