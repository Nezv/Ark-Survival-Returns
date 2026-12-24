package dev.nez.arksurvivalreturns.feature.behavior;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import dev.nez.arksurvivalreturns.ArkSurvivalReturns;
import dev.nez.arksurvivalreturns.feature.behavior.brain.HerdMind;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The server's board of herds and packs: one {@link HerdMind} plan per pack id, refreshed every two seconds by
 * whichever member asks, and what the members share (where to graze, where the water is, whom to hunt). A pack
 * nobody has asked about for ten seconds is dropped. Nothing here is saved.
 */
@EventBusSubscriber(modid = ArkSurvivalReturns.MOD_ID)
public final class HerdBoard {
    private static final int REFRESH_TICKS = 40, FORGET_TICKS = 200, WATER_TICKS = 2400, QUARRY_TICKS = 600;
    private static final Map<ServerLevel, Map<UUID, Group>> BOARDS = new WeakHashMap<>();
    private static final Map<ServerLevel, Long> SWEPT = new WeakHashMap<>();

    public static final class Group {
        private final HerdMind mind;
        private long planned = Long.MIN_VALUE, asked, waterAt, quarryUntil;
        private BlockPos water;
        private LivingEntity quarry;
        public HerdMind.Plan plan;
        public CreatureEntity leader;
        /** The grass the herd is walking to, chosen by its leader; null when it is not grazing. */
        public BlockPos ground;
        public long groundSince;

        private Group(boolean hunters) { mind = new HerdMind(hunters); }

        public BlockPos water(ServerLevel world) {
            return water != null && world.getGameTime() - waterAt < WATER_TICKS ? water : null;
        }

        public void water(ServerLevel world, BlockPos bank) { water = bank; waterAt = world.getGameTime(); }

        /** The pack's one target, or null. */
        public LivingEntity quarry(ServerLevel world) {
            if (quarry != null && (!quarry.isAlive() || quarry.level() != world || world.getGameTime() > quarryUntil
                    || !WildlifeSenses.validTarget(quarry))) quarry = null;
            return quarry;
        }

        /** Names a target, unless the pack is already after another. */
        public void hunt(ServerLevel world, LivingEntity prey) {
            var held = quarry(world);
            if (held != null && held != prey) return;
            quarry = prey;
            quarryUntil = world.getGameTime() + QUARRY_TICKS;
        }
    }

    /**
     * The group of this animal, its plan no older than two seconds.
     *
     * @param mates the pack members the caller has already looked up, or null to have them looked up when needed
     * @param hour  what the hour asks of the caller
     */
    public static Group of(CreatureEntity mob, List<CreatureEntity> mates, DailySchedule.Activity hour) {
        var world = (ServerLevel) mob.level();
        long now = world.getGameTime();
        var board = BOARDS.computeIfAbsent(world, w -> new HashMap<>());
        if (now - SWEPT.getOrDefault(world, 0L) >= FORGET_TICKS) {
            SWEPT.put(world, now);
            board.values().removeIf(group -> now - group.asked >= FORGET_TICKS);
        }
        var group = board.computeIfAbsent(mob.packId(), id -> new Group(mob.species().predator));
        group.asked = now;
        if (group.plan != null && now >= group.planned && now - group.planned < REFRESH_TICKS
                && (group.leader == null || group.leader.isAlive() && !group.leader.isRemoved())) return group;
        group.planned = now;
        if (mates == null) mates = world.getEntitiesOfClass(CreatureEntity.class, mob.getBoundingBox().inflate(64),
                c -> c != mob && c.isAlive() && !c.isTamed() && c.packId().equals(mob.packId()));
        var animals = new ArrayList<CreatureEntity>(mates.size() + 1);
        animals.add(mob);
        for (var mate : mates) if (mate != mob && mate.isAlive()) animals.add(mate);
        group.plan = group.mind.plan(animals.stream().map(c -> {
            var needs = c.wildlife().mind();
            return new HerdMind.Member(c.getUUID(), c.creatureLevel(), needs.hunger(), needs.thirst(), needs.fatigue());
        }).toList(), hour, now);
        var leader = group.plan.leader();
        group.leader = animals.stream().filter(c -> c.getUUID().equals(leader)).findFirst().orElse(mob);
        return group;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { BOARDS.clear(); SWEPT.clear(); }

    private HerdBoard() {}
}
