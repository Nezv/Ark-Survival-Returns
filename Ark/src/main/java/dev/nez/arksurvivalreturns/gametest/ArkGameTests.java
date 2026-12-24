package dev.nez.arksurvivalreturns.gametest;

import java.util.HashSet;
import java.util.function.Consumer;
import dev.nez.arksurvivalreturns.ArkSurvivalReturns;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.creature.*;
import dev.nez.arksurvivalreturns.feature.spawn.*;
import dev.nez.arksurvivalreturns.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.*;
import net.neoforged.neoforge.registries.DeferredRegister;

/** In-game checks exercise loaded registries, real loot tables, entity serialization and combat. */
public final class ArkGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, ArkSurvivalReturns.MOD_ID);
    static {
        FUNCTIONS.register("audit_tame_handover", () -> AuditGameTests::tameHandover);
        FUNCTIONS.register("audit_hold_sedatives", () -> AuditGameTests::holdSedatives);
        FUNCTIONS.register("audit_narcotics_self_use", () -> AuditGameTests::narcoticsSelfUse);
        FUNCTIONS.register("audit_dismount_ground", () -> AuditGameTests::dismountGround);
        FUNCTIONS.register("audit_ride_kinematics", () -> AuditGameTests::rideKinematics);
        FUNCTIONS.register("audit_tribe_allies", () -> AuditGameTests::tribeAllies);
        FUNCTIONS.register("audit_mounted_strike", () -> AuditGameTests::mountedStrike);
        FUNCTIONS.register("audit_work_reach", () -> AuditGameTests::workReach);
        FUNCTIONS.register("audit_downed_progress", () -> AuditGameTests::downedAndProgress);
        FUNCTIONS.register("audit_resting_body", () -> AuditGameTests::restingBody);
        FUNCTIONS.register("first_hour", () -> FirstHourGameTests::firstHour);
        FUNCTIONS.register("first_hour_catches", () -> FirstHourGameTests::catchesFaults);
        FUNCTIONS.register("audit_tribe_map", () -> AuditGameTests::tribeMap);
        FUNCTIONS.register("herd_hunt_by_day", () -> HerdGameTests::huntByDay);
        FUNCTIONS.register("herd_to_water", () -> HerdGameTests::herdToWater);
        FUNCTIONS.register("herd_eats_carcass", () -> HerdGameTests::eatsCarcass);
        FUNCTIONS.register("herd_sleeps_in_the_open", () -> HerdGameTests::sleepsInTheOpen);
        FUNCTIONS.register("carcass_kill", () -> CarcassGameTests::kill);
        FUNCTIONS.register("carcass_eating", () -> CarcassGameTests::eating);
        FUNCTIONS.register("carcass_loot", () -> CarcassGameTests::loot);
        FUNCTIONS.register("carcass_player_kill", () -> CarcassGameTests::playerKill);
        FUNCTIONS.register("testground_post", () -> TestGroundGameTests::post);
        FUNCTIONS.register("playthrough_economy", () -> PlaythroughGameTests::economy);
        FUNCTIONS.register("sky_beacon_placement", () -> SkyBeaconGameTests::placement);
        FUNCTIONS.register("sky_beacon_assets", () -> SkyBeaconGameTests::assets);
        FUNCTIONS.register("sky_beacon_persistence", () -> SkyBeaconGameTests::persistence);
        FUNCTIONS.register("sky_beacon_rewards", () -> SkyBeaconGameTests::rewards);
        FUNCTIONS.register("supply_drop_loot", () -> SupplyDropGameTests::loot);
        FUNCTIONS.register("supply_drop_landing", () -> SupplyDropGameTests::landing);
        FUNCTIONS.register("supply_drop_expiry", () -> SupplyDropGameTests::expiry);
        FUNCTIONS.register("supply_drop_aim", () -> SupplyDropGameTests::aim);
        FUNCTIONS.register("pack_runtime_contract", () -> RuntimeGameTests::pack);
        FUNCTIONS.register("tech_real_event_flow", () -> ProgressionGameTests::events);
        FUNCTIONS.register("tech_lighting_flow", () -> ProgressionGameTests::lighting);
        FUNCTIONS.register("progression_restart", () -> ProgressionGameTests::reload);
        FUNCTIONS.register("tribe_party_flow", () -> TribeGameTests::partyFlow);
        FUNCTIONS.register("flying_ground_pteranodon", () -> h -> FlyingGameTests.groundSwoop(h, Species.PTERANODON));
        FUNCTIONS.register("flying_ground_argentavis", () -> h -> FlyingGameTests.groundSwoop(h, Species.ARGENTAVIS));
        FUNCTIONS.register("companion_live_navigation", () -> NavigationGameTests::companion);
        FUNCTIONS.register("companion_blocked_route", () -> NavigationGameTests::blocked);
        FUNCTIONS.register("work_live_harvest", () -> NavigationGameTests::work);
        FUNCTIONS.register("cargo_request_guards", () -> CargoRegressionGameTests::requests);
        FUNCTIONS.register("cargo_storage_guards", () -> CargoRegressionGameTests::storageGuards);
        FUNCTIONS.register("cargo_scan_limits", () -> CargoRegressionGameTests::scanLimits);
        FUNCTIONS.register("cargo_unloaded_boundary", () -> CargoRegressionGameTests::unloadedBoundary);
        FUNCTIONS.register("cargo_toms_network", () -> CargoRegressionGameTests::tomsNetwork);
        FUNCTIONS.register("player_levels", () -> LevelGameTests::levels);
        FUNCTIONS.register("player_levels_persistence", () -> LevelGameTests::persistence);
        FUNCTIONS.register("player_levels_sources", () -> LevelGameTests::sources);
        FUNCTIONS.register("player_levels_share", () -> LevelGameTests::share);
        FUNCTIONS.register("player_levels_commands", () -> LevelGameTests::commands);
        FUNCTIONS.register("levels_persist", () -> ArkGameTests::levelsPersist);
        FUNCTIONS.register("packs_and_damage", () -> ArkGameTests::packsAndDamage);
        FUNCTIONS.register("spawn_rules", () -> ArkGameTests::spawnRules);
        FUNCTIONS.register("grass_berries", () -> ArkGameTests::grassBerries);
        FUNCTIONS.register("progression", () -> ArkGameTests::progression);
        FUNCTIONS.register("land_ecology", () -> LandGameTests::ecology);
        FUNCTIONS.register("land_movement", () -> LandGameTests::movement);
        FUNCTIONS.register("land_vigilance", () -> LandGameTests::vigilance);
        FUNCTIONS.register("population", () -> ArkGameTests::population);
        FUNCTIONS.register("behavior", () -> ArkGameTests::behavior);
        FUNCTIONS.register("reaction_mind_rules", () -> ReactionGameTests::rules);
        FUNCTIONS.register("reaction_creative_hit", () -> ReactionGameTests::creativeHit);
        FUNCTIONS.register("reaction_apex_mobbed", () -> ReactionGameTests::mobbed);
        FUNCTIONS.register("reaction_herd_glance", () -> ReactionGameTests::glance);
        FUNCTIONS.register("wildlife_packet_hearing", () -> WildlifeRegressionGameTests::packets);
        FUNCTIONS.register("wildlife_partial_cover", () -> WildlifeRegressionGameTests::cover);
        FUNCTIONS.register("wildlife_home_recovery", () -> WildlifeRegressionGameTests::recovery);
        FUNCTIONS.register("wildlife_navigation_turn", () -> WildlifeRegressionGameTests::turning);
        FUNCTIONS.register("wildlife_water_navigation", () -> WildlifeRegressionGameTests::drinking);
        FUNCTIONS.register("wildlife_wide_pursuit", () -> WildlifeRegressionGameTests::pursuit);
        FUNCTIONS.register("wildlife_tree_pursuit", () -> WildlifeRegressionGameTests::forest);
        FUNCTIONS.register("wildlife_log_wall", () -> WildlifeRegressionGameTests::palisade);
        FUNCTIONS.register("wildlife_slope_escape", () -> WildlifeRegressionGameTests::slope);
        FUNCTIONS.register("wildlife_far_bank", () -> WildlifeRegressionGameTests::farBank);
        FUNCTIONS.register("wildlife_dry_range", () -> WildlifeRegressionGameTests::dryRange);
        FUNCTIONS.register("wildlife_downhill_bank", () -> WildlifeRegressionGameTests::downhill);
        FUNCTIONS.register("wildlife_bank_arrival", () -> WildlifeRegressionGameTests::arrival);
        FUNCTIONS.register("wildlife_giant_path", () -> WildlifeRegressionGameTests::giantPath);
        FUNCTIONS.register("wildlife_grazing_day", () -> WildlifeRegressionGameTests::grazing);
        FUNCTIONS.register("wildlife_body_weight", () -> WildlifeRegressionGameTests::weight);
        FUNCTIONS.register("combat_timing", () -> ArkGameTests::combatTiming);
        FUNCTIONS.register("flying_ecology", () -> FlyingGameTests::ecology);
        FUNCTIONS.register("flying_pteranodon", () -> h -> FlyingGameTests.flight(h, Species.PTERANODON));
        FUNCTIONS.register("flying_argentavis", () -> h -> FlyingGameTests.flight(h, Species.ARGENTAVIS));
        FUNCTIONS.register("nighttime", () -> NighttimeGameTests::run);
        FUNCTIONS.register("session_recorder", () -> SessionRecorderGameTests::run);
        FUNCTIONS.register("creature_expansion", () -> CreatureExpansionGameTests::run);
        FUNCTIONS.register("aquatic_ecology", () -> AquaticGameTests::ecology);
        FUNCTIONS.register("collection_registration", () -> CollectionGameTests::registration);
        FUNCTIONS.register("collection_cold", () -> CollectionGameTests::cold);
        FUNCTIONS.register("theme_alignment", () -> ThemeGameTests::run);
        FUNCTIONS.register("taming_roster", () -> TamingGameTests::roster);
        FUNCTIONS.register("taming_torpor", () -> TamingGameTests::torpor);
        FUNCTIONS.register("taming_passive_feeding", () -> TamingGameTests::passiveFeeding);
        FUNCTIONS.register("taming_knockout_feeding", () -> TamingGameTests::knockoutFeeding);
        FUNCTIONS.register("taming_wake_before_completion", () -> TamingGameTests::wakeBeforeCompletion);
        FUNCTIONS.register("taming_riding", () -> TamingGameTests::riding);
        FUNCTIONS.register("taming_persistence", () -> TamingGameTests::persistence);
        FUNCTIONS.register("taming_player_sedation", () -> TamingGameTests::playerSedation);
        FUNCTIONS.register("taming_completion", () -> TamingGameTests::completionKeepsSleep);
        FUNCTIONS.register("taming_claim_expiry", () -> TamingGameTests::claimExpiry);
        FUNCTIONS.register("taming_ordinary_mob", () -> TamingGameTests::ordinaryMobRestraint);
        FUNCTIONS.register("companion", () -> CompanionGameTests::run);
        FUNCTIONS.register("tribe_permissions", () -> TribeGameTests::permissions);
        FUNCTIONS.register("journal_pack", () -> JournalGameTests::pack);
        FUNCTIONS.register("camp_starter_kit", () -> CampGameTests::starterKit);
        FUNCTIONS.register("camp_bedroll_spawn", () -> CampGameTests::bedrollSpawn);
        FUNCTIONS.register("camp_mattress_sleep", () -> CampGameTests::mattressSleep);
        FUNCTIONS.register("downed_revive", () -> DownedGameTests::downedRevive);
        FUNCTIONS.register("downed_bleed_out", () -> DownedGameTests::bleedOut);
        FUNCTIONS.register("downed_mitigated", () -> DownedGameTests::mitigated);
        FUNCTIONS.register("spawn_pipeline", () -> SpawnerGameTests::pipeline);
        FUNCTIONS.register("primitive_rocks", () -> PrimitiveGameTests::rocks);
        FUNCTIONS.register("primitive_fire", () -> PrimitiveGameTests::fire);
        FUNCTIONS.register("primitive_forge", () -> PrimitiveGameTests::forge);
        FUNCTIONS.register("primitive_curing", () -> PrimitiveGameTests::curing);
        FUNCTIONS.register("primitive_gates", () -> PrimitiveGameTests::gates);
        FUNCTIONS.register("primitive_tall_stations", () -> PrimitiveGameTests::tallStations);
        FUNCTIONS.register("primitive_keratin", () -> PrimitiveGameTests::keratin);
        FUNCTIONS.register("recipe_decisions", () -> PrimitiveGameTests::decisions);
        FUNCTIONS.register("stations", () -> StationGameTests::run);
        FUNCTIONS.register("station_guards", () -> StationGameTests::guards);
        FUNCTIONS.register("integration_curios", () -> IntegrationGameTests::curios);
        FUNCTIONS.register("integration_toms_storage", () -> IntegrationGameTests::tomsStorage);
        FUNCTIONS.register("integration_terralith", () -> IntegrationGameTests::terralith);
        FUNCTIONS.register("integration_better_combat", () -> IntegrationGameTests::betterCombat);
        FUNCTIONS.register("spawn_budget", () -> SpawnerGameTests::budget);
        FUNCTIONS.register("spawn_apex", () -> SpawnerGameTests::apex);
        FUNCTIONS.register("spawn_ledger_density", () -> SpawnerGameTests::ledgerDensity);
        FUNCTIONS.register("spawn_ledger_feedback", () -> SpawnerGameTests::ledgerFeedback);
        FUNCTIONS.register("spawn_ranges", () -> SpawnerGameTests::ranges);
        FUNCTIONS.register("spawn_sight", () -> SpawnerGameTests::sight);
        FUNCTIONS.register("spawn_register", () -> SpawnerGameTests::register);
        FUNCTIONS.register("spawn_biome", () -> SpawnerGameTests::biome);
        FUNCTIONS.register("spawn_silent", () -> SpawnerGameTests::silent);
        FUNCTIONS.register("mass_load", () -> MassGameTests::load);
        FUNCTIONS.register("cargo_load", () -> CargoGameTests::load);
        FUNCTIONS.register("cargo_transfer", () -> CargoGameTests::transfer);
        FUNCTIONS.register("cargo_reach", () -> CargoGameTests::reach);
        FUNCTIONS.register("cargo_death_and_cull", () -> CargoGameTests::deathAndCull);
        FUNCTIONS.register("overload_flight", () -> CargoGameTests::overloadFlight);
        FUNCTIONS.register("overload_swim", () -> CargoGameTests::overloadSwim);
        FUNCTIONS.register("work_harvest", () -> WorkGameTests::harvest);
        FUNCTIONS.register("farm_batch", () -> FarmGameTests::batch);
        FUNCTIONS.register("medicine_dose", () -> FarmGameTests::medicine);
        FUNCTIONS.register("kitchen_cook", () -> KitchenGameTests::cook);
        FUNCTIONS.register("sulphur_growth", () -> SulphurGameTests::growth);
        FUNCTIONS.register("sulphur_cluster_drop", () -> SulphurGameTests::clusterDrop);
        FUNCTIONS.register("sulphur_worldgen", () -> SulphurGameTests::worldgen);
        FUNCTIONS.register("crusher_gunpowder", () -> SulphurGameTests::crusherGunpowder);
        FUNCTIONS.register("explosive_arrow_blast", () -> SulphurGameTests::explosiveArrow);
        FUNCTIONS.register("tech_tree", () -> TechGameTests::tree);
        FUNCTIONS.register("tech_progress", () -> TechGameTests::progress);
        FUNCTIONS.register("tech_triggers", () -> TechGameTests::triggers);
        FUNCTIONS.register("tech_flow", () -> TechGameTests::flow);
        FUNCTIONS.register("tech_future", () -> TechGameTests::future);
        FUNCTIONS.register("bronze_tin_ore", () -> BronzeGameTests::tinOre);
        FUNCTIONS.register("bronze_smelting", () -> BronzeGameTests::smelting);
        FUNCTIONS.register("bronze_recipes", () -> BronzeGameTests::recipes);
        FUNCTIONS.register("bronze_armor", () -> BronzeGameTests::armor);
        FUNCTIONS.register("bronze_weapons", () -> BronzeGameTests::weapons);
        FUNCTIONS.register("tech_bronze_wiring", () -> TechGameTests::bronzeWiring);
        FUNCTIONS.register("tech_bronze_flow", () -> TechGameTests::bronzeFlow);
    }
    private static CreatureEntity create(GameTestHelper h, Species species) {
        var entity = ModContent.CREATURES.get(species).get().create(h.getLevel(), EntitySpawnReason.COMMAND);
        entity.setNoAi(true);
        entity.setPos(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(8, 3, 8))));
        return entity;
    }
    private static void levelsPersist(GameTestHelper h) {
        for (var species : Species.values()) {
            var original = create(h, species);
            original.initializeLevel(40);
            original.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(species.speed / 1.5);
            original.wildlife().mind().restoreNeeds(0.7, 0.6, 0.5);
            original.setHealth(original.getMaxHealth() * 0.4f);
            double hp = original.getHealth(), max = original.getMaxHealth(), damage = original.getAttributeValue(Attributes.ATTACK_DAMAGE);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
            original.saveWithoutId(output);
            var restored = create(h, species);
            restored.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), output.buildResult()));
            restored.initializeLevel(80); // Repeated initialization must not reroll or stack growth.
            restored.tick();
            h.assertTrue(restored.creatureLevel() == 40, "Level changed after reload: " + species);
            h.assertTrue(Math.abs(restored.getHealth() - hp) < 0.01, "Reload healed creature: " + species);
            h.assertTrue(restored.getMaxHealth() == max, "Reload changed max HP: " + species);
            h.assertTrue(restored.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage, "Reload changed damage: " + species);
            h.assertTrue(restored.packId().equals(original.packId()), "Pack identity was lost");
            h.assertTrue(Math.abs(restored.getAttributeValue(Attributes.MOVEMENT_SPEED) - species.speed) < 0.00001, "Saved creature speed was not upgraded");
            h.assertTrue(Math.abs(restored.getBbHeight() - species.height) < 0.001 && Math.abs(restored.getBbWidth() - species.width) < 0.001, "Scaled hitbox mismatch");
            h.assertTrue(restored.wildlife().home().equals(original.wildlife().home()), "Saved home changed");
            h.assertTrue(restored.wildlife().mind().hunger() == 0.7 && restored.wildlife().mind().thirst() == 0.6 && restored.wildlife().mind().fatigue() == 0.5, "Saved needs changed");
        }
        h.succeed();
    }
    private static void packsAndDamage(GameTestHelper h) {
        var first = create(h, Species.VELOCIRAPTOR);
        var second = create(h, Species.VELOCIRAPTOR);
        var other = create(h, Species.VELOCIRAPTOR);
        var world = h.getLevel();
        var difficulty = world.getCurrentDifficultyAt(first.blockPosition());
        var group = first.finalizeSpawn(world, difficulty, EntitySpawnReason.NATURAL, null);
        second.finalizeSpawn(world, difficulty, EntitySpawnReason.NATURAL, group);
        other.finalizeSpawn(world, difficulty, EntitySpawnReason.NATURAL, null);
        h.assertTrue(first.packId().equals(second.packId()), "Spawn pack split");
        h.assertTrue(!first.packId().equals(other.packId()), "Separate spawn packs merged");
        var low = create(h, Species.VELOCIRAPTOR); low.initializeLevel(1);
        var high = create(h, Species.VELOCIRAPTOR); high.initializeLevel(80);
        var victimA = create(h, Species.TRICERATOPS); victimA.initializeLevel(1);
        var victimB = create(h, Species.TRICERATOPS); victimB.initializeLevel(1);
        h.assertTrue(low.doHurtTarget(world, victimA), "Low level attack did not land");
        h.assertTrue(high.doHurtTarget(world, victimB), "High level attack did not land");
        h.assertTrue(victimB.getHealth() < victimA.getHealth(), "Level does not scale actual melee damage");
        h.assertTrue(high.getMaxHealth() > low.getMaxHealth(), "Level does not scale HP");
        h.succeed();
    }
    private static void spawnRules(GameTestHelper h) {
        h.setBiome(Biomes.PLAINS);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
        var pos = h.absolutePos(new BlockPos(8, 2, 8));
        var trike = ModContent.CREATURES.get(Species.TRICERATOPS).get();
        var rex = ModContent.CREATURES.get(Species.TYRANNOSAURUS).get();
        var world = h.getLevel();
        // The floor lies in the first zone wherever the test world put it: the third holds no plant eaters.
        var oldProgression = ProgressionData.get(world);
        world.getDataStorage().set(ProgressionData.TYPE, new ProgressionData(pos.getX(), pos.getZ(), 256, true));
        GameTestCleanup.onFinish(h, () -> world.getDataStorage().set(ProgressionData.TYPE, oldProgression));
        h.assertTrue(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, pos, world.getRandom()), "Valid plains spawn rejected");
        h.assertFalse(SpawnRules.speciesAllowed(Species.TYRANNOSAURUS, world.getBiome(pos), 1), "Rex allowed in danger 1");
        h.assertTrue(SpawnRules.speciesAllowed(Species.TYRANNOSAURUS, world.getBiome(pos), 5), "Legacy plains tag blocked high-danger Rex");
        // Ranges instead of one shared habitat: each species lives where its kind of animal would, the snow,
        // the banks and the sea keep their own communities, and danger still comes from the area alone.
        var biomes = world.registryAccess().lookupOrThrow(Registries.BIOME);
        java.util.function.BiPredicate<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>, Species> lives =
                (biome, species) -> dev.nez.arksurvivalreturns.feature.spawn.SpeciesRange.lives(species, biomes.getOrThrow(biome));
        h.assertTrue(lives.test(Biomes.PLAINS, Species.TRICERATOPS) && lives.test(Biomes.PLAINS, Species.TYRANNOSAURUS), "Plains lost their grazers or the Rex");
        h.assertFalse(lives.test(Biomes.PLAINS, Species.VELOCIRAPTOR) || lives.test(Biomes.FOREST, Species.VELOCIRAPTOR), "Raptors left the dry scrub");
        h.assertTrue(lives.test(Biomes.DESERT, Species.VELOCIRAPTOR) && lives.test(Biomes.DESERT, Species.LYSTROSAURUS), "The desert lost its runners");
        h.assertFalse(lives.test(Biomes.PLAINS, Species.PTERANODON) || lives.test(Biomes.FOREST, Species.PTERANODON), "Pteranodons fly inland");
        h.assertTrue(lives.test(Biomes.BEACH, Species.PTERANODON), "Pteranodons left the shore");
        h.assertFalse(lives.test(Biomes.SNOWY_PLAINS, Species.PARASAUR) || lives.test(Biomes.SNOWY_PLAINS, Species.TRICERATOPS), "A warm grazer entered the snow");
        h.assertTrue(lives.test(Biomes.SNOWY_PLAINS, Species.MAMMOTH), "Mammoth range excludes snowy plains");
        h.assertFalse(lives.test(Biomes.PLAINS, Species.MAMMOTH), "Mammoth left the snow");
        h.assertTrue(lives.test(Biomes.SWAMP, Species.SARCO), "Sarco range excludes swamps");
        h.assertFalse(lives.test(Biomes.DESERT, Species.SARCO), "Sarco left the banks");
        h.assertTrue(lives.test(Biomes.OCEAN, Species.MEGALODON) && lives.test(Biomes.FROZEN_OCEAN, Species.MEGALODON), "Megalodon range excludes an ocean");
        h.assertFalse(lives.test(Biomes.MUSHROOM_FIELDS, Species.PARASAUR) || lives.test(Biomes.LUSH_CAVES, Species.PARASAUR), "Wildlife entered a refuge or a cave");
        h.setBlock(8, 2, 8, Blocks.WATER);
        h.assertFalse(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, pos, world.getRandom()), "Underwater spawn accepted");
        h.setBlock(8, 2, 8, Blocks.AIR);
        h.setBlock(8, 7, 8, Blocks.STONE);
        h.assertFalse(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, pos, world.getRandom()), "Covered spawn accepted");
        h.setBlock(8, 7, 8, Blocks.AIR);
        h.setBlock(8, 7, 8, Blocks.OAK_LEAVES);
        h.assertTrue(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, pos, world.getRandom()), "Safe forest canopy rejected");
        h.setBlock(8, 7, 8, Blocks.AIR);
        var first = create(h, Species.TRICERATOPS);
        var pack = first.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
        var second = create(h, Species.TRICERATOPS);
        second.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, pack);
        h.assertTrue(first.packId().equals(second.packId()), "Spawn cluster did not share one pack");
        first.discard(); second.discard();
        h.succeed();
    }
    private static void progression(GameTestHelper h) {
        var world = h.getLevel();
        var profile = ProgressionData.get(world);
        h.assertTrue(create(h, Species.ARGENTAVIS) instanceof FlyingCreatureEntity, "Argentavis missing flying classification");
        h.assertTrue(create(h, Species.PTERANODON) instanceof FlyingCreatureEntity, "Pteranodon missing flying classification");
        h.assertTrue(Species.ARGENTAVIS.cohesionDistance() >= 30, "Argent flock collapses into a tight pack");
        h.assertTrue(FlyingCreatureEntity.altitudeWeight(Species.ARGENTAVIS, 63 + 8, 63)
                < FlyingCreatureEntity.altitudeWeight(Species.ARGENTAVIS, 63 + 40, 63), "Lowland altitude penalty defeated");
        // GameTestServer moves world spawn to its random test arena after ServerStartedEvent.
        // The original anchor must stay easy and must not follow that later spawn change.
        var spawn = new BlockPos(profile.originX(), 64, profile.originZ());
        h.assertTrue(profile.levelAt(spawn) == 1, "Initial spawn is not easy");
        // A new world loads its overworld before it picks a spawn: nothing may lock or publish a layout
        // until then (it used to centre every band on 0,0), and the first read afterwards locks the spawn.
        var levelData = world.getServer().getWorldData().overworldData();
        world.getDataStorage().set(ProgressionData.TYPE, new ProgressionData(0, 0, 256, false));
        levelData.setInitialized(false);
        try {
            h.assertFalse(ProgressionData.get(world).initialized(), "The layout locked before the world had a spawn");
            h.assertTrue(ProgressionData.snapshot() == null, "A layout was published before the world had a spawn");
            h.assertTrue(ProgressionData.dangerAt(world, spawn) == -1, "Danger did not fail closed before the spawn existed");
        } finally {
            levelData.setInitialized(true);
        }
        var locked = ProgressionData.get(world);
        var respawn = levelData.getRespawnData().pos();
        h.assertTrue(locked.initialized() && locked.originX() == respawn.getX() && locked.originZ() == respawn.getZ(),
                "The first read after the spawn did not lock it");
        world.getDataStorage().set(ProgressionData.TYPE, profile);
        ProgressionData.get(world);
        var serialized = ProgressionData.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, profile).getOrThrow();
        var restored = ProgressionData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, serialized).getOrThrow();
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), world.registryAccess());
        try {
            var packet = new dev.nez.arksurvivalreturns.feature.map.DangerMapPayload(true, profile.originX(), profile.originZ(), profile.bandWidth());
            dev.nez.arksurvivalreturns.feature.map.DangerMapPayload.STREAM_CODEC.encode(buffer, packet);
            h.assertTrue(packet.equals(dev.nez.arksurvivalreturns.feature.map.DangerMapPayload.STREAM_CODEC.decode(buffer)), "Map profile changed in transit");
        } finally { buffer.release(); }
        for (int i = 0; i < 5; i++) {
            var pos = new BlockPos(profile.originX() + i * profile.bandWidth(), 64, profile.originZ());
            h.assertTrue(restored.levelAt(pos) == profile.levelAt(pos), "Saved progression changed");
        }
        var biomes = world.registryAccess().lookupOrThrow(Registries.BIOME);
        for (var biome : biomes.listElements().toList()) {
            h.assertTrue(SpawnRules.speciesAllowed(Species.PTERANODON, biome, 1), "Biome has no starter wildlife: " + biome);
            for (var species : Species.values()) for (int danger = 1; danger <= dev.nez.arksurvivalreturns.feature.spawn.DangerBands.ZONES; danger++) {
                h.assertTrue(SpawnRules.speciesAllowed(species, biome, danger) == species.livesAt(danger), "Displayed danger and eligibility disagree: " + species);
            }
        }
        var visit = new BiomeAnnouncements.Visit();
        var a = new BiomeAnnouncements.Region(net.minecraft.world.level.Level.OVERWORLD.identifier(), Biomes.PLAINS.identifier(), 1);
        var b = new BiomeAnnouncements.Region(a.dimension(), a.biome(), 2);
        var c = new BiomeAnnouncements.Region(a.dimension(), Biomes.FOREST.identifier(), 2);
        h.assertTrue(visit.update(a), "Arrival did not announce");
        h.assertFalse(visit.update(a), "Repeated message while standing still");
        h.assertFalse(visit.update(b), "Boundary jitter announced too soon");
        h.assertFalse(visit.update(a), "Boundary jitter repeated old region");
        h.assertFalse(visit.update(b), "First crossing check announced too soon");
        h.assertTrue(visit.update(b), "Danger-only crossing did not announce");
        h.assertFalse(visit.update(c), "Biome change did not debounce");
        h.assertTrue(visit.update(c), "Biome name change did not announce");
        h.assertFalse(visit.update(a), "Return did not debounce");
        h.assertTrue(visit.update(a), "Return visit was suppressed");
        var far = new BlockPos(20_000_000, 64, 20_000_000);
        int chunks = world.getChunkSource().getLoadedChunksCount();
        h.assertTrue(SpawnRules.surface(world, far.getX(), far.getZ()) == null, "Unloaded terrain was sampled");
        h.assertFalse(SpawnRules.canSpawn(ModContent.CREATURES.get(Species.PTERANODON).get(), world,
                EntitySpawnReason.NATURAL, far, world.getRandom()), "Unloaded spawn accepted");
        h.assertTrue(world.getChunkSource().getLoadedChunksCount() == chunks, "Spawn check loaded chunks");
        h.succeed();
    }
    private static void population(GameTestHelper h) {
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
        var world = h.getLevel();
        var viewer = h.absolutePos(new BlockPos(32, 2, 32));
        var oldProgression = ProgressionData.get(world);
        var animals = new java.util.ArrayList<CreatureEntity>();
        try {
            world.getDataStorage().set(ProgressionData.TYPE, new ProgressionData(viewer.getX() - 256, viewer.getZ(), 256, true));
            h.assertTrue(DangerTier.at(world, viewer).dangerLevel() == 2, "Fixture is not danger 2");
            var trike = ModContent.CREATURES.get(Species.TRICERATOPS).get();
            h.assertTrue(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, viewer, world.getRandom()), "Valid danger-2 trike spawn rejected");
            h.assertFalse(SpawnRules.speciesAllowed(Species.TRICERATOPS, world.getBiome(viewer), 3), "Plant eater allowed at danger 3");
            h.assertTrue(SpawnRules.canSpawn(trike, world, EntitySpawnReason.NATURAL, viewer.above(4), world.getRandom()) == false, "Covered spawn accepted");
            h.assertFalse(SpawnRules.speciesAllowed(Species.TYRANNOSAURUS, world.getBiome(viewer), 1), "Apex allowed at danger 1");
            h.assertTrue(SpawnRules.speciesAllowed(Species.TYRANNOSAURUS, world.getBiome(viewer), 3), "Apex rejected at danger 3");
            // A vanilla spawn cluster shares one pack identity and stays inside the local level band.
            var difficulty = world.getCurrentDifficultyAt(viewer);
            net.minecraft.world.entity.SpawnGroupData pack = null;
            for (int i = 0; i < 3; i++) {
                var mob = ModContent.CREATURES.get(Species.TRICERATOPS).get().create(world, EntitySpawnReason.NATURAL);
                mob.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(viewer.offset(i, 0, 0)));
                pack = mob.finalizeSpawn(world, difficulty, EntitySpawnReason.NATURAL, pack);
                world.addFreshEntity(mob);
                animals.add(mob);
            }
            h.assertTrue(animals.stream().allMatch(c -> c.packId().equals(animals.getFirst().packId())), "Spawn cluster split its pack");
            for (var creature : animals) {
                var tier = DangerTier.at(world, creature.blockPosition());
                h.assertTrue(creature.creatureLevel() >= Config.MIN_LEVEL.get(tier).get()
                        && creature.creatureLevel() <= Config.MAX_LEVEL.get(tier).get(), "Level outside local danger range");
            }
        } finally {
            animals.forEach(net.minecraft.world.entity.Entity::discard);
            world.getDataStorage().set(ProgressionData.TYPE, oldProgression);
        }
        h.succeed();
    }
    private static void combatTiming(GameTestHelper h) {
        var world = h.getLevel();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
        var raptor = create(h, Species.VELOCIRAPTOR);
        // Test the hit frame with stationary actors; gravity and overlap can move a target out of reach.
        raptor.setNoGravity(true);
        raptor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, 8))));
        world.addFreshEntity(raptor);
        var llama = net.minecraft.world.entity.EntityType.LLAMA.create(world, EntitySpawnReason.COMMAND);
        llama.setNoAi(true);
        llama.setNoGravity(true);
        llama.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        llama.setHealth(1000);
        llama.setPos(raptor.position().add(0, 0, 1.5));
        world.addFreshEntity(llama);
        var clips = CreatureAttackClips.of(Species.VELOCIRAPTOR);
        int hitDelay = (int)Math.round(clips.attackTicks() * Config.COMBAT_HIT_FRACTION.get());
        int cooldown = clips.attackTicks() + (int)Math.round(clips.attackTicks() * Config.COMBAT_RECOVERY_FRACTION.get());
        float before = llama.getHealth();
        float[] baseline = {before};
        h.assertTrue(raptor.strike(llama), "Raptor strike was rejected");
        h.assertTrue(llama.getHealth() == before, "Damage landed before the wind-up");
        h.runAfterDelay(hitDelay - 1, () -> h.assertTrue(llama.getHealth() == before, "Damage landed before the hit frame"));
        h.runAfterDelay(hitDelay + 2, () -> {
            h.assertTrue(llama.getHealth() < baseline[0], "The bite never landed on its hit frame");
            baseline[0] = llama.getHealth();
            h.assertFalse(raptor.canStrike(), "Attack cooldown ended with the clip");
        });
        h.runAfterDelay(cooldown + 4, () -> {
            h.assertTrue(raptor.canStrike(), "Attack cooldown never ended");
            // Within sight but out of melee reach: the wind-up starts, the hit has to whiff.
            llama.setPos(raptor.position().add(0, 0, 6));
            h.assertTrue(raptor.strike(llama), "Out-of-reach wind-up was rejected (line of sight is clear)");
        });
        h.runAfterDelay(cooldown + 4 + clips.attackTicks() + 2, () -> {
            h.assertTrue(llama.getHealth() == baseline[0], "A whiffed swing still landed damage");
            raptor.discard(); llama.discard();
            h.succeed();
        });
    }
    private static void behavior(GameTestHelper h) {
        var world = h.getLevel();
        long originalTime = world.getDefaultClockTime();
        var clock = world.dimensionType().defaultClock().orElseThrow();
        world.clockManager().setTotalTicks(clock, 18000); // Wildlife predation is now a nighttime routine.
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
        var predator = create(h, Species.VELOCIRAPTOR);
        predator.initializeLevel(40);
        predator.wildlife().mind().restoreNeeds(0.8, 0.1, 0.1);
        predator.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 4))));
        predator.setYRot(0); predator.yBodyRot = 0; predator.yHeadRot = 0; predator.setOnGround(true);
        var prey = net.minecraft.world.entity.EntityType.LLAMA.create(world, EntitySpawnReason.COMMAND);
        prey.setNoAi(true);
        prey.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 12))));
        world.addFreshEntity(predator); world.addFreshEntity(prey);
        int chunks = world.getChunkSource().getLoadedChunksCount();
        try {
            var creative = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            h.assertFalse(dev.nez.arksurvivalreturns.feature.behavior.WildlifeSenses.validTarget(creative), "Creative player became prey");
            h.assertTrue(dev.nez.arksurvivalreturns.feature.behavior.WildlifeSenses.detect(predator, prey).visible(), "Open sight failed");
            for (int i = 0; i < 8; i++) predator.wildlife().think();
            h.assertTrue(predator.behavior() == dev.nez.arksurvivalreturns.feature.behavior.BehaviorState.HUNT && predator.getTarget() == prey, "Hungry predator did not hunt wildlife: " + GameTestCleanup.describe(predator));
            float hp = prey.getHealth();
            for (int x = 0; x < 16; x++) for (int y = 2; y <= 10; y++) h.setBlock(x, y, 8, Blocks.STONE);
            h.assertFalse(dev.nez.arksurvivalreturns.feature.behavior.WildlifeSenses.detect(predator, prey).visible(), "Sight penetrated wall");
            predator.wildlife().think();
            h.assertTrue(predator.behavior() == dev.nez.arksurvivalreturns.feature.behavior.BehaviorState.INVESTIGATE && predator.getTarget() == null, "Hidden target remained in combat");
            h.assertTrue(prey.getHealth() == hp, "Melee hit through wall");
            for (int x = 0; x < 16; x++) for (int y = 2; y <= 10; y++) h.setBlock(x, y, 8, Blocks.AIR);
            prey.setPos(predator.position().add(0, 0, 2)); prey.setHealth(0.1f);
            for (int i = 0; i < 8; i++) predator.wildlife().think();
            h.assertTrue(predator.isStriking(), "Close visible predator never began its strike");
            // combat_timing covers the wind-up; land the bite directly to verify the kill feeds the mind.
            h.assertTrue(predator.doHurtTarget(world, prey), "Close visible attack failed");
            h.assertFalse(prey.isAlive(), "Close visible attack failed");
            h.assertTrue(predator.wildlife().mind().hunger() < 0.1, "Kill did not satisfy predator hunger");
            h.assertTrue(world.getChunkSource().getLoadedChunksCount() == chunks,
                    "Behavior loaded chunks: was=" + chunks + " now=" + world.getChunkSource().getLoadedChunksCount());
        } finally { predator.discard(); prey.discard(); world.clockManager().setTotalTicks(clock, originalTime); }
        h.succeed();
    }
    private static final class MovementProbe extends CreatureEntity {
        MovementProbe(net.minecraft.server.level.ServerLevel world, Species species) { super(ModContent.CREATURES.get(species).get(), world, species); }
        void waterStep(net.minecraft.world.phys.Vec3 input) { travelInWater(input, 0, false, getY()); }
    }
    private static boolean berry(ItemStack stack) { return ModContent.BERRIES.values().stream().anyMatch(i -> stack.is(i.get())); }
    private static void grassBerries(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(8, 2, 8));
        var found = new HashSet<Item>();
        int berryRolls = 0, seeds = 0, tallRolls = 0, fiberRolls = 0;
        world.getRandom().setSeed(73921L);
        for (int i = 0; i < 2000; i++) {
            var drops = Block.getDrops(Blocks.SHORT_GRASS.defaultBlockState(), world, pos, null, null, ItemStack.EMPTY);
            for (var stack : drops) {
                if (berry(stack)) { found.add(stack.getItem()); berryRolls++; h.assertTrue(stack.getCount() >= 1 && stack.getCount() <= 2, "Invalid berry stack size"); }
                if (stack.is(ModContent.PLANT_FIBER.get())) fiberRolls++;
                if (stack.is(Items.WHEAT_SEEDS)) seeds++;
            }
            var sheared = Block.getDrops(Blocks.SHORT_GRASS.defaultBlockState(), world, pos, null, null, new ItemStack(Items.SHEARS));
            h.assertTrue(sheared.stream().noneMatch(ArkGameTests::berry), "Shears duplicated berries");
            h.assertTrue(sheared.stream().noneMatch(s -> s.is(ModContent.PLANT_FIBER.get())), "Shears duplicated plant fiber");
            var upper = Block.getDrops(Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), world, pos, null, null, ItemStack.EMPTY);
            h.assertTrue(upper.stream().noneMatch(ArkGameTests::berry), "Tall grass upper half duplicated berries");
            h.assertTrue(upper.stream().noneMatch(s -> s.is(ModContent.PLANT_FIBER.get())), "Tall grass upper half duplicated fiber");
            var lower = Block.getDrops(Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), world, pos, null, null, ItemStack.EMPTY);
            if (lower.stream().anyMatch(ArkGameTests::berry)) tallRolls++;
        }
        h.assertTrue(found.size() == 4, "Not all four berries are obtainable");
        h.assertTrue(berryRolls > 500 && berryRolls < 900, "Unexpected berry drop rate: " + berryRolls);
        h.assertTrue(tallRolls > 500 && tallRolls < 900, "Tall grass did not yield one normal berry roll");
        h.assertTrue(fiberRolls == 2000, "Grass should yield fiber on every break: " + fiberRolls);
        h.assertTrue(seeds > 0, "Vanilla seed drops were lost");
        var dirt = Block.getDrops(Blocks.GRASS_BLOCK.defaultBlockState(), world, pos, null, null, ItemStack.EMPTY);
        h.assertTrue(dirt.stream().noneMatch(ArkGameTests::berry), "Grass blocks should not drop berries");
        h.succeed();
    }
    private ArkGameTests() {}
}
