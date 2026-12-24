package dev.nez.arksurvivalreturns.gametest;

import com.mojang.authlib.GameProfile;
import dev.nez.arksurvivalreturns.ArkSurvivalReturns;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.feature.inventory.ArkInventoryMenu;
import dev.nez.arksurvivalreturns.feature.levels.ArkLevels;
import dev.nez.arksurvivalreturns.feature.primitive.*;
import dev.nez.arksurvivalreturns.feature.spawn.DangerTier;
import dev.nez.arksurvivalreturns.feature.station.*;
import dev.nez.arksurvivalreturns.registry.ModContent;
import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import static dev.nez.arksurvivalreturns.feature.primitive.PrimitiveContent.*;

/** Compress travel, mining time, attack cooldowns and cooking. Keep payment, loot and XP on the server. */
final class FirstHourGameTests {
    private enum Fault { NONE, NO_PICK, NO_FIBER }
    private enum Stop { OTHER, TWIGS, NO_OFFER, REFUSED }
    private static final class Stuck extends RuntimeException {
        final Stop reason;
        Stuck(Stop reason, String message) { super(message); this.reason = reason; }
    }

    static void firstHour(GameTestHelper h) {
        check(h, Fault.NONE, Stop.OTHER, 0);
        h.succeed();
    }

    static void catchesFaults(GameTestHelper h) {
        check(h, Fault.NO_PICK, Stop.NO_OFFER, 0);
        check(h, Fault.NO_FIBER, Stop.REFUSED, 60);
        h.succeed();
    }

    private static void check(GameTestHelper h, Fault fault, Stop expected, int offset) {
        // A 35% twig roll can miss three sticks in 15 leaves. Only that shortage permits a
        // fresh player on untouched ground. Never retry a refused craft or pool inventories.
        for (int attempt = 0; attempt < 4; attempt++) {
            var run = new FirstHourGameTests(h, fault, offset + 14 * attempt);
            try {
                run.play();
                h.assertTrue(fault == Fault.NONE, "Completed despite " + fault);
                return;
            } catch (Stuck failure) {
                if (failure.reason == Stop.TWIGS && attempt < 3) {
                    ArkSurvivalReturns.LOGGER.info("Fresh start after {}", failure.getMessage());
                    continue;
                }
                if (fault == Fault.NO_PICK && run.step.equals("Rock Pickaxe") && run.crafts == 1
                        && failure.reason == expected) return;
                if (fault == Fault.NO_FIBER && run.step.equals("Stone Hatchet") && run.crafts == 0
                        && run.count(ModContent.PLANT_FIBER.get()) == 0 && failure.reason == expected) return;
                h.fail(failure.getMessage());
                return;
            }
        }
    }

    private final ServerLevel level;
    private final FakePlayer player;
    private final Fault fault;
    private final BlockPos origin;
    private final ArrayDeque<BlockPos> leaves = new ArrayDeque<>(), logs = new ArrayDeque<>();
    private final ArrayDeque<BlockPos> grass = new ArrayDeque<>(), rocks = new ArrayDeque<>();
    private String step = "Survival start";
    private int broken, crafts, benches;

    private FirstHourGameTests(GameTestHelper h, Fault fault, int offset) {
        level = h.getLevel();
        origin = h.absolutePos(new BlockPos(6, 2, 6 + offset));
        this.fault = fault;
        player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FirstHour"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setInvulnerable(false);
    }

    private Stuck stuck(Stop reason, String detail) {
        return new Stuck(reason, step + " after " + broken + " blocks and " + crafts + " crafts at level "
                + ArkLevels.get(player).level() + " — " + detail);
    }

    private void require(boolean ok, String detail) {
        if (!ok) throw stuck(Stop.OTHER, detail);
    }

    private void terrain() {
        var generator = level.getChunkSource().getGenerator();
        var random = RandomSource.create(17);
        var oak = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getOrThrow(TreeFeatures.OAK).value();
        for (int x = 0; x < 6; x++) {
            var root = origin.offset(x * 7, 0, 0);
            level.setBlockAndUpdate(root.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            require(oak.place(level, generator, random, root), "oak feature failed");
            for (var pos : BlockPos.betweenClosed(root.offset(-2, 0, -2), root.offset(2, 8, 2))) {
                var state = level.getBlockState(pos);
                if (state.is(BlockTags.LEAVES)) leaves.add(pos.immutable());
                if (state.is(Blocks.OAK_LOG)) logs.add(pos.immutable());
            }
        }
        for (int i = 0; i < 120; i++) {
            var pos = origin.offset(45 + i % 24, 0, i / 24);
            level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            if (i < 32) {
                require(LOOSE_ROCK_FEATURE.get().place(NoneFeatureConfiguration.INSTANCE, level, generator, random, pos),
                        "loose rock feature failed on grass");
                rocks.add(pos);
            } else {
                level.setBlockAndUpdate(pos, Blocks.SHORT_GRASS.defaultBlockState());
                grass.add(pos);
            }
        }
        for (int x = 72; x < 86; x++)
            level.setBlockAndUpdate(origin.east(x).below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(origin.east(72), Blocks.STONE.defaultBlockState());
    }

    private int count(Item item) { return player.getInventory().countItem(item); }

    private void hold(Item item) {
        var bag = player.getInventory();
        for (int i = 0; i < 36; i++) {
            if (item == Items.AIR ? bag.getItem(i).isEmpty() : bag.getItem(i).is(item)) {
                bag.setItem(i, bag.setSelectedItem(bag.getItem(i)));
                return;
            }
        }
        throw stuck(Stop.OTHER, "cannot equip " + item);
    }

    private void collect(BlockPos pos, boolean suppressFiber) {
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1.5))) {
            if (suppressFiber && drop.getItem().is(ModContent.PLANT_FIBER.get())) {
                drop.discard();
                continue;
            }
            drop.setNoPickUpDelay();
            drop.playerTouch(player);
        }
    }

    private void mine(BlockPos pos, Item tool) {
        require(pos != null && !level.isEmptyBlock(pos), "source exhausted for " + tool);
        player.setPos(Vec3.atBottomCenterOf(pos.west()));
        hold(tool);
        boolean plant = level.getBlockState(pos).is(Blocks.SHORT_GRASS);
        require(player.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), "break failed at " + pos);
        broken++;
        collect(pos, plant && fault == Fault.NO_FIBER);
    }

    private void gather(int stone, int fiber, int sticks, int limit) {
        while (count(ROCK.get()) < stone && broken < limit) mine(rocks.poll(), Items.AIR);
        // Even the no-fiber control takes the same number of swings and submits the craft.
        for (int i = count(ModContent.PLANT_FIBER.get()); i < fiber && broken < limit; i++)
            mine(grass.poll(), Items.AIR);
        while (count(Items.STICK) < sticks && broken < limit) mine(leaves.poll(), Items.AIR);
        if (count(Items.STICK) < sticks) throw stuck(Stop.TWIGS, "too few twigs within " + limit + " blocks");
    }

    private void craft(Item item, int times, BlockPos bench) {
        var bag = player.getInventory();
        String station = InventoryCrafting.STATION;
        // FakePlayer.openMenu is a no-op. Install the server menu and let craft validate it.
        if (bench == null) player.containerMenu = new ArkInventoryMenu(1, bag);
        else {
            player.setPos(Vec3.atBottomCenterOf(bench.west()));
            station = ((StationBlock) level.getBlockState(bench).getBlock()).stationId();
            player.containerMenu = new WorkstationMenu(2, bag, bench, station);
        }
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        try {
            for (var c : WorkstationCatalog.get(station).crafts()) {
                if (!c.variant().item().equals(id) || fault == Fault.NO_PICK && item == ROCK_PICKAXE.get()) continue;
                String key = "i:" + c.category().id() + "/" + (c.group() == null ? "" : c.group().group() + "/") + c.entry().family();
                var packet = new WorkstationPayload.Craft(station, id, times, key,
                        c.entry().variants().indexOf(c.variant()), player.containerMenu.containerId);
                int before = count(item);
                if (!WorkstationCrafting.craft(player, packet)) throw stuck(Stop.REFUSED, "craft refused for " + id);
                require(count(item) == before + times * c.variant().count(), "missing output " + id);
                crafts += times;
                return;
            }
            throw stuck(Stop.NO_OFFER, station + " does not offer " + id);
        } finally {
            player.containerMenu = player.inventoryMenu;
        }
    }

    private void make(Item item) { craft(item, 1, null); }

    private void click(BlockPos pos, Item item) {
        player.setPos(Vec3.atBottomCenterOf(pos.west()));
        hold(item);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos.above()), Direction.UP, pos, false);
        require(player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit)
                .consumesAction(), "click failed with " + item);
    }

    private void place(BlockPos pos, Item item) {
        click(pos.below(), item);
        require(level.getBlockState(pos).getBlock().asItem() == item, "placement failed for " + item);
        if (level.getBlockState(pos).getBlock() instanceof StationBlock) benches++;
    }

    private void hunt() {
        var prey = ModContent.CREATURES.get(Species.PARASAUR).get().create(level, EntitySpawnReason.COMMAND);
        var pos = origin.east(76);
        prey.setPos(Vec3.atBottomCenterOf(pos));
        prey.initializeLevel(Config.MIN_LEVEL.get(DangerTier.EASY).get());
        prey.setNoAi(true);
        require(level.addFreshEntity(prey), "could not spawn Parasaur");
        player.setPos(Vec3.atBottomCenterOf(pos.west(2)));
        hold(STONE_HATCHET.get());
        // Advance equipment and attack recharge between swings. No damage or kill XP is scripted.
        for (int i = 0; i < 50 && prey.isAlive(); i++) {
            for (int t = 0; t < 28; t++) player.doTick();
            prey.invulnerableTime = 0;
            player.attack(prey);
        }
        require(!prey.isAlive(), "Parasaur survived");
        collect(pos, false);
        require(count(RAW_MEAT.get(DinoMeat.HERBIVORE).get()) > 0, "no raw meat from kill");
    }

    private void cook() {
        var pos = origin.east(79);
        make(STONE_FIRE_ITEM.get());
        make(FIRE_STARTER.get());
        place(pos, STONE_FIRE_ITEM.get());
        mine(logs.poll(), STONE_HATCHET.get());
        click(pos, Items.OAK_LOG);
        for (int i = 0; i < 32 && !level.getBlockState(pos).getValue(StoneFireBlock.LIT); i++) {
            if (count(FIRE_STARTER.get()) == 0) {
                gather(0, 6, 4, 300);
                make(FIRE_STARTER.get());
            }
            click(pos, FIRE_STARTER.get());
        }
        require(level.getBlockState(pos).getValue(StoneFireBlock.LIT), "fire never lit");
        step = "Cooked meat";
        click(pos, RAW_MEAT.get(DinoMeat.HERBIVORE).get());
        var fire = (StoneFireBlockEntity) level.getBlockEntity(pos);
        for (int i = 0; i < 1000 && fire.cooked().isEmpty(); i++) fire.step();
        click(pos, Items.AIR);
        require(count(COOKED_MEAT.get(DinoMeat.HERBIVORE).get()) > 0, "spit produced no cooked meat: burn=" + fire.burnTicks() + " spit=" + fire.spit() + " cooked=" + fire.cooked() + " raw carried=" + count(RAW_MEAT.get(DinoMeat.HERBIVORE).get()));
    }

    private void play() {
        require(player.gameMode() == GameType.SURVIVAL && player.getInventory().isEmpty()
                && ArkLevels.get(player).level() == 0 && !level.getGameRules().get(GameRules.KEEP_INVENTORY)
                && Config.WORKSTATION_LEVEL_GATE.get(), "expected empty survival, level zero, gates on, keepInventory off");
        terrain();
        step = "Stone Hatchet";
        gather(2, 8, 3, 25);
        make(STONE_HATCHET.get());
        require(broken <= 25, "over 25 blocks");
        step = "Rock Pickaxe";
        gather(4, 10, 3, 60);
        make(ROCK_PICKAXE.get());
        require(broken <= 60 && benches == 0, "over 60 blocks or a bench was placed");
        step = "Mine cobblestone";
        mine(origin.east(72), ROCK_PICKAXE.get());
        require(count(Items.COBBLESTONE) > 0, "pickaxe yielded no cobblestone");
        step = "Hunt";
        hunt();
        step = "Lit Stone Fire";
        gather(8, 10, 10, 300);
        cook();
        step = "Working Station";
        gather(0, 10, 0, 300);
        while (count(Items.OAK_LOG) < 7) mine(logs.poll(), STONE_HATCHET.get());
        craft(Items.OAK_PLANKS, 3, null);
        make(StationContent.WORKING_STATION.get().asItem());
        var work = origin.east(82);
        place(work, StationContent.WORKING_STATION.get().asItem());
        step = "Armoury";
        gather(6, 12, 0, 300);
        while (count(Items.OAK_LOG) < 10) mine(logs.poll(), STONE_HATCHET.get());
        craft(Items.OAK_PLANKS, 4, null);
        craft(StationContent.ARMOURY.get().asItem(), 1, work);
        var armoury = origin.east(85);
        place(armoury, StationContent.ARMOURY.get().asItem());
        step = "Bow";
        gather(0, 20, 4, 300);
        craft(Items.BOW, 1, armoury);
        step = "Arrows";
        gather(4, 8, 8, 300);
        craft(SHARP_ROCK.get(), 2, null);
        craft(Items.ARROW, 2, armoury);
        require(count(Items.BOW) > 0 && count(Items.ARROW) >= 8, "missing bow or eight arrows");
        ArkSurvivalReturns.LOGGER.info("First hour: {} blocks, {} crafts, level {}", broken, crafts, ArkLevels.get(player).level());
    }
}
