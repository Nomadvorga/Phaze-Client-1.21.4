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
            new Definition("captain_coat_cape", "captain_coat_cape.bbmodel", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),

            // Winter and New Year
            bundled("snowflake_ice_crystal_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("peppermint_candy_cane_ribbon_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("icicle_mantle_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("aurora_borealis_halo", CosmeticsState.CosmeticType.HALO, Category.HALOS, "head_attachment"),
            bundled("glass_snowglobe_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("gingerbread_cookie_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("polar_bear_fluffy_mittens", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("figure_ice_skates_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("knit_frost_scarf", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("nutcracker_tall_shako_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("fur_ushanka_earflap_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("wrapped_gift_box_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("pine_garland_fairy_lights_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("swirling_snowflakes_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("ice_shatter_hand_effect", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            bundled("hot_cocoa_mug_charm", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("jingle_bell_anklet_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("quilted_puffer_winter_parka", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            bundled("fluffy_arctic_fox_tail", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            bundled("curved_candy_cane_tail", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            bundled("holly_pinecone_wreath_halo", CosmeticsState.CosmeticType.HALO, Category.HALOS, "head_attachment"),
            bundled("cute_arctic_penguin_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("frozen_ice_lantern_backpack", CosmeticsState.CosmeticType.BACK, Category.BACK_WINGS, "back_attachment"),
            bundled("mistletoe_ribbon_bow_collar", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("wool_knitted_fingerless_gloves", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("wooden_sleigh_runner_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("ugly_christmas_sweater_jacket", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),

            // Spring and tropical summer
            bundled("cherry_blossom_petal_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("stained_glass_sunburst_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("wooden_surfboard_backpack", CosmeticsState.CosmeticType.BACK, Category.BACK_WINGS, "back_attachment"),
            bundled("pineapple_pixel_sunglasses", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("wide_straw_sun_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("daisy_flower_crown_halo", CosmeticsState.CosmeticType.HALO, Category.HALOS, "head_attachment"),
            bundled("cute_watermelon_slice_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("tropical_toucan_bird_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("floating_cherry_petals_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("hawaiian_flower_lei_necklace", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("seashell_coral_wrist_gloves", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("beach_flip_flop_sandal_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("iridescent_soap_bubbles_trail", CosmeticsState.CosmeticType.TRAIL, Category.TRAILS, "trail_attachment"),
            bundled("golden_solar_flare_hand_effect", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            bundled("ocean_water_splash_swirl", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            bundled("open_hawaiian_hibiscus_shirt", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            bundled("lifebuoy_swim_ring_waist", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("iridescent_mermaid_tail_fin", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            bundled("honeycomb_bee_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("bumblebee_antennae_headband", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("radiant_sunflower_halo", CosmeticsState.CosmeticType.HALO, Category.HALOS, "head_attachment"),
            bundled("blooming_cactus_pot_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("red_crab_claw_gauntlets", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("pastel_raindrop_cloud_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("coconut_drink_charm", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("sprouting_spring_vine_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("sleeveless_light_denim_vest", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),

            // Autumn, magic and space
            bundled("autumn_maple_leaf_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("astral_constellation_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("traditional_paper_kite_back", CosmeticsState.CosmeticType.BACK, Category.BACK_WINGS, "back_attachment"),
            bundled("oak_acorn_cap_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("astronomer_wizard_hat", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("orbiting_moon_phases_halo", CosmeticsState.CosmeticType.HALO, Category.HALOS, "head_attachment"),
            bundled("striped_cozy_autumn_scarf", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("black_hole_singularity_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("swirling_maple_leaves_aura", CosmeticsState.CosmeticType.AURA, Category.AURAS, "body_attachment"),
            bundled("glowing_blue_comet_tail", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            bundled("emerald_peacock_fan_tail", CosmeticsState.CosmeticType.TAIL, Category.TAILS, "tail_attachment"),
            bundled("pumpkin_spice_cup_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("brass_pocket_watch_charm", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("celestial_starlight_gauntlets", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("violet_nebula_mist_hand_swirl", CosmeticsState.CosmeticType.HAND_EFFECT, Category.HAND_EFFECTS, ""),
            bundled("ancient_mummy_bandage_gloves", CosmeticsState.CosmeticType.GLOVES, Category.GLOVES, ""),
            bundled("buckled_leather_explorer_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("antigravity_sci_fi_boots", CosmeticsState.CosmeticType.BOOTS, Category.BOOTS, ""),
            bundled("crimson_vampire_coat", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            bundled("leather_alchemist_apron_tunic", CosmeticsState.CosmeticType.JACKET, Category.JACKETS, "body_attachment"),
            bundled("tiny_fluffy_cloud_dragon_pet", CosmeticsState.CosmeticType.PET, Category.PETS, "pet_attachment"),
            bundled("golden_musical_lyre_back", CosmeticsState.CosmeticType.BACK, Category.BACK_WINGS, "back_attachment"),
            bundled("golden_monocle_chain", CosmeticsState.CosmeticType.HAT, Category.HATS, "head_attachment"),
            bundled("autumn_berry_vine_collar", CosmeticsState.CosmeticType.NECK, Category.ACCESSORIES, "body_attachment"),
            bundled("midnight_crow_feather_wings", CosmeticsState.CosmeticType.WING, Category.WINGS, "back_attachment"),
            bundled("falling_shooting_stars_trail", CosmeticsState.CosmeticType.TRAIL, Category.TRAILS, "trail_attachment"),
            bundled("brass_telescope_backpack", CosmeticsState.CosmeticType.BACK, Category.BACK_WINGS, "back_attachment")
    );

    private static Definition bundled(String id, CosmeticsState.CosmeticType type, Category category, String attachment) {
        return new Definition(id, id + ".bbmodel", type, category, attachment);
    }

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
