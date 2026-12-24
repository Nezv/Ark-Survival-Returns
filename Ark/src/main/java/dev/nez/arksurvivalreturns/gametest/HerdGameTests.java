package dev.nez.arksurvivalreturns.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorState;
import dev.nez.arksurvivalreturns.feature.carcass.Carcasses;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Herds and hunts on flat grass, each animal on its own AI (P00). The clock of each is set by its environment. */
final class HerdGameTests {
    /** A hungry hunter awake in the afternoon goes after prey it can see. */
    static void huntByDay(GameTestHelper h) {
        ground(h);
        var hunter = spawn(h, Species.VELOCIRAPTOR, 52, 64);
        // Small enough for a lone raptor: it takes nothing much wider than itself.
        var prey = spawn(h, Species.LYSTROSAURUS, 64, 64);
        face(hunter, prey.position());
        hunter.wildlife().mind().restoreNeeds(0.75, 0.1, 0.1);
        var trail = trail(h, hunter);
        h.succeedWhen(() -> h.assertTrue(!prey.isAlive() || hunter.getTarget() == prey && hunter.behavior() == BehaviorState.HUNT,
                "The hungry hunter is not hunting: " + trail));
    }

    /** A thirsty herd ends up at the same water. */
    static void herdToWater(GameTestHelper h) {
        ground(h);
        for (int x = 72; x < 78; x++) for (int z = 60; z < 70; z++) {
            h.setBlock(x, 0, z, Blocks.STONE);
            h.setBlock(x, 1, z, Blocks.WATER);
        }
        var pack = UUID.randomUUID();
        var herd = new ArrayList<CreatureEntity>();
        for (int i = 0; i < 5; i++) {
            var member = spawn(h, Species.PARASAUR, 48 + i % 2 * 5, 56 + i * 4);
            member.joinPack(pack);
            member.wildlife().mind().restoreNeeds(0.2, 0.9, 0.1);
            herd.add(member);
        }
        Vec3 pond = Vec3.atCenterOf(h.absolutePos(new BlockPos(75, 2, 65)));
        h.succeedWhen(() -> {
            long there = herd.stream().filter(c -> c.position().distanceTo(pond) < 20).count();
            h.assertTrue(there == herd.size(), "Only " + there + " of the herd came to the water");
        });
    }

    /** A hungry hunter walks to a carcass, eats from it and is less hungry for it. */
    static void eatsCarcass(GameTestHelper h) {
        ground(h);
        var world = h.getLevel();
        var killer = spawn(h, Species.VELOCIRAPTOR, 66, 64);
        var victim = spawn(h, Species.PARASAUR, 60, 64);
        victim.hurtServer(world, world.damageSources().mobAttack(killer), 1_000_000f);
        killer.discard();
        h.assertTrue(Carcasses.is(victim), "A hunter's kill left no carcass");
        double food = Carcasses.food(victim);
        var hunter = spawn(h, Species.VELOCIRAPTOR, 50, 64);
        face(hunter, victim.position());
        hunter.wildlife().mind().restoreNeeds(0.7, 0.1, 0.1);
        var trail = trail(h, hunter);
        h.succeedWhen(() -> h.assertTrue(hunter.wildlife().mind().hunger() < 0.6 && Carcasses.food(victim) < food,
                "The hunter has not eaten: " + trail));
    }

    /** With no tree to lie under, a tired hunter lies down where it stands. */
    static void sleepsInTheOpen(GameTestHelper h) {
        ground(h);
        var hunter = spawn(h, Species.VELOCIRAPTOR, 64, 64);
        hunter.wildlife().mind().restoreNeeds(0.2, 0.1, 0.8);
        h.succeedWhen(() -> h.assertTrue(hunter.behavior() == BehaviorState.SLEEP, "Still up: " + hunter.behavior()));
    }

    /** Each change of state with the tick and the animal as it was then, for the failure message. */
    private static StringBuilder trail(GameTestHelper h, CreatureEntity animal) {
        var trail = new StringBuilder();
        var last = new BehaviorState[1];
        h.onEachTick(() -> {
            if (animal.behavior() == last[0] || trail.length() > 1500) return;
            last[0] = animal.behavior();
            trail.append(" [").append(animal.tickCount).append(' ').append(GameTestCleanup.describe(animal)).append(']');
        });
        return trail;
    }

    private static void ground(GameTestHelper h) {
        for (int x = 16; x < 112; x++) for (int z = 16; z < 112; z++) h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
    }

    private static CreatureEntity spawn(GameTestHelper h, Species species, int x, int z) {
        var creature = ModContent.CREATURES.get(species).get().create(h.getLevel(), EntitySpawnReason.COMMAND);
        creature.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))));
        creature.initializeLevel(1);
        creature.setPersistenceRequired();
        h.getLevel().addFreshEntity(creature);
        GameTestCleanup.onFinish(h, creature::discard);
        return creature;
    }

    private static void face(CreatureEntity creature, Vec3 point) {
        float yaw = (float) Math.toDegrees(Math.atan2(creature.getX() - point.x, point.z - creature.getZ()));
        creature.setYRot(yaw);
        creature.yBodyRot = yaw;
        creature.yHeadRot = yaw;
    }

    private HerdGameTests() {}
}
