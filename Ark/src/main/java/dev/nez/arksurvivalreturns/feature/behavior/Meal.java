package dev.nez.arksurvivalreturns.feature.behavior;

import dev.nez.arksurvivalreturns.feature.behavior.brain.BrainTuning;
import dev.nez.arksurvivalreturns.feature.carcass.Carcasses;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * One hunter's business with a carcass: which body it is after, and the meal at it. A meal lasts 30 to 60
 * seconds, hunger falls by exactly what {@link Carcasses#eat} returns (a full belly is the hunter's own base
 * health in meat), and pack mates eat from the same body. Also what a prey is worth, for the ground and water
 * adapters alike.
 */
public final class Meal {
    /** How far a hungry hunter finds a carcass. */
    public static final double REACH = 48;
    private static final int LEAST_TICKS = 600, SPREAD_TICKS = 600, REST_TICKS = 1200;

    private CreatureEntity target, ignored;
    private long ignoredUntil;
    private double bite;
    private boolean eating;

    public CreatureEntity target() { return target; }
    /** True from the first bite to the end of the meal. */
    public boolean eating() { return eating; }

    /** How much of a carcass the mind is told of: 0 without one, else its share of a fresh body. */
    public double value() {
        return target == null ? 0 : Math.clamp(Carcasses.food(target) / target.species().health, 0.1, 1);
    }

    /** Once a decision, before the mind: keeps the body being eaten, or finds one worth walking to. */
    public void look(ServerLevel world, CreatureEntity mob, WildlifeMind brain) {
        if (eating) {
            if (Carcasses.is(target) && brain.feeding() > 0) return;
            finish(brain);
        }
        target = null;
        if (!mob.species().predator || brain.hunger() <= BrainTuning.CARCASS_START) return;
        var found = Carcasses.nearest(world, mob.position(), REACH);
        if (found == null || found.species() == mob.species() || found == ignored && world.getGameTime() < ignoredUntil
                || found.isInWater() != mob.species().aquatic() && !mob.species().amphibious()) return;
        target = found;
    }

    public boolean atTable(CreatureEntity mob) {
        return target != null && WildlifeSenses.bodyDistance(mob, target) <= 1.5;
    }

    /** One decision's worth of eating. */
    public void eat(CreatureEntity mob, WildlifeMind brain) {
        double belly = mob.species().health;
        if (!eating) {
            int ticks = LEAST_TICKS + mob.getRandom().nextInt(SPREAD_TICKS + 1);
            eating = true;
            bite = brain.hunger() * belly * 10 / ticks;
            brain.dine(ticks);
        }
        brain.swallow(Carcasses.eat(target, bite) / belly);
    }

    /** After the mind: a meal that something urgent broke off is over, with no rest after it. */
    public void settle(CreatureEntity mob, WildlifeMind brain, BehaviorState state) {
        if (!eating) return;
        // Full detail lasts through the meal, however far the players are.
        mob.engage(40);
        if (state != BehaviorState.FEED) { eating = false; brain.leaveTable(brain.feeding() == 0 ? REST_TICKS : 0); }
    }

    private void finish(WildlifeMind brain) {
        eating = false;
        brain.leaveTable(REST_TICKS);
    }

    /** No way to the body: leave it alone for a minute. */
    public void outOfReach(CreatureEntity mob) {
        ignored = target;
        ignoredUntil = mob.level().getGameTime() + 1200;
        target = null;
        eating = false;
    }

    public void clear() { target = null; ignored = null; eating = false; }

    /** Whether the animal this hunter has just killed lies beside it as a carcass. */
    public static boolean justKilled(CreatureEntity hunter) {
        if (!(hunter.level() instanceof ServerLevel world)) return false;
        var body = Carcasses.nearest(world, hunter.position(), 8 + hunter.getBbWidth() * 2);
        return body != null && body.species() != hunter.species() && body.deathTime == 0;
    }

    /**
     * What a prey is worth to this hunter, 0 to 1: more for a big or hurt one and for one on its own, less for
     * one with its herd about it.
     */
    public static double worth(CreatureEntity hunter, LivingEntity prey) {
        if (prey instanceof Player) return 0.6;
        double worth = 0.3 + 0.4 * Math.clamp(prey.getMaxHealth() / hunter.getMaxHealth(), 0, 1)
                + 0.3 * (1 - Math.clamp(prey.getHealth() / prey.getMaxHealth(), 0, 1));
        if (prey instanceof CreatureEntity animal && hunter.level() instanceof ServerLevel world) {
            int mates = world.getEntitiesOfClass(CreatureEntity.class, animal.getBoundingBox().inflate(16),
                    c -> c != animal && c.isAlive() && c.packId().equals(animal.packId())).size();
            worth += mates == 0 ? 0.15 : -0.08 * Math.min(mates, 4);
        }
        return Math.clamp(worth, 0.06, 1);
    }
}
