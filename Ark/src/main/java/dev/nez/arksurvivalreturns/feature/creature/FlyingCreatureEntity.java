package dev.nez.arksurvivalreturns.feature.creature;

import java.util.UUID;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.*;
import com.geckolib.animation.object.PlayState;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorAction;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorState;
import dev.nez.arksurvivalreturns.feature.behavior.BehaviorTier;
import dev.nez.arksurvivalreturns.feature.behavior.ClipRole;
import dev.nez.arksurvivalreturns.feature.behavior.FlightPath;
import dev.nez.arksurvivalreturns.feature.behavior.WildlifeController;
import dev.nez.arksurvivalreturns.feature.flying.*;
import dev.nez.arksurvivalreturns.feature.mass.MassRules;
import dev.nez.arksurvivalreturns.feature.mass.MassService;
import dev.nez.arksurvivalreturns.feature.recorder.Row;
import dev.nez.arksurvivalreturns.feature.recorder.SessionRecorder;
import dev.nez.arksurvivalreturns.feature.spawn.SpawnRules;
import dev.nez.arksurvivalreturns.feature.taming.CreatureAnimationBridge;
import dev.nez.arksurvivalreturns.feature.taming.CreatureRideController;
import dev.nez.arksurvivalreturns.feature.taming.TorporService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Nest-anchored flight. No day schedule, needs, target acquisition or pack-follow goal: the bird flies smooth
 * laps around its nest ({@link FlightPath}: wide loops, figure eights over the nest, thermal circles), lands,
 * perches and looks around, then takes off again. Egg thieves, and intruders near an apex flyer, are circled
 * and swooped. Far from players the laps continue with sparse collision checks and a perched bird stays put.
 */
public final class FlyingCreatureEntity extends CreatureEntity {
    /** HOVER and GROUNDED are a tame's: holding in the air, and standing on the ground with gravity (BUG-02). */
    public enum Phase { ROAM, DEFENSE_CIRCLE, SWOOP, RETURN_HOME, LAND, PERCH, TAKEOFF, SOAR, HOVER, GROUNDED }
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(FlyingCreatureEntity.class, EntityDataSerializers.INT);
    private UUID thiefId;
    private BlockPos center, nest;
    private boolean nestLost;
    private Vec3 destination;
    /** Where the companion routine wants a tamed bird; null while it holds. */
    private Vec3 companionPoint;
    private long defenseUntil, nextSwoop, lastSeen;
    private int phaseTicks, nextPerch, nextDestination, nextAdoption, swoopTicks, blockedTicks;
    private double angle, orbitRadius, orbitHeight;
    private boolean orbitInitialized, struck;
    private FlightPath.Shape lap;
    private double lapTheta;
    private float perchYaw;
    private java.util.SplittableRandom flightRandom;

    public FlyingCreatureEntity(EntityType<? extends CreatureEntity> type, Level level, Species species) {
        super(type, level, species); setNoGravity(true);
        // Ground LookControl resets pitch every tick; flight steering owns the whole body orientation.
        lookControl = new net.minecraft.world.entity.ai.control.LookControl(this) { @Override public void tick() {} };
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(PHASE, 0); }
    public Phase flightPhase() { return Phase.values()[Math.clamp(entityData.get(PHASE), 0, Phase.values().length - 1)]; }
    public UUID eggThief() { return thiefId; }
    public BlockPos habitatCenter() { return center == null ? wildlife().home() : center; }
    public BlockPos nestPosition() { return nest; }
    /** Claims the local perch this bird owns. */
    public void assignNest(BlockPos perch) {
        nest = perch; destination = null; orbitInitialized = false; lap = null;
    }
    private void phase(Phase next) {
        if (flightPhase() == next) return;
        var before = flightPhase(); entityData.set(PHASE, next.ordinal()); phaseTicks = 0; destination = null;
        if (SessionRecorder.on()) SessionRecorder.changed(this, "phase", before, next);
        setBehavior(switch (next) {
            case DEFENSE_CIRCLE, SWOOP -> BehaviorState.DEFEND;
            case RETURN_HOME -> BehaviorState.RETURN_HOME;
            case PERCH -> BehaviorState.REST;
            default -> BehaviorState.ROAM;
        });
        setAction(next == Phase.PERCH ? BehaviorAction.REST : BehaviorAction.IDLE);
        if (next == Phase.TAKEOFF || before == Phase.PERCH && next == Phase.DEFENSE_CIRCLE) triggerAnim("transition", "takeoff");
        if (next == Phase.PERCH) {
            triggerAnim("transition", "land");
            playCreatureSound(CreatureSounds.Role.LAND, 0.8f);
        }
        if (next == Phase.TAKEOFF || before == Phase.PERCH && next == Phase.DEFENSE_CIRCLE)
            playCreatureSound(CreatureSounds.Role.TAKEOFF, 0.8f);
        if (next == Phase.SWOOP) stopTriggeredAnim("transition", null);
        if (before == Phase.SWOOP && next == Phase.DEFENSE_CIRCLE) triggerAnim("transition", "pullout");
    }
    public boolean validThief(Player player) {
        // A feeder inside the feeding truce is not a target, so the bird cannot instantly re-engage it.
        if (feedingTruce(player)) return false;
        // The owner is never a thief, even before the taming wake finishes.
        if (dev.nez.arksurvivalreturns.feature.taming.TamingService.ownedBy(this, player)) return false;
        return player != null && player.isAlive() && player.level() == level() && !player.isCreative() && !player.isSpectator()
                && level().getDifficulty() != Difficulty.PEACEFUL
                && dev.nez.arksurvivalreturns.feature.land.LandWildlife.distanceSqr(habitatCenter(), player.blockPosition()) <= (double)Config.FLIGHT_LEASH.get() * Config.FLIGHT_LEASH.get()
                && Math.abs(player.getY() - habitatCenter().getY()) < 64;
    }
    public void defendEgg(Player thief) {
        if (isTamed() || !validThief(thief)) return;
        engage(thief);
        playCreatureSound(CreatureSounds.Role.WARN, 0.8f);
    }
    /** Circle-and-swoop engagement shared by egg defense and territorial apex flyers. */
    private void engage(Player target) {
        thiefId = target.getUUID(); defenseUntil = level().getGameTime() + Config.EGG_DEFENSE_TICKS.get();
        lastSeen = level().getGameTime(); nextSwoop = level().getGameTime() + 20 + Math.floorMod(getId() * 17, 41);
        struck = false; phase(Phase.DEFENSE_CIRCLE); setTarget(target);
    }
    private void endDefense() { thiefId = null; setTarget(null); phase(Phase.RETURN_HOME); }
    /**
     * Apex flyers guard the airspace around their own roost. Peaceful, creative and spectator
     * players are excluded, the engagement ends at the habitat leash and nothing is pursued
     * outside the saved home area.
     */
    private void considerTerritorialDefense(ServerLevel world) {
        if (thiefId != null || !species().predator || !species().apex()) return;
        if (Math.floorMod(tickCount + getId(), 40) != 0) return;
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (var player : world.players()) {
            if (!validThief(player)) continue;
            double distance = dev.nez.arksurvivalreturns.feature.land.LandWildlife.distanceSqr(habitatCenter(), player.blockPosition());
            if (distance < best) { best = distance; nearest = player; }
        }
        if (nearest != null && seesPlayer(world, nearest)) engage(nearest);
    }
    private int roamRadius() { return species().flyerRoamRadius(); }
    @Override protected void customServerAiStep(ServerLevel world) {
        super.customServerAiStep(world);
        tickFlight(world);
    }
    /** Also exercised by headless tests with controlled world time. */
    public void tickFlight(ServerLevel world) {
        // An unconscious bird loses powered flight and falls under ordinary movement physics.
        if (TorporService.restricted(this)) {
            setNoGravity(false);
            destination = null;
            return;
        }
        // A rider drives the flight; the autonomous steering stands aside so it cannot fight the input.
        if (isRidden()) {
            setNoGravity(true);
            resetFallDistance();
            destination = null;
            if (flightPhase() == Phase.PERCH || flightPhase() == Phase.LAND || flightPhase() == Phase.GROUNDED) phase(Phase.TAKEOFF);
            return;
        }
        // A tamed bird obeys its companion order; no roaming, defense or egg aggression.
        if (isTamed()) {
            tickTamedFlight(world);
            return;
        }
        setNoGravity(true); resetFallDistance(); phaseTicks++;
        if (center == null) center = wildlife().home();
        if (!orbitInitialized) {
            angle = random.nextDouble() * Math.PI * 2;
            orbitRadius = 8 + random.nextDouble() * (roamRadius() - 10);
            orbitHeight = (species() == Species.ARGENTAVIS ? 12 : 8) + random.nextDouble() * 10;
            nextPerch = tickCount + 240 + random.nextInt(401); orbitInitialized = true;
        }
        if (tickCount >= nextAdoption) {
            nextAdoption = tickCount + 200 + Math.floorMod(getId(), 40);
            if (nest != null && !(world.getBlockState(nest).getBlock() instanceof NestBlock)) { nest = null; nestLost = true; if (thiefId != null) endDefense(); }
            // A natural flyer claims one local nest of its own; no colony record is kept. Building one is block
            // griefing, and only the bird's first nest holds an egg.
            if (nest == null && isNaturalWildlife() && EventHooks.canEntityGrief(world, this)) nest = Nests.placeNear(world, this, !nestLost);
        }
        if (behaviorTier() == BehaviorTier.FULL) considerTerritorialDefense(world);
        Player thief = thiefId != null && world.getEntity(thiefId) instanceof Player player ? player : null;
        if (thiefId != null && (!validThief(thief) || world.getGameTime() >= defenseUntil
                || dev.nez.arksurvivalreturns.feature.land.LandWildlife.distanceSqr(center, blockPosition()) > (double)Config.FLIGHT_LEASH.get() * Config.FLIGHT_LEASH.get())) endDefense();
        if (thiefId != null) {
            setTarget(thief);
            if (Math.floorMod(tickCount + getId(), 5) == 0) {
                if (seesPlayer(world, thief)) lastSeen = world.getGameTime();
                if (world.getGameTime() - lastSeen > 60) endDefense();
                else if (flightPhase() == Phase.DEFENSE_CIRCLE && world.getGameTime() >= nextSwoop && seesPlayer(world, thief)) {
                    var approach = new Vec3(thief.getX(), thief.getY(0.5), thief.getZ());
                    if (clearRoute(world, approach)) { phase(Phase.SWOOP); struck = false; swoopTicks = 0; destination = approach; }
                    else nextSwoop = world.getGameTime() + 20;
                } else if (flightPhase() == Phase.SWOOP && seesPlayer(world, thief)) destination = new Vec3(thief.getX(), thief.getY(0.5), thief.getZ());
            }
            if (flightPhase() == Phase.SWOOP) {
                swoopTicks++;
                if (doContact(world, thief) || struck || swoopTicks >= 100 || horizontalCollision || verticalCollision && !onGround()) recover(world);
            }
        } else setTarget(null); // External target assignments never grant attack authority.
        if (flightPhase() == Phase.PERCH) {
            boolean rested = phaseTicks > 100 + Math.floorMod(getId() * 31, 201) && behaviorTier() != BehaviorTier.DORMANT;
            if (!Config.PERCHING.get() || !safePerch(world) || isInWater() || hurtTime > 0 || rested) {
                phase(Phase.TAKEOFF); nextPerch = tickCount + 400 + random.nextInt(401);
            } else {
                setDeltaMovement(Vec3.ZERO); setXRot(Mth.approachDegrees(getXRot(), 0, 5));
                // A perched bird looks around now and then instead of freezing on its nest.
                if (Math.floorMod(tickCount + getId(), 50) == 0 && random.nextInt(3) == 0)
                    perchYaw = getYRot() + (random.nextBoolean() ? 1 : -1) * (30 + random.nextInt(60));
                if (perchYaw != 0) {
                    setYRot(Mth.approachDegrees(getYRot(), perchYaw, 3));
                    yBodyRot = getYRot(); yHeadRot = getYRot();
                    if (Math.abs(Mth.wrapDegrees(perchYaw - getYRot())) < 1) perchYaw = 0;
                }
                return;
            }
        }
        if (flightPhase() == Phase.LAND) {
            if (isInWater() || isInLava() || !safePerch(world) || phaseTicks > 200) { phase(Phase.TAKEOFF); nextPerch = tickCount + 400; }
            else {
                destination = Vec3.atBottomCenterOf(nest);
                if (position().distanceToSqr(destination) < 0.0064) { setPos(destination); setOnGround(true); setDeltaMovement(Vec3.ZERO); phase(Phase.PERCH); return; }
            }
        }
        if (flightPhase() == Phase.TAKEOFF) {
            destination = position().add(0, 4, 0);
            if (phaseTicks > (species() == Species.ARGENTAVIS ? 28 : 48)) { lap = null; phase(Phase.ROAM); }
        }
        boolean cruising = flightPhase() == Phase.ROAM || flightPhase() == Phase.SOAR;
        // Fallen into water or lava mid-lap: flap straight up (a full take-off), never a slow thermal climb.
        if (cruising && (isInWater() || isInLava())) { lap = null; phase(Phase.TAKEOFF); cruising = false; }
        if (cruising && dev.nez.arksurvivalreturns.feature.land.LandWildlife.distanceSqr(center, blockPosition()) > (double)roamRadius() * roamRadius()) phase(Phase.RETURN_HOME);
        if (flightPhase() == Phase.RETURN_HOME) {
            destination = Vec3.atBottomCenterOf(center).add(0, orbitHeight, 0);
            if (dev.nez.arksurvivalreturns.feature.land.LandWildlife.distanceSqr(center, blockPosition()) < 100) { lap = null; phase(Phase.ROAM); }
        }
        if ((flightPhase() == Phase.ROAM || flightPhase() == Phase.SOAR) && tickCount >= nextPerch && Config.PERCHING.get() && nest != null) {
            nextPerch = tickCount + 200;
            beginPerching(world);
        }
        if (flightPhase() == Phase.ROAM || flightPhase() == Phase.SOAR) followLap();
        if (flightPhase() == Phase.DEFENSE_CIRCLE) {
            if (destination == null || tickCount >= nextDestination || position().distanceToSqr(destination) < 9) {
                nextDestination = tickCount + 40 + random.nextInt(21);
                double direction = (getUUID().getLeastSignificantBits() & 1) == 0 ? 1 : -1;
                angle += direction * (0.35 + random.nextDouble() * 0.3);
                double r = Math.min(orbitRadius + Math.sin(tickCount / 180.0) * 3, roamRadius() - 3);
                destination = Vec3.atBottomCenterOf(center).add(Math.cos(angle)*r, orbitHeight + Math.sin(angle*2)*2, Math.sin(angle)*r);
            }
        }
        steer(world);
    }
    /**
     * A tame's flight (BUG-02): it cruises while the companion routine sends it somewhere, takes off first when it
     * stood on the ground, and while it holds it settles onto the ground below it, or hovers when there is none
     * within reach. Ground under it means gravity and the ground pose; nothing of the wild laps or nest is used.
     */
    private void tickTamedFlight(ServerLevel world) {
        thiefId = null;
        phaseTicks++;
        resetFallDistance();
        boolean travelling = companionPoint != null && position().distanceToSqr(companionPoint) > 1;
        var phase = flightPhase();
        if (travelling) {
            setNoGravity(true);
            if (phase == Phase.GROUNDED || phase == Phase.PERCH || phase == Phase.LAND) phase(Phase.TAKEOFF);
            else if (phase == Phase.TAKEOFF && phaseTicks > 20) phase(Phase.ROAM);
            else if (phase != Phase.TAKEOFF && phase != Phase.ROAM) phase(Phase.ROAM);
            destination = flightPhase() == Phase.TAKEOFF ? position().add(0, 3, 0) : companionPoint;
            steer(world);
            return;
        }
        destination = null;
        double drop = onGround() && !isInWater() ? 0 : groundBelow(world, TAME_LANDING_REACH);
        // On the ground, or the last stretch above it: gravity and the ground pose (a short fall costs nothing).
        if (drop >= 0 && drop <= (phase == Phase.GROUNDED ? 3 : 1.5)) {
            setNoGravity(false);
            if (phase != Phase.GROUNDED) phase(Phase.GROUNDED);
            if (onGround()) setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
            return;
        }
        if (drop >= 0) {
            // Ground within reach: glide down onto it.
            if (phase != Phase.LAND) phase(Phase.LAND);
            setNoGravity(true);
            destination = position().add(0, -Math.min(drop + 0.5, 2.0), 0);
            steer(world);
        } else {
            if (phase != Phase.HOVER) phase(Phase.HOVER);
            setNoGravity(true);
            setDeltaMovement(getDeltaMovement().scale(0.8));
        }
    }

    private static final int TAME_LANDING_REACH = 12;

    /** Blocks of clear air under the feet down to solid ground, or -1 when water or nothing lies within reach. */
    private double groundBelow(ServerLevel world, int reach) {
        var feet = BlockPos.containing(getX(), getY() - 0.01, getZ());
        for (int i = 0; i <= reach; i++) {
            var at = feet.below(i);
            if (!world.isLoaded(at)) return -1;
            var state = world.getBlockState(at);
            if (!state.getFluidState().isEmpty()) return -1;
            if (!state.getCollisionShape(world, at).isEmpty()) return Math.max(0, getY() - (at.getY() + state.getCollisionShape(world, at).max(net.minecraft.core.Direction.Axis.Y)));
        }
        return -1;
    }

    /** Taming hands the bird over clean: no thief, nest, lap or wild phase is kept. */
    @Override public void onTamed(UUID owner) {
        super.onTamed(owner);
        thiefId = null; nest = null; nestLost = false; lap = null; destination = null; companionPoint = null;
        orbitInitialized = false;
        setTarget(null);
        phase(Phase.ROAM);
    }

    /**
     * Follows a point that slides along the current lap. The point only advances while the bird keeps up,
     * and the bird aims a few blocks ahead of it, so turns bank smoothly and climbs are gradual.
     */
    private void followLap() {
        if (flightRandom == null) flightRandom = new java.util.SplittableRandom(getUUID().getMostSignificantBits() ^ tickCount);
        if (lap == null) startLap();
        Vec3 point = lapPoint(lapTheta);
        if (position().distanceToSqr(point) < 49) {
            lapTheta += FlightPath.step(lap, lapTheta, cruiseSpeed() * 1.1);
            if (lapTheta >= Math.PI * 2) startLap();
        }
        destination = lapPoint(lapTheta + FlightPath.step(lap, lapTheta, 5));
    }
    private void startLap() {
        lap = FlightPath.pick(flightRandom, roamRadius(), orbitHeight, species() != Species.ARCHAEOPTERYX);
        // Start from the point of the new lap nearest the bird, so a new shape never yanks it across the sky.
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 48; i++) {
            double theta = Math.PI * 2 * i / 48;
            double d = position().distanceToSqr(lapPoint(theta));
            if (d < best) { best = d; lapTheta = theta; }
        }
        if (flightPhase() == Phase.ROAM || flightPhase() == Phase.SOAR)
            phase(lap.kind() == FlightPath.Kind.THERMAL ? Phase.SOAR : Phase.ROAM);
    }
    private Vec3 lapPoint(double theta) {
        double[] offset = FlightPath.offset(lap, theta);
        return Vec3.atBottomCenterOf(center).add(offset[0], offset[1], offset[2]);
    }
    /** Blocks per tick on a lap: thermals are slow circles, cruising laps a steady glide. */
    private double cruiseSpeed() { return flightPhase() == Phase.SOAR ? 0.2 : 0.27; }
    private boolean seesPlayer(ServerLevel world, Player player) {
        return player != null && SpawnRules.loaded(world, new AABB(position(), player.position()).inflate(1)) && hasLineOfSight(player);
    }
    /** Starts the swoop bite; the flyer's own {@code doHurtTarget} revalidates and flags the hit when it lands. */
    private boolean doContact(ServerLevel world, Player thief) {
        if (thief != null && !struck && isWithinMeleeAttackRange(thief) && seesPlayer(world, thief)) strike(thief);
        if (isStriking()) {
            // Brake at contact for the animated bite. Continuing the dive can overshoot a stationary
            // thief before the hit frame; a thief who moves away can still dodge the pending strike.
            destination = position();
            setDeltaMovement(Vec3.ZERO);
        }
        return false;
    }
    @Override public boolean doHurtTarget(ServerLevel world, Entity target) {
        if (!(target instanceof Player p) || thiefId == null || !thiefId.equals(p.getUUID()) || !validThief(p)
                || world.getGameTime() >= defenseUntil || flightPhase() != Phase.SWOOP || struck
                || !isWithinMeleeAttackRange(p) || !seesPlayer(world, p)) return false;
        struck = true; return super.doHurtTarget(world, target);
    }
    private void recover(ServerLevel world) { phase(Phase.DEFENSE_CIRCLE); nextSwoop = world.getGameTime() + 80 + random.nextInt(81); }
    @Override public void record(Row row) {
        super.record(row);
        row.put("phase", flightPhase()).put("phase_t", phaseTicks);
        if (thiefId != null) row.put("thief", thiefId.toString()).put("defend_left", defenseUntil - level().getGameTime());
        // The ground routine's own destination and home keep their names; a bird's are fly_to and roost.
        if (destination != null) row.xyz("fly_to", destination.x, destination.y, destination.z);
        if (nest != null) row.block("nest", nest.getX(), nest.getY(), nest.getZ());
        if (center != null) row.block("roost", center.getX(), center.getY(), center.getZ());
        if (blockedTicks > 0) row.put("blocked", blockedTicks);
        if (lap != null) row.put("lap", lap.kind());
    }
    public boolean beginPerching(ServerLevel world) {
        if (thiefId != null || isInWater() || isInLava() || !Config.PERCHING.get() || !safePerch(world) || !clearRoute(world, Vec3.atBottomCenterOf(nest))) return false;
        phase(Phase.LAND); return true;
    }
    public boolean safePerch(ServerLevel world) {
        if (nest == null || !SpawnRules.loaded(world, new AABB(nest).inflate(getBbWidth() + 1))) return false;
        var state = world.getBlockState(nest);
        if (!(state.getBlock() instanceof NestBlock) || !state.canSurvive(world, nest)) return false;
        var box = SpawnRules.bounds(species(), nest);
        return world.noCollision(this, box, true) && world.getEntitiesOfClass(FlyingCreatureEntity.class, box.inflate(0.5), b -> b != this && b.isAlive()).isEmpty();
    }
    private boolean clearRoute(ServerLevel world, Vec3 point) {
        Vec3 delta = point.subtract(position());
        var sweep = getBoundingBox().expandTowards(delta).deflate(0.01);
        if (!SpawnRules.loaded(world, sweep.inflate(1)) || !world.getWorldBorder().isWithinBounds(sweep)
                || sweep.minY <= world.getMinY() || sweep.maxY >= world.getMaxY()) return false;
        // Keep collision recovery inside the counted vertical extent, allowing displaced birds back down.
        if (point.y > habitatCenter().getY()+56 && point.y >= getY()) return false;
        int steps = Math.max(1, (int)Math.ceil(delta.length()/2));
        if (steps > 64) return false;
        Vec3 step = delta.scale(1.0/steps);
        for (int i=0;i<steps;i++) {
            var segment = getBoundingBox().move(step.scale(i)).expandTowards(step).deflate(0.01);
            // Avoid entering fluids, but let a bird already knocked into water rise out.
            if (!world.noBlockCollision(this, segment, !isInWater() && !isInLava())) return false;
        }
        return true;
    }
    private void steer(ServerLevel world) {
        if (isInWater() || isInLava()) destination = position().add(0, 4, 0);
        if (destination == null) { setDeltaMovement(getDeltaMovement().scale(0.8)); return; }
        Vec3 to = destination.subtract(position());
        double speed = flightPhase() == Phase.SWOOP ? 0.48 : flightPhase() == Phase.LAND ? Math.min(0.18, to.length()*0.2)
                : flightPhase() == Phase.SOAR ? 0.2 : 0.27;
        if (MassService.overloaded(this)) speed *= MassRules.speedFactor(MassService.creatureLoad(this).ratio());
        Vec3 desired = to.normalize().scale(speed);
        Vec3 velocity = getDeltaMovement().lerp(desired, 0.18);
        var ahead = position().add(velocity.scale(4));
        // Far birds check their route less often; a missed check only means a bump, never a pass through blocks.
        var tier = behaviorTier();
        boolean check = tier == BehaviorTier.FULL || Math.floorMod(tickCount + getId(), tier == BehaviorTier.AMBIENT ? 3 : 10) == 0;
        if (check && !clearRoute(world, ahead)) {
            blockedTicks++;
            if (flightPhase() == Phase.SWOOP) recover(world);
            // A blocked dive or orbit may climb/turn locally. Never plan through unloaded chunks.
            Vec3 up = position().add(0, 2, 0);
            if (clearRoute(world, up)) velocity = new Vec3(0, 0.16, 0);
            else {
                Vec3 side = position().add(-Math.sin(angle)*2, 0, Math.cos(angle)*2);
                velocity = clearRoute(world, side) ? side.subtract(position()).normalize().scale(0.14) : Vec3.ZERO;
            }
            if (blockedTicks >= 40) {
                angle += Math.PI/2; destination = null; blockedTicks = 0; lap = null;
                if (flightPhase() == Phase.LAND) phase(Phase.ROAM);
            }
        } else if (check) blockedTicks = 0;
        setDeltaMovement(velocity);
        if (velocity.horizontalDistanceSqr() > 0.0001) {
            float yaw = (float)(Math.atan2(velocity.z, velocity.x)*180/Math.PI) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, flightPhase() == Phase.SWOOP ? 10 : 5));
            yBodyRot = getYRot(); yHeadRot = getYRot();
        }
        float pitch = (float)(-Math.atan2(velocity.y, Math.max(0.001, velocity.horizontalDistance()))*180/Math.PI);
        setXRot(Mth.approachDegrees(getXRot(), Math.clamp(pitch, -45, 55), 4));
    }
    /** Companion steering: a tamed bird flies to the point while its flight phase owns the pose. */
    @Override protected void steerCompanion(Vec3 point, double speed) { companionPoint = point; destination = point; }
    @Override protected void stopCompanion() {
        companionPoint = null;
        if (flightPhase() != Phase.LAND) destination = null;
        if (flightPhase() != Phase.GROUNDED) setDeltaMovement(getDeltaMovement().scale(0.8));
    }
    /**
     * The swoop gate is checked when the strike starts ({@code doContact}); the wind-up can outlast the
     * dive, so the impact only needs the resolved target to still be in reach and sight. A wild bird
     * damages only the player it is defending against; a tamed one uses the shared melee rule.
     */
    @Override protected boolean applyStrikeDamage(ServerLevel world, Entity target) {
        if (!isTamed() && !(target instanceof Player)) return false;
        boolean hit = super.doHurtTarget(world, target);
        if (hit && !isTamed()) struck = true;
        return hit;
    }
    @Override public void travel(Vec3 input) {
        if (isRidden()) {
            // The air push settles on the ridden pace (BUG-03); water and lava keep vanilla's slow push.
            travelFlying(overloadAdjusted(input), 0.02f, 0.02f, CreatureRideController.riddenSpeed(this, rideProfile()));
            return;
        }
        if (TorporService.restricted(this)) {
            // Unconscious, the bird glides down on its wings and lands unhurt, where it can be fed (BUG-17).
            setNoGravity(false);
            super.travel(input);
            var v = getDeltaMovement();
            if (v.y < -0.25) setDeltaMovement(v.x * 0.9, -0.25, v.z * 0.9);
            resetFallDistance();
            return;
        }
        // A tame standing on the ground walks and falls like any body on its feet.
        if (isTamed() && flightPhase() == Phase.GROUNDED) {
            super.travel(input);
            resetFallDistance();
            return;
        }
        travelFlying(Vec3.ZERO, 0);
        resetFallDistance();
    }
    /**
     * Overload flight rules: an overloaded bird refuses to take off, and one already airborne descends
     * under control. Both keep powered flight, so overload never becomes a no-gravity freefall.
     */
    private Vec3 overloadAdjusted(Vec3 input) {
        if (!MassService.overloaded(this)) return input;
        if (onGround()) {
            if (input.y > 0) MassService.warn(this, "hud.arksurvivalreturns.overload.takeoff");
            return new Vec3(input.x, Math.min(input.y, 0.0), input.z);
        }
        MassService.warn(this, "hud.arksurvivalreturns.overload.descent");
        return new Vec3(input.x, Math.min(input.y, -0.35), input.z);
    }

    @Override public boolean hurtServer(ServerLevel world, net.minecraft.world.damagesource.DamageSource source, float damage) {
        boolean hit = super.hurtServer(world, source, damage);
        if (hit && isAlive() && thiefId == null) { phase(Phase.TAKEOFF); nextPerch = tickCount + 400; }
        return hit;
    }
    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        BlockPos home = habitatCenter(); out.putLong("FlightHome", home.asLong());
        if (nest != null) out.putLong("FlightNest", nest.asLong());
        out.putBoolean("FlightNestLost", nestLost);
    }
    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        center = BlockPos.of(in.getLongOr("FlightHome", wildlife().home().asLong()));
        long perch = in.getLongOr("FlightNest", Long.MIN_VALUE);
        nest = perch == Long.MIN_VALUE ? null : BlockPos.of(perch);
        nestLost = in.getBooleanOr("FlightNestLost", false);
        thiefId = null; setTarget(null); entityData.set(PHASE, Phase.ROAM.ordinal()); setBehavior(BehaviorState.ROAM); setNoGravity(true);
        orbitInitialized = false; destination = null; lap = null;
    }
    public String flightPrefix() { return species() == Species.ARGENTAVIS ? "Argentavis-" : "Ptero-"; }
    private Species.FlyerProfile flightProfile() { return species().flyerProfile(); }
    /** Clip used while airborne and travelling. */
    private String flyMoveClip() { var p = flightProfile(); return p == null ? flightPrefix() + "Fly-Fwd" : p.flyMove(); }
    /** Clip used while hovering, landing or taking off. */
    private String hoverClip() { var p = flightProfile(); return p == null ? flightPrefix() + "Fly-Hover" : p.hover(); }
    private String landClip() { var p = flightProfile(); return p == null ? flightPrefix() + "Land" : p.land(); }
    private String takeOffClip() { var p = flightProfile(); return p == null ? flightPrefix() + "Take-Off" : p.takeOff(); }
    private String swoopLoopClip() {
        var p = flightProfile();
        String clip = p == null ? (species() == Species.PTERANODON ? flightPrefix() + "Fly-Attack-Swoop-Loop" : null) : p.swoopLoop();
        return clip == null ? flyMoveClip() : clip;
    }
    private String swoopOutClip() {
        var p = flightProfile();
        String clip = p == null ? flightPrefix() + "Fly-Attack-Swoop-Out" : p.swoopOut();
        return clip == null ? species().attack : clip;
    }
    private String attackClip() {
        var p = flightProfile();
        return p == null ? flightPrefix() + (species() == Species.ARGENTAVIS ? "Fly-Attack-Claw" : "Fly-Attack-Bite") : p.attack();
    }
    private String perchClip() {
        var p = flightProfile();
        return p == null || p.perchIdle() == null ? species().idle : p.perchIdle();
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar) {
        registrar.add(new AnimationController<FlyingCreatureEntity>("movement", 5, state -> {
            if (isCarcass()) {
                state.setControllerSpeed(1f);
                return state.setAndContinue(RawAnimation.begin().thenLoop(carcassClip()));
            }
            String sedation = CreatureAnimationBridge.sedationClip(this, 0f);
            if (sedation != null) {
                state.setControllerSpeed(1f);
                return state.setAndContinue(CreatureAnimationBridge.isOneShot(this, sedation)
                        ? oneShot(sedation)
                        : RawAnimation.begin().thenLoop(sedation));
            }
            if (isRidden()) return state.setAndContinue(RawAnimation.begin()
                    .thenLoop(isLocomoting() ? flyMoveClip() : hoverClip()));
            String clip = flightPhase() == Phase.PERCH || flightPhase() == Phase.GROUNDED ? perchClip()
                    : flightPhase() == Phase.SWOOP ? swoopLoopClip()
                    : flightPhase() == Phase.LAND || flightPhase() == Phase.TAKEOFF || flightPhase() == Phase.HOVER ? hoverClip() : airborneClip();
            state.setControllerSpeed(individualRate());
            return state.setAndContinue(RawAnimation.begin().thenLoop(clip));
        }));
        registrar.add(new AnimationController<FlyingCreatureEntity>("transition", 4, state -> PlayState.STOP)
                .triggerableAnim("takeoff", oneShot(takeOffClip()))
                .triggerableAnim("land", oneShot(landClip()))
                .triggerableAnim("pullout", oneShot(swoopOutClip())));
        var reaction = new AnimationController<FlyingCreatureEntity>("reaction", 4, state -> PlayState.STOP)
                .triggerableAnim("warn", oneShot(species().warningClip()));
        if (clips().has(ClipRole.HURT)) reaction.triggerableAnim("hurt", oneShot(clips().name(ClipRole.HURT)));
        registrar.add(reaction);
        registrar.add(new AnimationController<FlyingCreatureEntity>("attack", 2, state -> PlayState.STOP)
                .triggerableAnim("strike", oneShot(attackClip())));
    }
    /**
     * Airborne clip from the motion: bank left or right in hard turns, flap while climbing, glide while
     * descending, cruise otherwise.
     */
    private String airborneClip() {
        var book = clips();
        float turn = bodyTurn();
        if (Math.abs(turn) > 2.2f) {
            boolean mirror = level().isClientSide() && dev.nez.arksurvivalreturns.NighttimeClientConfig.MIRROR_TURN_CLIPS.get();
            String bank = book.name(turn > 0 != mirror ? ClipRole.FLY_RIGHT : ClipRole.FLY_LEFT);
            if (bank != null) return bank;
        }
        double climb = getDeltaMovement().y;
        if (climb > 0.06 && book.has(ClipRole.FLAP)) return book.name(ClipRole.FLAP);
        if (climb < -0.08 && book.has(ClipRole.GLIDE)) return book.name(ClipRole.GLIDE);
        return flyMoveClip();
    }
    public static double altitudeWeight(Species species, int y, int seaLevel) {
        if (species == Species.PTERANODON) return 1;
        if (species == Species.ARGENTAVIS) {
            int relative = y - seaLevel;
            return relative < 16 ? 0.08 : relative <= 80 ? 1 : relative <= 112 ? 0.4 : 0.1;
        }
        var profile = species.flyerProfile();
        if (profile == null || profile.nestFloorY() <= 0) return 1;
        // High-ground nesters are weighted toward their own altitude band, not the surface.
        return y - seaLevel < profile.nestFloorY() - seaLevel - 24 ? 0.15 : 1;
    }
}
