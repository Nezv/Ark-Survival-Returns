package dev.nez.arksurvivalreturns.gametest;

import dev.nez.arksurvivalreturns.feature.carcass.Carcasses;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.feature.spawn.WildlifeRegister;
import dev.nez.arksurvivalreturns.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A wild kill leaves a carcass (F45): food for hunters, leftovers for a player. */
final class CarcassGameTests {
    static void kill(GameTestHelper h) {
        var world = h.getLevel();
        var hunter = spawn(h, Species.VELOCIRAPTOR, 4);
        var victim = spawn(h, Species.PARASAUR, 10);
        // A natural spawn, so the wildlife register holds its life.
        victim.finalizeSpawn(world, world.getCurrentDifficultyAt(victim.blockPosition()), EntitySpawnReason.NATURAL, null);
        var register = WildlifeRegister.get(world);
        register.keep(world, victim);
        victim.hurtServer(world, world.damageSources().mobAttack(hunter), 1_000_000f);
        h.runAfterDelay(60, () -> {
            h.assertTrue(Carcasses.is(victim) && !victim.isAlive(), "A hunter's kill left no carcass");
            h.assertTrue(victim.deathTime == 0, "The carcass is tipping over");
            h.assertTrue(Carcasses.food(victim) == Species.PARASAUR.health, "A fresh carcass does not hold the base health in food");
            h.assertTrue(drops(h) == 0, "A carcass dropped its loot at death");
            h.assertTrue(Carcasses.nearest(world, victim.position(), 8) == victim, "The index misses the carcass");
            h.assertFalse(victim.isNaturalWildlife(), "A carcass still counts as wildlife");
            h.assertTrue(register.life(victim.getUUID()) == null, "The register still holds the dead animal");
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
            Carcasses.eat(victim, 5);
            victim.saveWithoutId(output);
            var restored = create(h, Species.PARASAUR);
            restored.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), output.buildResult()));
            h.assertTrue(restored.isCarcass() && restored.carcassFood() == victim.carcassFood(), "A reload lost the carcass or its food");
            h.assertFalse(restored.isAlive() || restored.isNaturalWildlife(), "A reload brought the dead animal back");
            victim.discard();
            h.assertTrue(register.ended().stream().filter(end -> end.id().equals(victim.getUUID())).count() == 1,
                    "The life did not end exactly once");
            hunter.discard();
            h.succeed();
        });
    }

    static void eating(GameTestHelper h) {
        var world = h.getLevel();
        var victim = carcass(h, Species.PARASAUR);
        double start = Carcasses.food(victim);
        h.assertTrue(Carcasses.eat(victim, 10) == 10 && Carcasses.food(victim) == start - 10, "Eating did not lower the food");
        h.assertTrue(Carcasses.eat(victim, 1_000_000) == start - 10, "More was eaten than was left");
        h.assertTrue(victim.isRemoved() && !Carcasses.is(victim), "An eaten carcass stayed");
        h.assertTrue(Carcasses.eat(victim, 1) == 0, "A carcass that is gone still fed");
        h.assertTrue(Carcasses.nearest(world, victim.position(), 8) == null, "The index kept an eaten carcass");
        h.succeed();
    }

    static void loot(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(h.absolutePos(new BlockPos(16, 3, 16))));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModContent.FLINT_KNIFE.get()));
        int whole = 0, half = 0;
        // The counts are rolled, so the two are compared over several bodies.
        for (int i = 0; i < 12; i++) {
            var full = carcass(h, Species.BRONTOSAURUS);
            full.interact(player, InteractionHand.MAIN_HAND, full.position());
            h.assertTrue(full.isRemoved(), "A claimed carcass stayed");
            whole += collect(h);
            var eaten = carcass(h, Species.BRONTOSAURUS);
            Carcasses.eat(eaten, Carcasses.food(eaten) / 2);
            player.attack(eaten);
            h.assertTrue(eaten.isRemoved(), "Hitting a carcass did not take it");
            half += collect(h);
        }
        h.assertTrue(whole > 0, "A carcass gave no loot");
        double ratio = half / (double) whole;
        h.assertTrue(ratio > 0.4 && ratio < 0.6, "A half-eaten carcass gave " + ratio + " of the loot");
        h.succeed();
    }

    static void playerKill(GameTestHelper h) {
        var world = h.getLevel();
        var victim = spawn(h, Species.PARASAUR, 10);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        victim.hurtServer(world, world.damageSources().playerAttack(player), 1_000_000f);
        h.assertFalse(victim.isCarcass(), "A player's kill left a carcass");
        h.assertTrue(drops(h) > 0, "A player's kill dropped nothing");
        h.runAfterDelay(40, () -> {
            h.assertTrue(victim.isRemoved(), "A player's kill did not vanish");
            h.succeed();
        });
    }

    private static CreatureEntity create(GameTestHelper h, Species species) {
        var creature = ModContent.CREATURES.get(species).get().create(h.getLevel(), EntitySpawnReason.COMMAND);
        creature.setNoAi(true);
        return creature;
    }

    private static CreatureEntity spawn(GameTestHelper h, Species species, int x) {
        var creature = create(h, species);
        creature.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 3, 8))));
        creature.initializeLevel(1);
        h.getLevel().addFreshEntity(creature);
        return creature;
    }

    private static CreatureEntity carcass(GameTestHelper h, Species species) {
        var world = h.getLevel();
        var hunter = spawn(h, Species.VELOCIRAPTOR, 4);
        var victim = spawn(h, species, 12);
        victim.hurtServer(world, world.damageSources().mobAttack(hunter), 1_000_000f);
        hunter.discard();
        h.assertTrue(Carcasses.is(victim), "A hunter's kill left no carcass");
        return victim;
    }

    private static java.util.List<ItemEntity> items(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(12, 3, 12))).inflate(16));
    }

    private static int drops(GameTestHelper h) {
        return items(h).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static int collect(GameTestHelper h) {
        int count = drops(h);
        items(h).forEach(ItemEntity::discard);
        return count;
    }

    private CarcassGameTests() {}
}
