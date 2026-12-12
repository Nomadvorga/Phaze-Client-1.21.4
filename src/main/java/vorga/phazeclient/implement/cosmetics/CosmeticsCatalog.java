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
            new Definition("red_dragon_wings", "Red_Dragon_Wings.bbmodel",
                    CosmeticsState.CosmeticType.WING, Category.WINGS, ""),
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
                    CosmeticsState.CosmeticType.HAT, Category.ACCESSORIES, ""),
            new Definition("dark_flame", "dark_flame.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            new Definition("void_rings", "void_rings.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            new Definition("spectral_mist", "spectral_mist.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),

            // 27 Custom 64x64 Animated Cosmetics
            new Definition("clockwork_brass_wings", "clockwork_brass_wings.bbmodel", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            new Definition("origami_paper_wings", "origami_paper_wings.bbmodel", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            new Definition("abyssal_jellyfish_wings", "abyssal_jellyfish_wings.bbmodel", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),

            new Definition("kitsune_nine_tails", "kitsune_nine_tails.bbmodel", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            new Definition("mecha_scorpion_tail", "mecha_scorpion_tail.bbmodel", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            new Definition("koi_ribbon_tail", "koi_ribbon_tail.bbmodel", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),

            new Definition("runic_wrist_rings", "runic_wrist_rings.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            new Definition("frost_crystal_aura", "frost_crystal_aura.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            new Definition("shadow_flame_wisps", "shadow_flame_wisps.bbmodel", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),

            new Definition("dragon_claw_gauntlets", "dragon_claw_gauntlets.bbmodel", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            new Definition("bear_paw_mittens", "bear_paw_mittens.bbmodel", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            new Definition("tesla_alchemist_gloves", "tesla_alchemist_gloves.bbmodel", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),

            new Definition("winged_hermes_boots", "winged_hermes_boots.bbmodel", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            new Definition("rocket_thruster_boots", "rocket_thruster_boots.bbmodel", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            new Definition("mossy_mushroom_boots", "mossy_mushroom_boots.bbmodel", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),

            new Definition("planetary_orrery_aura", "planetary_orrery_aura.bbmodel", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            new Definition("spirit_lanterns_aura", "spirit_lanterns_aura.bbmodel", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            new Definition("firefly_vortex_aura", "firefly_vortex_aura.bbmodel", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),

            new Definition("brass_diving_helmet", "brass_diving_helmet.bbmodel", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            new Definition("giant_toadstool_hat", "giant_toadstool_hat.bbmodel", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            new Definition("samurai_kabuto_helmet", "samurai_kabuto_helmet.bbmodel", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),

            new Definition("neko_bell_collar", "neko_bell_collar.bbmodel", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            new Definition("shoulder_owl_pet", "shoulder_owl_pet.bbmodel", CosmeticsState.CosmeticType.NECK, Category.PETS, "body_attachment"),
            new Definition("potion_bandolier", "potion_bandolier.bbmodel", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),

            new Definition("cyberpunk_tech_jacket", "cyberpunk_tech_jacket.bbmodel", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            new Definition("oversized_cozy_hoodie", "oversized_cozy_hoodie.bbmodel", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            new Definition("captain_coat_cape", "captain_coat_cape.bbmodel", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment")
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
        ACCESSORIES,
        GLOVES,
        HAND_EFFECTS,
        BOOTS,
        HALOS,
        BACK_WINGS,
        PETS,
        TAILS,
        TRAILS,
        AURAS,
        JACKETS
    }
}
