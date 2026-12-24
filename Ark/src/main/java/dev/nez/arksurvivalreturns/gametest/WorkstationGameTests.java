package dev.nez.arksurvivalreturns.gametest;

import com.mojang.authlib.GameProfile;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.feature.levels.ArkLevels;
import dev.nez.arksurvivalreturns.feature.primitive.PrimitiveContent;
import dev.nez.arksurvivalreturns.feature.station.*;
import dev.nez.arksurvivalreturns.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class WorkstationGameTests {
    static void assertCraftable(GameTestHelper h, String item) {
        h.assertTrue(WorkstationCatalog.all().values().stream().flatMap(s -> s.crafts().stream())
                .anyMatch(c -> c.variant().item().equals(item)), "Missing workstation recipe: " + item);
    }
    /** Exercise the same entry point as a client craft packet, with real inventory and tags. */
    static void run(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(java.util.UUID.randomUUID(), "ArkWorkstation"));
        BlockPos rel = new BlockPos(3, 2, 3), pos = h.absolutePos(rel);
        h.setBlock(rel, StationContent.ARMOURY.get().defaultBlockState());
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        var menu = new WorkstationMenu(77, player.getInventory(), pos, "arksurvivalreturns:armoury");
        player.containerMenu = menu;
        var inventory = player.getInventory(); inventory.clearContent();
        inventory.setItem(0, new ItemStack(PrimitiveContent.SHARP_ROCK.get(), 5));
        inventory.setItem(1, new ItemStack(Items.STICK, 14));
        inventory.setItem(2, new ItemStack(ModContent.PLANT_FIBER.get(), 12));
        var allArrows = new WorkstationPayload.Craft(menu.station, "minecraft:arrow", -1, "i:wood/arrow", 0, 77);
        ArkLevels.setLevel(player, 0); player.experienceLevel = 0;
        boolean levelGate = Config.WORKSTATION_LEVEL_GATE.get();
        try {
            Config.WORKSTATION_LEVEL_GATE.set(true);
            var before = inventory.getNonEquipmentItems().stream().map(ItemStack::copy).toList();
            h.assertFalse(WorkstationCrafting.craft(player, allArrows), "Low level must not craft arrows with the gate enabled");
            for (int i = 0; i < before.size(); i++)
                h.assertTrue(ItemStack.matches(before.get(i), inventory.getItem(i)), "Level rejection changed inventory slot " + i);
            Config.WORKSTATION_LEVEL_GATE.set(false);
            h.assertTrue(WorkstationCrafting.craft(player, allArrows) && inventory.countItem(Items.ARROW) == 12,
                    "Disabling the level gate must allow the same funded low-level craft");
        } finally { Config.WORKSTATION_LEVEL_GATE.set(levelGate); }
        inventory.clearContent();
        inventory.setItem(0, new ItemStack(PrimitiveContent.SHARP_ROCK.get(), 5));
        inventory.setItem(1, new ItemStack(Items.STICK, 14));
        inventory.setItem(2, new ItemStack(ModContent.PLANT_FIBER.get(), 12));
        ArkLevels.setLevel(player, 50); player.experienceLevel = 50;
        player.setPos(pos.getX() + 20, pos.getY(), pos.getZ());
        h.assertFalse(WorkstationCrafting.craft(player, allArrows), "A remote packet must not craft");
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        h.assertFalse(WorkstationCrafting.craft(player, new WorkstationPayload.Craft("arksurvivalreturns:working_station", "minecraft:arrow", 1, "i:wood/arrow", 0, 77)), "Wrong bench must be refused");
        h.assertFalse(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, "minecraft:diamond", 1, "i:wood/arrow", 0, 77)), "Forged output must be refused");
        h.assertFalse(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, "minecraft:arrow", Integer.MAX_VALUE, "i:wood/arrow", 0, 77)), "Overflow craft must be refused");
        h.assertTrue(WorkstationCrafting.craft(player, allArrows), "Shift must craft the affordable maximum");
        h.assertTrue(inventory.countItem(Items.ARROW) == 12 && inventory.countItem(ModContent.PLANT_FIBER.get()) == 0
                && inventory.countItem(PrimitiveContent.SHARP_ROCK.get()) == 2 && inventory.countItem(Items.STICK) == 2, "Shift paid the wrong cost or output");
        // With every slot occupied and ingredients only partly consumed, output must drop.
        for (int s = 0; s < inventory.getNonEquipmentItems().size(); s++) inventory.setItem(s, new ItemStack(Items.COBBLESTONE, 64));
        inventory.setItem(0, new ItemStack(PrimitiveContent.SHARP_ROCK.get(), 64));
        inventory.setItem(1, new ItemStack(Items.STICK, 64)); inventory.setItem(2, new ItemStack(ModContent.PLANT_FIBER.get(), 64));
        GameTestCleanup.pockets(player, true);
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, "minecraft:arrow", 1, "i:wood/arrow", 0, 77)), "Full inventory must still craft");
        var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4), e -> e.getItem().is(Items.ARROW));
        h.assertTrue(dropped.stream().mapToInt(e -> e.getItem().getCount()).sum() == 4, "Overflow did not drop four arrows: near=" + dropped.size() + " wide=" + level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(24)).stream().map(e -> e.getItem() + "@" + e.blockPosition().subtract(pos)).toList()
                + " carried=" + inventory.countItem(Items.ARROW));
        GameTestCleanup.pockets(player, false);
        dropped.forEach(ItemEntity::discard);
        // Mixed wood pays the two tags in the proposed Armoury recipe.
        h.setBlock(rel, StationContent.WORKING_STATION.get().defaultBlockState());
        menu = new WorkstationMenu(78, inventory, pos, "arksurvivalreturns:working_station"); player.containerMenu = menu;
        inventory.clearContent(); inventory.setItem(0, new ItemStack(Items.OAK_LOG, 3)); inventory.setItem(1, new ItemStack(Items.SPRUCE_LOG, 3));
        inventory.setItem(2, new ItemStack(Items.OAK_PLANKS, 8)); inventory.setItem(3, new ItemStack(Items.BIRCH_PLANKS, 8));
        inventory.setItem(4, new ItemStack(PrimitiveContent.ROCK.get(), 6)); inventory.setItem(5, new ItemStack(ModContent.PLANT_FIBER.get(), 12));
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, "arksurvivalreturns:armoury", 1, "i:camp/stations/armoury", 0, 78)),
                "Registered planned Armoury must craft at its proposed mixed-tag cost");
        h.assertTrue(inventory.countItem(StationContent.ARMOURY_ITEM.get()) == 1, "Armoury output missing");
        // Trim an actual damaged, named armour piece; components must survive the inventory craft.
        h.setBlock(rel, StationContent.SMITHING_TABLE.get().defaultBlockState());
        menu = new WorkstationMenu(79, inventory, pos, "arksurvivalreturns:smithing_table"); player.containerMenu = menu;
        inventory.clearContent();
        var smith = WorkstationCatalog.get(menu.station);
        var trim = smith.crafts().stream().filter(c -> c.variant().apply() && c.variant().item().equals("minecraft:coast_armor_trim_smithing_template")).findFirst().orElseThrow();
        ItemStack armour = new ItemStack(Items.IRON_CHESTPLATE);
        armour.set(net.minecraft.core.component.DataComponents.DAMAGE, 7);
        armour.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Bound armour"));
        inventory.setItem(0, new ItemStack(Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE)); inventory.setItem(1, armour); inventory.setItem(2, new ItemStack(Items.IRON_INGOT));
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, trim.variant().item(), 1,
                "i:trims/armour_trim", trim.entry().variants().indexOf(trim.variant()), 79)), "Smithing graph must apply a trim");
        ItemStack trimmed = inventory.getNonEquipmentItems().stream().filter(s -> s.is(Items.IRON_CHESTPLATE)).findFirst().orElseThrow();
        h.assertTrue(trimmed.has(net.minecraft.core.component.DataComponents.TRIM) && trimmed.getDamageValue() == 7
                && trimmed.getHoverName().getString().equals("Bound armour"), "Trimming lost armour components");
        // Tonics keep the effect in the original result data instead of producing an empty stew.
        h.setBlock(rel, StationContent.MEDICINE_BENCH.get().defaultBlockState());
        menu = new WorkstationMenu(80, inventory, pos, "arksurvivalreturns:medicine_bench"); player.containerMenu = menu;
        inventory.clearContent();
        var medicine = WorkstationCatalog.get(menu.station);
        var tonic = medicine.crafts().stream().filter(c -> c.variant().item().equals("minecraft:suspicious_stew") && c.variant().cost().containsKey("minecraft:poppy")).findFirst().orElseThrow();
        int slot = 0;
        for (var cost : tonic.variant().cost().entrySet()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(cost.getKey()));
            inventory.setItem(slot++, new ItemStack(item, cost.getValue()));
        }
        var tonicPacket = new WorkstationPayload.Craft(menu.station, tonic.variant().item(), 1,
                "i:tonics/suspicious_stew", tonic.entry().variants().indexOf(tonic.variant()), 80);
        h.assertTrue(WorkstationCrafting.craft(player, tonicPacket), "Medicine graph must mix the flower tonic");
        ItemStack stew = inventory.getNonEquipmentItems().stream().filter(s -> s.is(Items.SUSPICIOUS_STEW)).findFirst().orElseThrow();
        h.assertTrue(stew.has(net.minecraft.core.component.DataComponents.SUSPICIOUS_STEW_EFFECTS), "The flower's tonic effect was lost");
        inventory.clearContent(); slot = 0;
        for (var cost : tonic.variant().cost().entrySet()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(cost.getKey()));
            inventory.setItem(slot++, new ItemStack(item, cost.getValue()));
        }
        var before = inventory.getNonEquipmentItems().stream().map(ItemStack::copy).toList();
        h.setBlock(rel, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.assertFalse(WorkstationCrafting.craft(player, tonicPacket), "A removed bench must invalidate its menu");
        for (int i = 0; i < before.size(); i++)
            h.assertTrue(ItemStack.matches(before.get(i), inventory.getItem(i)), "Rejected removed-bench craft changed inventory slot " + i);
        h.setBlock(rel, StationContent.MEDICINE_BENCH.get().defaultBlockState());
        h.assertTrue(WorkstationCrafting.craft(player, tonicPacket), "The same funded request must work with the bench restored");
        saddlery(h, player, rel, pos);
        inventoryGraph(h, player);
        player.containerMenu = player.inventoryMenu; inventory.clearContent();
    }
    /** The inventory's own graph replaced its 2x2 grid: the grid is hidden, the graph stays open anywhere and knaps tools. */
    private static void inventoryGraph(GameTestHelper h, net.minecraft.server.level.ServerPlayer player) {
        var inventory = player.getInventory();
        h.assertTrue(player.inventoryMenu.slots.stream().filter(InventoryCrafting::handGrid).count() == 5
                && player.inventoryMenu.slots.stream().filter(InventoryCrafting::handGrid).noneMatch(s -> s.isActive()),
                "The inventory's 2x2 grid and its result must be hidden");
        var menu = new WorkstationMenu(82, inventory, player.blockPosition(), InventoryCrafting.STATION); player.containerMenu = menu;
        player.setPos(player.getX() + 200, player.getY(), player.getZ());
        h.assertTrue(menu.stillValid(player), "The inventory's graph must stay open wherever its owner goes");
        for (String item : java.util.List.of("arksurvivalreturns:rock_pickaxe", "minecraft:wooden_spear",
                "arksurvivalreturns:stone_fire", "arksurvivalreturns:mattress")) {
            var craft = WorkstationCatalog.get(menu.station).crafts().stream()
                    .filter(c -> c.variant().item().equals(item)).findFirst().orElseThrow();
            h.assertTrue(craft.level() == 0, item + " must be available at level zero");
            inventory.clearContent();
            for (var cost : craft.variant().cost().entrySet())
                inventory.add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                        net.minecraft.resources.Identifier.parse(cost.getKey())), cost.getValue()));
            h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, item, 1,
                    "i:" + craft.category().id() + "/" + craft.entry().family(), 0, 82)), "Pocket craft failed for " + item);
        }
        var hatchet = WorkstationCatalog.get(InventoryCrafting.STATION).crafts().stream()
                .filter(c -> c.variant().item().equals("arksurvivalreturns:stone_hatchet")).findFirst().orElseThrow();
        inventory.clearContent();
        for (var cost : hatchet.variant().cost().entrySet())
            inventory.add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.parse(cost.getKey())), cost.getValue()));
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, hatchet.variant().item(), 1,
                "i:" + hatchet.category().id() + "/" + hatchet.entry().family(), 0, 82)), "The inventory must make the stone hatchet");
        h.assertTrue(inventory.countItem(PrimitiveContent.STONE_HATCHET.get()) == 1 && inventory.countItem(PrimitiveContent.ROCK.get()) == 0,
                "Hatchet output missing, or its rocks were not spent");
        sidePockets(h, player, hatchet);
    }
    /** The Ark inventory: eleven-column storage (side pockets beside the nine), pickups overflow into the pockets, crafts
     * from its own graph pay from them, they weigh, and they drop with the inventory on death. */
    private static void sidePockets(GameTestHelper h, net.minecraft.server.level.ServerPlayer player, WorkstationDefinition.Craft hatchet) {
        var inventory = player.getInventory();
        var pockets = dev.nez.arksurvivalreturns.feature.inventory.SidePockets.of(player);
        var ark = new dev.nez.arksurvivalreturns.feature.inventory.ArkInventoryMenu(83, inventory);
        player.containerMenu = ark;
        h.assertTrue(ark.slots.size() >= dev.nez.arksurvivalreturns.feature.inventory.ArkInventoryMenu.CURIOS,
                "The Ark inventory must hold armour, offhand, 36 inventory slots and 6 pockets");
        inventory.clearContent();
        for (int slot = 0; slot < 36; slot++) inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        double mass = dev.nez.arksurvivalreturns.feature.mass.MassCalculator.playerMass(player);
        h.assertTrue(inventory.add(new ItemStack(PrimitiveContent.ROCK.get(), 10))
                && pockets.stacks().stream().mapToInt(st -> st.is(PrimitiveContent.ROCK.get()) ? st.getCount() : 0).sum() == 10,
                "A pickup the full inventory cannot take must go into the side pockets");
        h.assertTrue(dev.nez.arksurvivalreturns.feature.mass.MassCalculator.playerMass(player) > mass, "Pocket contents must weigh");
        // The hatchet's rocks come from the pockets; its twigs and fiber from the inventory.
        inventory.clearContent();
        for (var cost : hatchet.variant().cost().entrySet())
            if (!cost.getKey().equals("arksurvivalreturns:rock")) inventory.add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.parse(cost.getKey())), cost.getValue()));
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(InventoryCrafting.STATION, hatchet.variant().item(), 1,
                "i:" + hatchet.category().id() + "/" + hatchet.entry().family(), 0, 83)), "The Ark inventory's graph must craft, paying from the pockets");
        h.assertTrue(inventory.countItem(PrimitiveContent.STONE_HATCHET.get()) == 1
                && pockets.stacks().stream().mapToInt(st -> st.is(PrimitiveContent.ROCK.get()) ? st.getCount() : 0).sum() == 10 - hatchet.variant().cost().get("arksurvivalreturns:rock"),
                "The craft took the wrong rocks from the pockets");
        inventory.dropAll();
        h.assertTrue(pockets.stacks().stream().allMatch(ItemStack::isEmpty), "The pockets must drop with the inventory on death");
        player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4)).forEach(ItemEntity::discard);
    }
    /** Two blocks tall: the graph is bound to the lower half, tack moved here, and the halves fall together. */
    private static void saddlery(GameTestHelper h, net.minecraft.server.level.ServerPlayer player, BlockPos rel, BlockPos pos) {
        var inventory = player.getInventory();
        var lower = StationContent.SADDLERY.get().defaultBlockState();
        var upper = lower.setValue(dev.nez.arksurvivalreturns.feature.camp.TallBlocks.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
        h.setBlock(rel, lower); h.setBlock(rel.above(), upper);
        h.assertBlockPresent(StationContent.SADDLERY.get(), rel);
        var menu = new WorkstationMenu(81, inventory, pos, "arksurvivalreturns:saddlery"); player.containerMenu = menu;
        var graph = WorkstationCatalog.get(menu.station);
        for (String item : java.util.List.of("minecraft:lead", "arksurvivalreturns:pack_harness", "arksurvivalreturns:reinforced_harness")) {
            h.assertTrue(graph.crafts().stream().anyMatch(c -> c.variant().item().equals(item)), "The Saddlery must make " + item);
        }
        // One saddle per species (tools/build_saddle_items.py), and a greater animal never asks for a lower level.
        var saddles = new java.util.EnumMap<Species, WorkstationDefinition.Craft>(Species.class);
        for (Species species : Species.values()) {
            String item = "arksurvivalreturns:" + species.id + "_saddle";
            var found = graph.crafts().stream().filter(c -> c.variant().item().equals(item)).toList();
            h.assertTrue(found.size() == 1, "The Saddlery must make one " + item + ", found " + found.size());
            saddles.put(species, found.getFirst());
        }
        for (Species lesser : Species.values()) for (Species greater : Species.values())
            h.assertTrue(lesser.health >= greater.health || saddles.get(lesser).level() <= saddles.get(greater).level(),
                    "The " + lesser.id + " saddle asks for a higher level than the " + greater.id + " saddle");
        for (String bench : java.util.List.of("armoury", "working_station", "saddlery")) {
            h.assertTrue(WorkstationCatalog.get("arksurvivalreturns:" + bench).crafts().stream().noneMatch(c ->
                    c.variant().item().equals("minecraft:saddle") || !bench.equals("saddlery")
                            && java.util.Set.of("minecraft:lead", "arksurvivalreturns:pack_harness").contains(c.variant().item())),
                    "Tack must have left the " + bench + ", and no bench makes the vanilla saddle");
        }
        var stitched = saddles.get(Species.PEGOMASTAX);
        inventory.clearContent();
        for (var cost : stitched.variant().cost().entrySet())
            inventory.add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.parse(cost.getKey())), cost.getValue()));
        h.assertTrue(WorkstationCrafting.craft(player, new WorkstationPayload.Craft(menu.station, stitched.variant().item(), 1,
                "i:" + stitched.category().id() + "/" + stitched.entry().family(), 0, 81)), "The Saddlery must stitch a saddle");
        h.assertTrue(inventory.countItem(ModContent.SADDLES.get(Species.PEGOMASTAX).get()) == 1 && inventory.countItem(Items.LEATHER) == 0,
                "Saddle output missing, or its hide was not spent");
        h.assertTrue(((SaddleryBlock) upper.getBlock()).menuPos(upper, pos.above()).equals(pos), "The upper half must open the lower half's graph");
        h.setBlock(rel.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, rel);
        h.setBlock(rel, StationContent.MEDICINE_BENCH.get().defaultBlockState());
    }
    private WorkstationGameTests() {}
}
