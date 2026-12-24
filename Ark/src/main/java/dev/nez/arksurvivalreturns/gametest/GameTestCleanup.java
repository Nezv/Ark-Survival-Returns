package dev.nez.arksurvivalreturns.gametest;

import net.minecraft.gametest.framework.*;

/** Restore shared state even when a delayed assertion fails or a test times out. */
final class GameTestCleanup {
    static void onFinish(GameTestHelper h, Runnable cleanup) {
        h.testInfo.addListener(new GameTestListener() {
            private boolean done;
            private void finish() { if (!done) { done = true; cleanup.run(); } }
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { finish(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { finish(); }
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {}
        });
    }
    /** An animal's mind in a line, for failure messages. */
    static String describe(dev.nez.arksurvivalreturns.feature.creature.CreatureEntity animal) {
        var mind = animal.wildlife().mind();
        var target = animal.getTarget();
        var body = dev.nez.arksurvivalreturns.feature.carcass.Carcasses.nearest((net.minecraft.server.level.ServerLevel) animal.level(), animal.position(), 48);
        return animal.behavior() + " " + mind.reason() + " hunger=" + Math.round(mind.hunger() * 100) / 100.0 + " provoked=" + mind.provoked()
                + " target=" + (target == null ? "none" : target.getType().toShortString() + "@" + Math.round(animal.distanceTo(target)))
                + " carcass=" + (body == null ? "none" : "@" + Math.round(animal.distanceTo(body))) + " health=" + Math.round(animal.getHealth()) + "/" + Math.round(animal.getMaxHealth());
    }

    /** Stuffs or empties the side pockets: what the inventory cannot take goes there first. */
    static void pockets(net.minecraft.world.entity.player.Player player, boolean full) {
        var pockets = dev.nez.arksurvivalreturns.feature.inventory.SidePockets.of(player);
        for (int i = 0; i < dev.nez.arksurvivalreturns.feature.inventory.SidePockets.SIZE; i++)
            if (full) pockets.stow(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            else if (!pockets.stacks().get(i).isEmpty()) pockets.take(i, pockets.stacks().get(i).getCount());
    }

    private GameTestCleanup() {}
}
