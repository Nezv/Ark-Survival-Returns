package dev.nez.arksurvivalreturns.feature.aquatic;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.UUID;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorAction;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorState;
import dev.nez.arksurvivalreturns.feature.behavior.DailySchedule;
import dev.nez.arksurvivalreturns.feature.behavior.HerdBoard;
import dev.nez.arksurvivalreturns.feature.behavior.Meal;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Personality;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Stamina;
import dev.nez.arksurvivalreturns.feature.behavior.Desync;
import dev.nez.arksurvivalreturns.feature.behavior.WildlifeController;
import dev.nez.arksurvivalreturns.feature.behavior.WildlifeMind;
import dev.nez.arksurvivalreturns.feature.behavior.WildlifeSenses;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import dev.nez.arksurvivalreturns.feature.land.LandWildlife;
import dev.nez.arksurvivalreturns.feature.recorder.Row;
import dev.nez.arksurvivalreturns.feature.recorder.SessionRecorder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Water adapter over the shared decision model.
 *
 * Perception, warnings, hunting, fleeing, satiation and the saved home are the same contract the
 * ground adapter uses. Only the movement and the destination rules differ: the body steers inside
 * the local water column and never leaves the water on its own. By distance tier: FULL runs all of
 * it, AMBIENT swims slow cruise legs with hover pauses and no senses, DORMANT hovers in place.
 */
public final class AquaticGoal extends WildlifeController {
    private static final double SWIM_SPEED = 0.26;
    private WildlifeMind mind;
    private BlockPos home, transientHome;
    private Vec3 lastKnown, destination;
    private LivingEntity focus, herdThreat;
    /** What struck this animal, for as long as the blow is on its mind; answered whatever its game mode. */
    private LivingEntity provoker;
    private UUID preyHerd;
    private int herdThreatTicks, alarmTicks, corneredTicks, failedPaths, damageStamp = -1;
    private long nextRoutine, nextAlarm;
    private int hoverTicks;
    private Stamina stamina;
    private final Meal meal = new Meal();
    private HerdBoard.Group group;

    public AquaticGoal(CreatureEntity mob) { super(mob); setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

    @Override public WildlifeMind mind() {
        if (mind == null) {
            long variation = mob.getUUID().getLeastSignificantBits();
            mind = new WildlifeMind(mob.species().predator, mob.species().timid(), true, Personality.of(variation));
            mind.feedFromBody();
            mind.restoreNeeds(0.4 + (variation & 255) / 1024.0, 0.15 + ((variation >>> 8) & 255) / 512.0,
                    0.05 + ((variation >>> 16) & 255) / 1024.0);
        }
        return mind;
    }
    @Override public BlockPos home() {
        if (transientHome != null) return transientHome;
        if (home == null) home = mob.blockPosition();
        return home;
    }
    @Override public boolean canUse() { return mob.isAlive() && mob.species().aquatic() && !mob.isTamed(); }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void tick() {
        // A rider owns the mount's velocity; the swimming routine must not overwrite it.
        if (mob.isRidden()) { mob.getNavigation().stop(); return; }
        if (!(mob.level() instanceof ServerLevel world)) return;
        switch (mob.behaviorTier()) {
            case FULL -> { if (Math.floorMod(mob.tickCount + mob.getId(), 10) == 0) think(); }
            case AMBIENT -> cruise(world);
            case DORMANT -> mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8));
        }
        keepSubmerged(world);
    }
    /** Tier 2: slow cruise legs inside the column with hover pauses; no senses, needs frozen. */
    private void cruise(ServerLevel world) {
        mob.setTarget(null);
        if (Math.floorMod(mob.tickCount + mob.getId(), 100) == 0) { mind().pass(100, mob.behavior()); stamina().tick(false, 100); }
        if (hoverTicks > 0) {
            hoverTicks--;
            mob.setDeltaMovement(mob.getDeltaMovement().scale(0.8));
            return;
        }
        if (destination == null || mob.position().distanceToSqr(destination) < 4 || mob.tickCount >= nextRoutine) {
            if (destination != null && mob.getRandom().nextInt(3) == 0) {
                destination = null;
                hoverTicks = 60 + mob.getRandom().nextInt(120);
                mob.setBehavior(BehaviorState.REST);
                mob.setAction(BehaviorAction.IDLE);
                return;
            }
            destination = null;
            roam(world);
            mob.setBehavior(BehaviorState.ROAM);
            mob.setAction(BehaviorAction.WALK);
            return;
        }
        swimTo(world, destination, 0.4);
    }
    @Override public void stop() { mob.setDeltaMovement(Vec3.ZERO); mob.setTarget(null); }
    @Override public void receiveAlarm(Vec3 position) { lastKnown = position; alarmTicks = 40; }
    @Override public void interruptSleep() { mind().interruptSleep(Config.SLEEP_CALM.get()); }
    @Override public void followPreyHerd(UUID herd) { preyHerd = herd; }
    @Override public UUID preyHerd() { return preyHerd; }
    @Override public void receiveHerdThreat(LivingEntity threat) {
        if (!WildlifeSenses.validTarget(threat) || mob.species().maxGroup < 2) return;
        herdThreat = threat; herdThreatTicks = 100; focus = threat; lastKnown = threat.position(); mind().defendHerd();
    }

    @Override public void think() {
        if (!(mob.level() instanceof ServerLevel world) || !mob.species().aquatic()) return;
        // Non-null only while the session recorder runs; it is told what this pass computes, never asked.
        var t = SessionRecorder.decision(mob);
        var brain = mind();
        boolean cycle = WildlifeSenses.hasNightCycle(mob);
        boolean night = cycle && WildlifeSenses.night(mob);
        corneredTicks = Math.max(0, corneredTicks - 10);
        mob.setNightActive(night && mob.species().predator);
        home();
        var hour = cycle ? DailySchedule.activity(world.getDefaultClockTime(), mob.getUUID().getLeastSignificantBits(), mob.species().predator,
                Config.NIGHT_START.get(), Config.NIGHT_END.get(), Config.NIGHT_TRANSITION.get(), Config.DAY_SLEEP.get()) : DailySchedule.Activity.ROAM;
        group = HerdBoard.of(mob, null, hour);
        stamina().tick((brain.state() == BehaviorState.HUNT || brain.state() == BehaviorState.FLEE) && mob.getDeltaMovement().lengthSqr() > 0.002, 10);
        meal.look(world, mob, brain);
        if (preyHerd != null) {
            var herd = world.getEntitiesOfClass(CreatureEntity.class, mob.getBoundingBox().inflate(96),
                    c -> c.isAlive() && c.packId().equals(preyHerd));
            if (!herd.isEmpty()) transientHome = herd.getFirst().blockPosition();
        }
        if ((herdThreatTicks -= 10) <= 0) herdThreat = null;
        boolean peaceful = world.getDifficulty() == Difficulty.PEACEFUL;
        var hurtBy = mob.getLastHurtByMob();
        boolean attacked = hurtBy != null && mob.getLastHurtByMobTimestamp() != damageStamp && WildlifeSenses.answerable(hurtBy);
        if (attacked) provoker = hurtBy;
        else if (provoker != null && (brain.provoked() == 0 || !WildlifeSenses.answerable(provoker))) provoker = null;
        var attacker = provoker;
        if (attacked) {
            damageStamp = mob.getLastHurtByMobTimestamp(); focus = attacker; lastKnown = attacker.position();
            if (mob.species().maxGroup > 1)
                for (var member : world.getEntitiesOfClass(CreatureEntity.class, mob.getBoundingBox().inflate(48),
                        c -> c != mob && c.isAlive() && !c.isTamed() && c.species() == mob.species() && c.packId().equals(mob.packId())))
                    member.wildlife().receiveAlarm(attacker.position());
        }
        double scan = Math.max(32, WildlifeSenses.sightRange(mob));
        var candidates = world.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(scan),
                c -> c != mob && (c == provoker || WildlifeSenses.validTarget(c) && !(peaceful && c instanceof Player))
                        && (c == attacker || c instanceof Player || c instanceof CreatureEntity
                            || (mob.species().predator && (c instanceof Animal || c instanceof WaterAnimal))))
                .stream().sorted(Comparator.comparingDouble(mob::distanceToSqr)).limit(24).toList();
        if (t != null) t.candidates(scan, candidates);
        WildlifeSenses.Detection detection = new WildlifeSenses.Detection(false, 0);
        LivingEntity sensed = null;
        double best = 0;
        for (var candidate : candidates) {
            // At a meal or on the way to one, other prey is none of its business.
            if (meal.target() != null && candidate != attacker && !(candidate instanceof Player) && prey(candidate)) continue;
            var check = WildlifeSenses.detect(mob, candidate, candidate == provoker);
            double score = check.strength() / (1 + mob.distanceTo(candidate) / 32.0) + (candidate == focus && check.strength() > 0 ? 0.15 : 0);
            if (t != null) t.scored(candidate, check, score);
            if (score > best) { best = score; sensed = candidate; detection = check; }
        }
        var quarry = group.quarry(world);
        if (quarry != null && meal.target() == null && prey(quarry) && quarry.isInWater() && mob.distanceTo(quarry) <= 48
                && (sensed == null || prey(sensed))) {
            sensed = quarry; detection = new WildlifeSenses.Detection(true, 1);
        }
        if (attacked) {
            sensed = attacker; detection = WildlifeSenses.detect(mob, attacker, true);
            if (t != null) t.forced("attacker");
        } else if (herdThreat != null && WildlifeSenses.validTarget(herdThreat)) {
            var threatSense = WildlifeSenses.detect(mob, herdThreat);
            if (threatSense.strength() > 0) {
                sensed = herdThreat; detection = threatSense;
                if (t != null) t.forced("herd_threat");
            }
        }
        if (sensed != null) {
            focus = sensed;
            lastKnown = detection.visible() ? sensed.position() : sensed.position().add(2, 0, -2);
        }
        if (focus != null && focus != provoker && !WildlifeSenses.validTarget(focus)) { focus = null; mob.setTarget(null); }
        double signal = Math.max(detection.strength(), alarmTicks > 0 ? 0.65 : 0);
        if (t != null) t.sensed(sensed, detection, alarmTicks > 0);
        alarmTicks = Math.max(0, alarmTicks - 10);
        boolean visible = sensed != null && detection.visible();
        boolean intruding = visible && sensed instanceof Player && WildlifeSenses.bodyDistance(mob, sensed) < Config.WAKE_DISTANCE.get();
        boolean danger = attacked || herdThreat != null || alarmTicks > 0
                || visible && sensed instanceof net.minecraft.world.entity.Mob enemy && enemy.getTarget() == mob;
        boolean far = Math.hypot(mob.getX() - home().getX(), mob.getZ() - home().getZ()) > LandWildlife.leash(mob.species());
        BehaviorState before = brain.state();
        brain.quench();
        var routine = new WildlifeMind.Routine(true, night, false, true, danger, false,
                corneredTicks > 0, Config.SLEEP_CALM.get(), Config.NIGHT_HUNGER.get(), false, hour,
                cycle ? DailySchedule.huntFactor(world.getDefaultClockTime(), Config.NIGHT_START.get(), Config.NIGHT_END.get()) : Double.NaN);
        boolean huntable = visible && prey(sensed) && meal.target() == null;
        // Nothing can be done to a player on a peaceful world: an animal one of them strikes swims off.
        var observation = new WildlifeMind.Observation(signal, visible, huntable, intruding, attacked,
                peaceful && sensed instanceof Player, far, false, false, night, mob.getHealth() / mob.getMaxHealth(), true,
                huntable ? Meal.worth(mob, sensed) : 0.5, meal.value(), stamina().value(), sensed instanceof Player,
                sensed == null ? Double.MAX_VALUE : WildlifeSenses.bodyDistance(mob, sensed));
        var state = brain.step(observation, 10, routine, group.plan, mob.getUUID());
        if (state == BehaviorState.HUNT && huntable) group.hunt(world, sensed);
        if (t != null) t.step(before, state, brain, observation, routine, false, false);
        if (!brain.remembers()) { lastKnown = null; focus = null; }
        mob.setBehavior(state);
        if (state != before) {
            destination = null; nextRoutine = 0;
            if (state == BehaviorState.THREATEN || state.combat() && !before.alarm()) mob.playCue(BehaviorAction.Cue.WARN);
            if (state.alarm()) {
                if (lastKnown != null && world.getGameTime() >= nextAlarm && visible) {
                    nextAlarm = world.getGameTime() + 100;
                    if (mob.species().maxGroup > 1)
                        for (var member : world.getEntitiesOfClass(CreatureEntity.class, mob.getBoundingBox().inflate(32),
                                c -> c != mob && c.isAlive() && !c.isTamed() && c.packId().equals(mob.packId())))
                            member.wildlife().receiveAlarm(lastKnown);
                }
            }
        }
        mob.setTarget(state.combat() && visible ? sensed : null);
        mob.setAction(switch (state) {
            case HUNT, DEFEND -> BehaviorAction.CHASE;
            case FLEE -> BehaviorAction.BOLT;
            case FEED -> BehaviorAction.FEED;
            case REST, ALERT, THREATEN -> BehaviorAction.IDLE;
            default -> BehaviorAction.WALK;
        });
        if (lastKnown != null && state.alarm()) mob.getLookControl().setLookAt(lastKnown.x, lastKnown.y + 1, lastKnown.z, 20, 20);
        // A combat state that reaches the switch below has no visible target and roams.
        if (t != null) t.branch(state.combat() ? "no_sight" : state.name().toLowerCase(java.util.Locale.ROOT));
        if (state.combat() && visible && sensed != null) {
            if (mob.isWithinMeleeAttackRange(sensed)) {
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6));
                // The strike schedules its damage on the clip's hit frame; onStrikeKill feeds the mind.
                mob.strike(sensed);
                if (t != null) t.branch("strike");
            } else {
                if (t != null) t.branch("chase");
                swimTo(world, sensed.position(), stamina().value() < 0.1 ? 0.65 : 1.0);
            }
        } else if (state == BehaviorState.FEED && meal.target() != null) {
            var body = meal.target();
            if (meal.atTable(mob)) {
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6));
                mob.getLookControl().setLookAt(body.getX(), body.getY(0.5), body.getZ(), 20, 20);
                meal.eat(mob, brain);
            } else {
                mob.setAction(BehaviorAction.WALK);
                swimTo(world, body.position(), 0.7);
            }
        } else switch (state) {
            case INVESTIGATE -> { if (lastKnown != null) swimTo(world, lastKnown, 0.7); }
            case FLEE -> {
                if (mob.tickCount >= nextRoutine) {
                    nextRoutine = mob.tickCount + 40 + Math.floorMod(mob.getId(), 10);
                    Vec3 away = lastKnown == null ? mob.position().subtract(Vec3.atBottomCenterOf(home())) : mob.position().subtract(lastKnown);
                    var point = mob.position().add(away.normalize().scale(16));
                    if (Water.column(world, BlockPos.containing(point)) == null) {
                        failedPaths++;
                        if (failedPaths >= 3) corneredTicks = 100;
                        point = Vec3.atCenterOf(home());
                    } else failedPaths = 0;
                    swimTo(world, point, stamina().value() < 0.1 ? 0.65 : 1.0);
                }
            }
            case RETURN_HOME -> swimTo(world, Vec3.atBottomCenterOf(home()).add(0, -1, 0), 0.8);
            case REST -> mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6));
            default -> roam(world);
        }
        meal.settle(mob, brain, state);
        if (t != null) t.commit();
    }
    private Stamina stamina() {
        if (stamina == null) stamina = new Stamina(mob.species().predator);
        return stamina;
    }
    /** A landed strike that killed the target satisfies the predator exactly like the old instant hit did. */
    @Override public void onStrikeKill() {
        if (Meal.justKilled(mob)) mind().killed(); else mind().ate();
        focus = null; mob.setTarget(null);
    }
    private boolean prey(LivingEntity other) {
        if (other == null || !mob.species().predator) return false;
        if (other instanceof Player) return true;
        if (other instanceof CreatureEntity creature)
            return !creature.species().predator && creature.species() != mob.species()
                    && creature.getBbWidth() <= mob.getBbWidth() * 1.3;
        return (other instanceof Animal || other instanceof WaterAnimal) && other.getBbWidth() <= mob.getBbWidth() * 1.3;
    }
    private void roam(ServerLevel world) {
        if (destination == null || mob.position().distanceToSqr(destination) < 4 || mob.tickCount >= nextRoutine) {
            nextRoutine = mob.tickCount + 100 + mob.getRandom().nextInt(100);
            double angle = mob.getRandom().nextDouble() * Math.PI * 2;
            double radius = 6 + mob.getRandom().nextDouble() * 10;
            var point = mob.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            // A loose resident still refuses to plan onto dry land.
            if (Water.column(world, BlockPos.containing(point)) == null) return;
            destination = point;
        }
        swimTo(world, destination, 0.5);
    }
    /** Steer toward a water point, keeping the body inside the local water column. */
    private void swimTo(ServerLevel world, Vec3 point, double speed) {
        var to = point.subtract(mob.position());
        if (to.length() < 1.2) { mob.setDeltaMovement(mob.getDeltaMovement().scale(0.7)); return; }
        var desired = to.normalize().scale(SWIM_SPEED * speed * Desync.speedFactor(mob.getUUID().getLeastSignificantBits()));
        var next = mob.getDeltaMovement().lerp(desired, 0.18);
        next = keepInsideColumn(world, next);
        mob.setDeltaMovement(next);
        if (next.horizontalDistanceSqr() > 0.0001) {
            float yaw = (float) (Math.atan2(next.z, next.x) * 180 / Math.PI) - 90;
            mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, 8));
            mob.yBodyRot = mob.getYRot(); mob.yHeadRot = mob.getYRot();
        }
        float pitch = (float) (-Math.atan2(next.y, Math.max(0.001, next.horizontalDistance())) * 180 / Math.PI);
        mob.setXRot(Mth.approachDegrees(mob.getXRot(), Mth.clamp(pitch, -60, 60), 6));
    }
    /** Never swim above the surface or through the floor of the local column. */
    private Vec3 keepInsideColumn(ServerLevel world, Vec3 velocity) {
        var column = Water.column(world, mob.blockPosition());
        if (column == null) return mob.isInWater() ? velocity : velocity.add(0, -0.05, 0);
        if (mob.getY() > column[0] - 1) return velocity.add(0, -0.05, 0);
        if (mob.getY() < column[1]) return velocity.add(0, 0.05, 0);
        return velocity;
    }
    /** Per-tick correction so a resident never drifts out of its column between decisions. */
    private void keepSubmerged(ServerLevel world) {
        if (!mob.isInWater()) {
            if (!mob.onGround()) mob.setDeltaMovement(mob.getDeltaMovement().add(0, -0.05, 0));
            return;
        }
        mob.setDeltaMovement(keepInsideColumn(world, mob.getDeltaMovement()));
    }
    @Override public void record(Row row) {
        SessionRecorder.mind(row, mind);
        if (home != null) row.block("home", home.getX(), home.getY(), home.getZ());
        if (transientHome != null) row.block("herd_home", transientHome.getX(), transientHome.getY(), transientHome.getZ());
        if (focus != null) row.put("focus", SessionRecorder.sid(focus));
        if (lastKnown != null) row.xyz("known", lastKnown.x, lastKnown.y, lastKnown.z);
        if (destination != null) row.xyz("dest", destination.x, destination.y, destination.z);
        if (herdThreat != null) row.put("herd_threat", SessionRecorder.sid(herdThreat));
        if (failedPaths > 0) row.put("fail", failedPaths);
        if (corneredTicks > 0) row.put("cornered_t", corneredTicks);
        if (alarmTicks > 0) row.put("alarm_t", alarmTicks);
        if (hoverTicks > 0) row.put("hover", hoverTicks);
        if (stamina != null) row.put("stamina", (float) stamina.value());
        if (group != null) row.put("herd", group.plan.activity());
        if (meal.target() != null) row.put("carcass", SessionRecorder.sid(meal.target())).flag("eating", meal.eating());
        if (nextRoutine > mob.tickCount) row.put("routine_in", (int) (nextRoutine - mob.tickCount));
    }
    @Override public void save(ValueOutput out) {
        // The permanent anchor is saved; the prey-herd anchor is transient by design.
        if (home == null) home = mob.blockPosition();
        var p = home;
        out.putInt("WildHomeX", p.getX()); out.putInt("WildHomeY", p.getY()); out.putInt("WildHomeZ", p.getZ());
        if (preyHerd != null) out.putString("WildPreyHerd", preyHerd.toString());
        out.putDouble("WildHunger", mind().hunger()); out.putDouble("WildThirst", mind().thirst()); out.putDouble("WildFatigue", mind().fatigue());
        out.putInt("WildSleepCalm", mind().calmTicksRemaining());
    }
    @Override public void load(ValueInput in) {
        home = new BlockPos(in.getIntOr("WildHomeX", mob.blockPosition().getX()), in.getIntOr("WildHomeY", mob.blockPosition().getY()), in.getIntOr("WildHomeZ", mob.blockPosition().getZ()));
        transientHome = null;
        mind = null; // Reset transient pursuit and reload state.
        mind().restoreNeeds(in.getDoubleOr("WildHunger", 0.55), in.getDoubleOr("WildThirst", 0.35), in.getDoubleOr("WildFatigue", 0.15));
        mind().restoreCalm(in.getIntOr("WildSleepCalm", 0));
        focus = null; lastKnown = null; destination = null;
        herdThreat = null; herdThreatTicks = 0;
        stamina = null; group = null; meal.clear();
        try { preyHerd = UUID.fromString(in.getStringOr("WildPreyHerd", "")); }
        catch (IllegalArgumentException ignored) { preyHerd = null; }
    }
}
