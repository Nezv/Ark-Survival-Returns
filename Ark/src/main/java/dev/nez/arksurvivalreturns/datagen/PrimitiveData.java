package dev.nez.arksurvivalreturns.datagen;

import java.util.*;
import java.util.function.BiConsumer;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.feature.primitive.DinoMeat;
import dev.nez.arksurvivalreturns.feature.primitive.LooseRockBlock;
import dev.nez.arksurvivalreturns.feature.primitive.StoneFireBlock;

/** Prehistoric progression data: rocks, stone tools, the stone fire, the forge, dried and dinosaur meats. */
final class PrimitiveData {
    private static final String NS = "arksurvivalreturns";
    private static final String ASSETS = "assets/" + NS + "/";
    private static final String DATA = "data/" + NS + "/";
    private static final List<String> DIRECTIONS = List.of("north", "east", "south", "west");

    private final BiConsumer<String, Object> put;

    private PrimitiveData(BiConsumer<String, Object> put) {
        this.put = put;
    }

    static void generate(BiConsumer<String, Object> put) {
        var data = new PrimitiveData(put);
        data.rocks();
        data.tools();
        data.stoneFire();
        data.forge();
        data.keratin();
        data.meats();
        data.creatureLoot();
        data.tags();
    }

    // --------------------------------------------------------------------------------------- rocks

    private void rocks() {
        var variants = new LinkedHashMap<String, Object>();
        for (LooseRockBlock.Variant variant : LooseRockBlock.Variant.values()) {
            String name = variant.getSerializedName();
            String texture = "minecraft:block/" + name;
            put.accept(ASSETS + "models/block/loose_rock_" + name, Map.of(
                    "textures", Map.of("particle", texture, "rock", texture),
                    "elements", List.of(pebble(4, 5, 8, 2, 9), pebble(9, 7, 12, 1.5, 10), pebble(6, 10, 8, 1, 12))));
            variants.put("variant=" + name, Map.of("model", NS + ":block/loose_rock_" + name));
        }
        put.accept(ASSETS + "blockstates/loose_rock", Map.of("variants", variants));
        put.accept(DATA + "loot_table/blocks/loose_rock", Map.of("type", "minecraft:block", "pools", List.of(Map.of(
                "rolls", 1, "conditions", List.of(Map.of("condition", "minecraft:survives_explosion")),
                "entries", List.of(Map.of("type", "minecraft:item", "name", NS + ":rock")),
                "functions", List.of(Map.of("function", "minecraft:set_count",
                        "count", Map.of("type", "minecraft:uniform", "min", 1, "max", 2)))))));
        flatItem("rock", NS + ":item/rock", false);
        worldgen();
    }

    private static Map<String, Object> pebble(double x, double z, double xx, double y, double zz) {
        var faces = new LinkedHashMap<String, Object>();
        for (String side : List.of("north", "south", "east", "west", "up")) faces.put(side, Map.of("texture", "#rock"));
        return Map.of("from", List.of(x, 0, z), "to", List.of(xx, y, zz), "faces", faces);
    }

    /**
     * One loose rock feature added to every Overworld biome, placed twice: from the surface, where the feature goes
     * down through the canopy or lands on the sea bed, and from points underground, which reach only where they fall
     * in the open air of a cave, so the cave biomes have their rocks too.
     */
    private void worldgen() {
        put.accept(DATA + "worldgen/configured_feature/loose_rock", Map.of("type", NS + ":loose_rock", "config", Map.of()));
        put.accept(DATA + "worldgen/placed_feature/loose_rock", Map.of("feature", NS + ":loose_rock", "placement", List.of(
                Map.of("type", "minecraft:count", "count", Map.of("type", "minecraft:uniform", "min_inclusive", 4, "max_inclusive", 8)),
                Map.of("type", "minecraft:in_square"),
                Map.of("type", "minecraft:heightmap", "heightmap", "OCEAN_FLOOR_WG"),
                Map.of("type", "minecraft:biome"))));
        put.accept(DATA + "worldgen/placed_feature/loose_rock_cave", Map.of("feature", NS + ":loose_rock", "placement", List.of(
                Map.of("type", "minecraft:count", "count", 24),
                Map.of("type", "minecraft:in_square"),
                Map.of("type", "minecraft:height_range", "height", Map.of("type", "minecraft:uniform",
                        "min_inclusive", Map.of("above_bottom", 8), "max_inclusive", Map.of("absolute", 56))),
                Map.of("type", "minecraft:biome"))));
        // Every biome outside the Nether and the End: #minecraft:is_overworld misses biomes a mod forgot to tag
        // (Terralith's Deep Warm Ocean and its Skylands).
        put.accept(DATA + "neoforge/biome_modifier/loose_rocks", Map.of("type", "neoforge:add_features",
                "biomes", Map.of("type", "neoforge:not", "value", Map.of("type", "neoforge:or",
                        "values", List.of("#minecraft:is_nether", "#minecraft:is_end"))),
                "features", List.of(NS + ":loose_rock", NS + ":loose_rock_cave"), "step", "vegetal_decoration"));
    }

    // --------------------------------------------------------------------------------------- tools

    private void tools() {
        // The rock set (tools/build_primitive_items.py): wooden stats, stone mining tier (PrimitiveContent.ROCK_TOOL).
        for (String tool : List.of("stone_hatchet", "rock_pickaxe", "rock_sword", "rock_shovel", "rock_hoe"))
            flatItem(tool, NS + ":item/" + tool, true);
        flatItem("fire_starter", NS + ":item/fire_starter", true);
        // The Rock Axe, the first tool (logs need an axe): the inventory's graph makes it at its design cost (P14).
        shapeless("stone_hatchet", NS + ":stone_hatchet", 1, NS + ":rock", "minecraft:stick", NS + ":plant_fiber");
        // The rest is the vanilla tool pattern with one Plant Fiber in any free slot (BoundShapedRecipe).
        bound("rock_pickaxe", List.of("RRR", " S ", " S "));
        bound("rock_sword", List.of("R", "R", "S"));
        bound("rock_shovel", List.of("R", "S", "S"));
        bound("rock_hoe", List.of("RR", " S", " S"));
        shapeless("fire_starter", NS + ":fire_starter", 1, "minecraft:stick", "minecraft:stick", NS + ":plant_fiber");
        shaped("lead_from_fiber", "minecraft:lead", 1, List.of("FF ", "FF ", "  F"), Map.of("F", NS + ":plant_fiber"));
        // Knapping: one rock struck on another leaves a sharp flake, the arrowhead in place of flint.
        flatItem("sharp_rock", NS + ":item/sharp_rock", false);
        shapeless("sharp_rock", NS + ":sharp_rock", 1, NS + ":rock", NS + ":rock");
        // Replaces minecraft:arrow, which PrimitiveEvents drops at load (NeoForge ships its own copy of it).
        put.accept(DATA + "recipe/arrow", Map.of("type", "minecraft:crafting_shaped", "category", "equipment",
                "pattern", List.of("X", "#", "Y"),
                "key", Map.of("X", NS + ":sharp_rock", "#", "minecraft:stick", "Y", "minecraft:feather"),
                "result", Map.of("count", 4, "id", "minecraft:arrow")));
    }

    private void bound(String id, List<String> pattern) {
        put.accept(DATA + "recipe/" + id, Map.of("type", NS + ":bound_shaped", "category", "equipment", "group", id,
                "pattern", pattern, "key", Map.of("R", NS + ":rock", "S", "minecraft:stick"),
                "binding", NS + ":plant_fiber", "result", Map.of("count", 1, "id", NS + ":" + id)));
    }

    // ---------------------------------------------------------------------------------- stone fire

    private void stoneFire() {
        var variants = new LinkedHashMap<String, Object>();
        for (String facing : DIRECTIONS) {
            for (boolean lit : List.of(false, true)) for (boolean fueled : List.of(false, true))
                for (boolean pot : List.of(false, true)) for (StoneFireBlock.Spit spit : StoneFireBlock.Spit.values()) {
                    String model;
                    if (!lit) model = fueled ? "stone_fire_fueled" : "stone_fire_empty";
                    else if (pot) model = "stone_fire_pot_base";
                    else model = spit == StoneFireBlock.Spit.NONE ? "stone_fire_lit" : "stone_fire_" + spit.getSerializedName();
                    String key = "facing=" + facing + ",fueled=" + fueled + ",lit=" + lit + ",pot=" + pot + ",spit=" + spit.getSerializedName();
                    variants.put(key, Map.of("model", NS + ":block/prehistoric/" + model, "y", DIRECTIONS.indexOf(facing) * 90));
                }
        }
        put.accept(ASSETS + "blockstates/stone_fire", Map.of("variants", variants));
        blockItem("stone_fire", NS + ":block/prehistoric/stone_fire_fueled");
        blockLoot("stone_fire", NS + ":stone_fire");
        shaped("stone_fire", NS + ":stone_fire", 1, List.of("RSR", "RRR"), Map.of("R", NS + ":rock", "S", "minecraft:stick"));
    }

    // --------------------------------------------------------------------------------------- forge

    /** Models come from tools/build_prehistoric_camp.py: a two-block bloomery, the lower half owns the drop. */
    private void forge() {
        var variants = new LinkedHashMap<String, Object>();
        for (String facing : DIRECTIONS) for (String half : List.of("lower", "upper")) for (boolean lit : List.of(false, true)) {
            variants.put("facing=" + facing + ",half=" + half + ",lit=" + lit, Map.of("model",
                    NS + ":block/prehistoric/primitive_forge" + (lit ? "_lit_" : "_") + half, "y", DIRECTIONS.indexOf(facing) * 90));
        }
        put.accept(ASSETS + "blockstates/primitive_forge", Map.of("variants", variants));
        blockItem("primitive_forge", NS + ":block/prehistoric/primitive_forge_item");
        put.accept(DATA + "loot_table/blocks/primitive_forge", lowerHalfLoot("primitive_forge"));
        // Stone only: eight cobblestone walled around a Stone Fire.
        shaped("primitive_forge", NS + ":primitive_forge", 1, List.of("CCC", "CFC", "CCC"),
                Map.of("C", "minecraft:cobblestone", "F", NS + ":stone_fire"));
    }

    // ------------------------------------------------------------------------------------- keratin

    /**
     * The keratin tier: sprites from tools/build_keratin_items.py. The spear shows its sprite in the inventory and
     * its 3D model (tools/build_weapon_models.py, vanilla spear display transforms) in the hands.
     */
    private void keratin() {
        flatItem("keratin", NS + ":item/keratin", false);
        put.accept(ASSETS + "models/item/keratin_spear", Map.of("parent", "minecraft:item/generated",
                "textures", Map.of("layer0", NS + ":item/keratin_spear")));
        put.accept(ASSETS + "items/keratin_spear", Map.of("swap_animation_scale", 1.95, "model", Map.of(
                "type", "minecraft:select", "property", "minecraft:display_context",
                "cases", List.of(Map.of("when", List.of("gui", "ground", "fixed", "on_shelf"),
                        "model", Map.of("type", "minecraft:model", "model", NS + ":item/keratin_spear"))),
                "fallback", Map.of("type", "minecraft:model", "model", NS + ":item/keratin_spear_3d"))));
        String texture = NS + ":keratin";
        put.accept(ASSETS + "equipment/keratin", Map.of("layers", Map.of(
                "humanoid", List.of(Map.of("texture", texture)),
                "humanoid_leggings", List.of(Map.of("texture", texture)),
                "humanoid_baby", List.of(Map.of("texture", texture)))));
        for (String piece : ARMOR) flatItem("keratin_" + piece, NS + ":item/keratin_" + piece, false);

        shapeless("keratin_spear", NS + ":keratin_spear", 1, NS + ":keratin", "minecraft:stick", "minecraft:stick", NS + ":plant_fiber");
        Map<String, String> key = Map.of("K", NS + ":keratin");
        shaped("keratin_helmet", NS + ":keratin_helmet", 1, List.of("KKK", "K K"), key);
        shaped("keratin_chestplate", NS + ":keratin_chestplate", 1, List.of("K K", "KKK", "KKK"), key);
        shaped("keratin_leggings", NS + ":keratin_leggings", 1, List.of("KKK", "K K", "K K"), key);
        shaped("keratin_boots", NS + ":keratin_boots", 1, List.of("K K", "K K"), key);

        // Goats carry horns too: a vanilla source beside the dinosaurs.
        put.accept(DATA + "loot_modifiers/goat_keratin", Map.of("type", "neoforge:add_table",
                "table", NS + ":gameplay/goat_keratin",
                "conditions", List.of(Map.of("condition", "neoforge:loot_table_id", "loot_table_id", "minecraft:entities/goat"))));
        var goat = new LinkedHashMap<>(pool(NS + ":keratin", 1, 2, List.of()));
        goat.put("conditions", List.of(Map.of("condition", "minecraft:random_chance", "chance", 0.5)));
        put.accept(DATA + "loot_table/gameplay/goat_keratin", Map.of("type", "minecraft:entity", "pools", List.of(goat)));

        // Better Combat (I11) movesets; ignored when the mod is absent.
        weapon("keratin_spear", "bettercombat:spear");
        weapon("rock_sword", "bettercombat:sword");
        weapon("rock_pickaxe", "bettercombat:pickaxe");
        weapon("flint_knife", "bettercombat:dagger");
        weapon("stone_hatchet", "bettercombat:axe");
    }

    static final List<String> ARMOR = List.of("helmet", "chestplate", "leggings", "boots");

    private void weapon(String item, String preset) {
        put.accept(DATA + "weapon_attributes/" + item, Map.of("parent", preset));
    }

    /** Two-block stations drop from their lower half only; the upper half breaks along with it. */
    static Map<String, Object> lowerHalfLoot(String block) {
        return Map.of("type", "minecraft:block", "pools", List.of(Map.of("rolls", 1,
                "conditions", List.of(Map.of("condition", "minecraft:survives_explosion"),
                        Map.of("condition", "minecraft:block_state_property", "block", NS + ":" + block, "properties", Map.of("half", "lower"))),
                "entries", List.of(Map.of("type", "minecraft:item", "name", NS + ":" + block)))));
    }

    // --------------------------------------------------------------------------------------- meats

    private void meats() {
        bigItem("dried_meat");
        for (DinoMeat meat : DinoMeat.values()) {
            bigItem(meat.rawId());
            bigItem(meat.cookedId());
            put.accept(DATA + "recipe/" + meat.cookedId() + "_from_campfire_cooking", Map.of("type", "minecraft:campfire_cooking",
                    "category", "food", "cookingtime", 600, "experience", 0.35,
                    "ingredient", NS + ":" + meat.rawId(), "result", Map.of("id", NS + ":" + meat.cookedId())));
            // Smelting exists only so burning creatures drop cooked meat; the forge refuses food.
            put.accept(DATA + "recipe/" + meat.cookedId(), Map.of("type", "minecraft:smelting",
                    "category", "food", "cookingtime", 200, "experience", 0.35,
                    "ingredient", NS + ":" + meat.rawId(), "result", Map.of("id", NS + ":" + meat.cookedId())));
        }
    }

    /**
     * Dinosaur carcasses, in proportion to the body (base health stands for its mass; 50 HP is about a ton): a ton
     * gives 7-10 meat, 3-5 hide and 2-3 bones, a Tyrannosaurus 18-26 meat and 7-13 hide, a Pegomastax 3-4 meat. Prime
     * cuts come from big creatures, feathers from birds by their size too.
     */
    private void creatureLoot() {
        for (Species species : Species.values()) {
            DinoMeat meat = DinoMeat.of(species);
            var pools = new ArrayList<Object>();
            if (meat != null) {
                int max = (int) Math.max(2, Math.round(species.health / 5.0));
                int min = (int) Math.max(1, Math.round(max * 0.7));
                pools.add(pool(NS + ":" + meat.rawId(), min, max, List.of(
                        Map.of("function", "minecraft:furnace_smelt", "conditions", List.of(Map.of(
                                "condition", "minecraft:entity_properties", "entity", "this",
                                "predicate", Map.of("flags", Map.of("is_on_fire", true))))))));
                if (species.health >= DinoMeat.PRIME_HEALTH) {
                    var prime = new LinkedHashMap<>(pool(NS + ":" + DinoMeat.PRIME.rawId(), 1, Math.max(1, (int) (species.health / 30)), List.of()));
                    prime.put("conditions", List.of(Map.of("condition", "minecraft:random_chance", "chance", 0.6)));
                    pools.add(prime);
                }
                if (DinoMeat.hide(species)) {
                    int hide = (int) Math.max(1, Math.round(species.health / 10.0));
                    pools.add(pool("minecraft:leather", Math.max(1, (hide + 1) / 2), hide, List.of()));
                }
                int keratin = DinoMeat.keratin(species);
                if (keratin > 0) pools.add(keratinPool(keratin / 2, keratin));
                if (meat == DinoMeat.BIRD) {
                    int feathers = (int) Math.max(3, Math.round(species.health / 5.0));
                    pools.add(pool("minecraft:feather", Math.max(1, feathers / 2), feathers, List.of()));
                }
                int bones = (int) Math.max(1, Math.round(species.health / 16.0));
                pools.add(pool("minecraft:bone", Math.max(1, bones / 2), bones, List.of()));
            }
            put.accept(DATA + "loot_table/entities/" + species.id, Map.of("type", "minecraft:entity", "pools", pools));
        }
    }

    /** Extra keratin the Flint Knife cuts from a carcass it killed (1-2 by hand becomes 4-5). */
    static final int KNIFE_KERATIN = 3;

    /** Keratin: a Flint Knife in the killer's main hand cuts {@link #KNIFE_KERATIN} more from the carcass. */
    private static Map<String, Object> keratinPool(int min, int max) {
        var knife = new LinkedHashMap<String, Object>(entry(NS + ":keratin", min + KNIFE_KERATIN, max + KNIFE_KERATIN));
        knife.put("conditions", List.of(Map.of("condition", "minecraft:entity_properties", "entity", "attacker",
                "predicate", Map.of("equipment", Map.of("mainhand", Map.of("items", NS + ":flint_knife"))))));
        return Map.of("rolls", 1, "entries", List.of(Map.of("type", "minecraft:alternatives",
                "children", List.of(knife, entry(NS + ":keratin", min, max)))));
    }

    private static Map<String, Object> entry(String item, int min, int max) {
        return Map.of("type", "minecraft:item", "name", item, "functions", List.of(
                Map.of("function", "minecraft:set_count", "count", Map.of("type", "minecraft:uniform", "min", min, "max", max)),
                Map.of("function", "minecraft:enchanted_count_increase", "enchantment", "minecraft:looting",
                        "count", Map.of("type", "minecraft:uniform", "min", 0, "max", 1))));
    }

    private static Map<String, Object> pool(String item, int min, int max, List<Map<String, Object>> extra) {
        var functions = new ArrayList<Object>();
        functions.add(Map.of("function", "minecraft:set_count", "count", Map.of("type", "minecraft:uniform", "min", min, "max", max)));
        functions.addAll(extra);
        functions.add(Map.of("function", "minecraft:enchanted_count_increase", "enchantment", "minecraft:looting",
                "count", Map.of("type", "minecraft:uniform", "min", 0, "max", 1)));
        return Map.of("rolls", 1, "entries", List.of(Map.of("type", "minecraft:item", "name", item, "functions", functions)));
    }

    // ---------------------------------------------------------------------------------------- tags

    private void tags() {
        tag(NS, "item/primitive/rock_materials", NS + ":rock");
        // Every block a biome of the pack has as its ground. Grass, podzol, mycelium, moss and mud left #minecraft:dirt
        // in 26.1 and are reached through #minecraft:substrate_overworld.
        tag(NS, "block/primitive/loose_rock_ground", "#minecraft:substrate_overworld", "#minecraft:base_stone_overworld",
                "#minecraft:sand", "#minecraft:terracotta", "#minecraft:ice", "minecraft:gravel", "minecraft:clay",
                "minecraft:sandstone", "minecraft:red_sandstone", "minecraft:calcite", "minecraft:packed_mud",
                "minecraft:snow_block", "minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:cobbled_deepslate",
                "minecraft:basalt", "minecraft:smooth_basalt", "minecraft:blackstone", "minecraft:dripstone_block",
                "minecraft:amethyst_block");
        // Each vanilla tool/armour tag is written once for the whole mod: rock, keratin and bronze together.
        tag("minecraft", "item/axes", NS + ":stone_hatchet", NS + ":bronze_axe");
        tag("minecraft", "item/swords", NS + ":rock_sword", NS + ":bronze_longsword", NS + ":bronze_hammer");
        tag("minecraft", "item/pickaxes", NS + ":rock_pickaxe", NS + ":bronze_pickaxe");
        tag("minecraft", "item/shovels", NS + ":rock_shovel", NS + ":bronze_shovel");
        tag("minecraft", "item/hoes", NS + ":rock_hoe", NS + ":bronze_hoe");
        tag(NS, "item/primitive/keratin_materials", NS + ":keratin");
        tag("minecraft", "item/spears", NS + ":keratin_spear");
        tag("c", "item/tools/spear", NS + ":keratin_spear");
        tag("minecraft", "item/head_armor", NS + ":keratin_helmet", NS + ":bronze_helmet");
        tag("minecraft", "item/chest_armor", NS + ":keratin_chestplate", NS + ":bronze_chestplate");
        tag("minecraft", "item/leg_armor", NS + ":keratin_leggings", NS + ":bronze_leggings");
        tag("minecraft", "item/foot_armor", NS + ":keratin_boots", NS + ":bronze_boots");
        tag("c", "item/armors/helmets", NS + ":keratin_helmet", NS + ":bronze_helmet");
        tag("c", "item/armors/chestplates", NS + ":keratin_chestplate", NS + ":bronze_chestplate");
        tag("c", "item/armors/leggings", NS + ":keratin_leggings", NS + ":bronze_leggings");
        tag("c", "item/armors/boots", NS + ":keratin_boots", NS + ":bronze_boots");
        List<String> raw = new ArrayList<>(), cooked = new ArrayList<>();
        for (DinoMeat meat : DinoMeat.values()) {
            raw.add(NS + ":" + meat.rawId());
            cooked.add(NS + ":" + meat.cookedId());
        }
        var allMeat = new ArrayList<>(raw);
        allMeat.addAll(cooked);
        tag("minecraft", "item/meat", allMeat.toArray(String[]::new));
        tag("c", "item/foods/raw_meat", raw.toArray(String[]::new));
        tag("c", "item/foods/cooked_meat", cooked.toArray(String[]::new));
    }

    private void tag(String namespace, String path, String... values) {
        put.accept("data/" + namespace + "/tags/" + path, Map.of("replace", false, "values", List.of(values)));
    }

    // ------------------------------------------------------------------------------------- helpers

    private void flatItem(String id, String texture, boolean handheld) {
        put.accept(ASSETS + "models/item/" + id, Map.of("parent", handheld ? "minecraft:item/handheld" : "minecraft:item/generated",
                "textures", Map.of("layer0", texture)));
        itemDefinition(id);
    }

    /** Dinosaur-sized cuts: the vanilla-derived sprite rendered larger in hand, on the ground and in frames. */
    private void bigItem(String id) {
        put.accept(ASSETS + "models/item/" + id, Map.of("parent", "minecraft:item/generated",
                "textures", Map.of("layer0", NS + ":item/" + id),
                "display", Map.of(
                        "ground", Map.of("rotation", List.of(0, 0, 0), "translation", List.of(0, 2, 0), "scale", List.of(0.7, 0.7, 0.7)),
                        "thirdperson_righthand", Map.of("rotation", List.of(0, 0, 0), "translation", List.of(0, 3, 1), "scale", List.of(0.72, 0.72, 0.72)),
                        "firstperson_righthand", Map.of("rotation", List.of(0, -90, 25), "translation", List.of(1.13, 3.2, 1.13), "scale", List.of(0.88, 0.88, 0.88)),
                        "fixed", Map.of("rotation", List.of(0, 180, 0), "scale", List.of(1.3, 1.3, 1.3)))));
        itemDefinition(id);
    }

    private void blockItem(String id, String model) {
        put.accept(ASSETS + "models/item/" + id, Map.of("parent", model));
        itemDefinition(id);
    }

    private void itemDefinition(String id) {
        put.accept(ASSETS + "items/" + id, Map.of("model", Map.of("type", "minecraft:model", "model", NS + ":item/" + id)));
    }

    private void blockLoot(String block, String item) {
        put.accept(DATA + "loot_table/blocks/" + block, Map.of("type", "minecraft:block", "pools", List.of(Map.of("rolls", 1,
                "conditions", List.of(Map.of("condition", "minecraft:survives_explosion")),
                "entries", List.of(Map.of("type", "minecraft:item", "name", item))))));
    }

    private void shapeless(String id, String result, int count, String... ingredients) {
        put.accept(DATA + "recipe/" + id, Map.of("type", "minecraft:crafting_shapeless", "category", "equipment", "group", id,
                "ingredients", List.of(ingredients), "result", Map.of("count", count, "id", result)));
    }

    private void shaped(String id, String result, int count, List<String> pattern, Map<String, String> key) {
        put.accept(DATA + "recipe/" + id, Map.of("type", "minecraft:crafting_shaped", "category", "misc", "group", id,
                "pattern", pattern, "key", key, "result", Map.of("count", count, "id", result)));
    }

    // ---------------------------------------------------------------------------------------- lang

    static void lang(Map<String, String> en) {
        name(en, "item", "rock", "Rock");
        name(en, "block", "loose_rock", "Loose Rock");
        name(en, "item", "stone_hatchet", "Rock Axe");
        name(en, "item", "rock_pickaxe", "Rock Pickaxe");
        name(en, "item", "rock_sword", "Rock Sword");
        name(en, "item", "rock_shovel", "Rock Shovel");
        name(en, "item", "rock_hoe", "Rock Hoe");
        name(en, "item", "fire_starter", "Fire Starter");
        name(en, "item", "sharp_rock", "Sharp Rock");
        name(en, "item", "keratin", "Keratin");
        name(en, "item", "keratin_spear", "Keratin Spear");
        name(en, "item", "keratin_helmet", "Keratin Helmet");
        name(en, "item", "keratin_chestplate", "Keratin Chestplate");
        name(en, "item", "keratin_leggings", "Keratin Leggings");
        name(en, "item", "keratin_boots", "Keratin Boots");
        name(en, "block", "stone_fire", "Stone Fire");
        name(en, "item", "stone_fire", "Stone Fire");
        name(en, "block", "primitive_forge", "Primitive Forge");
        name(en, "item", "primitive_forge", "Primitive Forge");
        name(en, "item", "dried_meat", "Dried Meat");
        en.put("item." + NS + ".dried_meat.tier", "%s %s");
        String[][] meats = {
                {"herbivore", "Herbivore"}, {"carnivore", "Carnivore"},
                {"prime", "Prime"}, {"bird", "Bird"}, {"reptile", "Reptile"},
                {"game", "Game"}, {"marine", "Marine"}};
        for (String[] meat : meats) {
            name(en, "item", "raw_" + meat[0] + "_meat", "Raw " + meat[1] + " Meat");
            name(en, "item", "cooked_" + meat[0] + "_meat", "Cooked " + meat[1] + " Meat");
        }
        en.put("primitive." + NS + ".furnace_replaced", "Furnaces are cold here. Cook food on a Stone Fire; smelt in a Primitive Forge.");
    }

    private static void name(Map<String, String> en, String kind, String id, String english) {
        en.put(kind + "." + NS + "." + id, english);
    }
}
