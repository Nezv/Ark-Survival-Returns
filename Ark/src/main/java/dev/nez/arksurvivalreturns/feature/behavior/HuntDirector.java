package dev.nez.arksurvivalreturns.feature.behavior;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import dev.nez.arksurvivalreturns.ArkSurvivalReturns;
import dev.nez.arksurvivalreturns.Config;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Scoring;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import dev.nez.arksurvivalreturns.feature.recorder.SessionRecorder;
import dev.nez.arksurvivalreturns.feature.spawn.BoundedLife;
import dev.nez.arksurvivalreturns.feature.spawn.HuntOdds;
import dev.nez.arksurvivalreturns.feature.spawn.LandRegister;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Starts the hunts a player gets to see. Beyond full detail no animal senses another, so at the rate
 * {@link HuntOdds} gives the register's kills, a hungry pack within reach of a player is pointed at prey near it,
 * and both are woken to full detail: the hunt itself is played by their own minds and bodies, and may fail. At
 * most two at once per player. Only loaded entities are looked at.
 */
@EventBusSubscriber(modid = ArkSurvivalReturns.MOD_ID)
public final class HuntDirector {
    public static final int PER_PLAYER = 2;
    private static final int PASS_TICKS = 600, KEEP_TICKS = 20, HUNT_TICKS = 2400, AWAKE_TICKS = 100;
    private static final double PLAYER_REACH = 128, PREY_REACH = 48, HUNGRY = 0.5;

    private record Hunt(ServerLevel level, UUID player, List<CreatureEntity> pack, CreatureEntity prey, long until) {}
    private static final List<Hunt> HUNTS = new ArrayList<>();

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        long now = server.getTickCount();
        if (now % KEEP_TICKS != 0) return;
        HUNTS.removeIf(hunt -> !hunt.prey.isAlive() || hunt.prey.isRemoved() || now >= hunt.until
                || hunt.pack.stream().noneMatch(c -> c.isAlive() && !c.isRemoved()));
        for (var hunt : HUNTS) keep(hunt);
        if (now % PASS_TICKS != 0) return;
        for (var level : server.getAllLevels()) {
            Map<LandRegister.Region, BoundedLife.Census> censuses = new IdentityHashMap<>();
            for (var player : level.players()) if (!player.isSpectator()) seek(level, player, now, censuses);
        }
    }

    private static void keep(Hunt hunt) {
        hunt.prey.engage(AWAKE_TICKS);
        for (var hunter : hunt.pack)
            if (hunter.isAlive() && !hunter.isRemoved()) hunter.engage(AWAKE_TICKS);
    }

    private static void seek(ServerLevel level, ServerPlayer player, long now, Map<LandRegister.Region, BoundedLife.Census> censuses) {
        long running = HUNTS.stream().filter(h -> h.player.equals(player.getUUID())).count();
        if (running >= PER_PLAYER) return;
        var packs = new LinkedHashMap<UUID, List<CreatureEntity>>();
        for (var hunter : level.getEntitiesOfClass(CreatureEntity.class, player.getBoundingBox().inflate(PLAYER_REACH),
                c -> c.isAlive() && !c.isTamed() && c.species().predator && c.species().landHabitat()
                        && c.distanceToSqr(player) <= PLAYER_REACH * PLAYER_REACH))
            packs.computeIfAbsent(hunter.packId(), id -> new ArrayList<>()).add(hunter);
        var odds = new HashMap<UUID, Double>();
        for (var pack : packs.values()) {
            if (running >= PER_PLAYER) return;
            var lead = pack.getFirst();
            for (var member : pack) if (member.creatureLevel() > lead.creatureLevel()) lead = member;
            double hunger = pack.stream().mapToDouble(c -> c.wildlife().mind().hunger()).average().orElse(0);
            var first = lead;
            if (hunger < HUNGRY || HUNTS.stream().anyMatch(h -> h.pack.contains(first))) continue;
            var prey = prey(level, lead, player);
            if (prey == null) continue;
            double worth = Meal.worth(lead, prey);
            var mind = lead.wildlife().mind();
            double factor = WildlifeSenses.hasNightCycle(lead) ? DailySchedule.huntFactor(level.getDefaultClockTime(),
                    Config.NIGHT_START.get(), Config.NIGHT_END.get()) : 1;
            if (!Scoring.wantsHunt(mind.hunger(), Scoring.huntWish(mind.hunger(), factor, worth, mind.personality()), worth, false, false))
                continue;
            var region = LandRegister.get(level).regionAt(level, lead.getBlockX(), lead.getBlockZ());
            var census = censuses.computeIfAbsent(region, r -> BoundedLife.of(level, r));
            double perDay = HuntOdds.perDay(census, lead.species(), pack.size(), Config.BOUNDED_KILL.get());
            if (lead.getRandom().nextDouble() >= 1 - Math.exp(-perDay * PASS_TICKS / NighttimeCycle.DAY_TICKS)) continue;
            start(level, player, pack, lead, prey, now);
            running++;
        }
    }

    private static CreatureEntity prey(ServerLevel level, CreatureEntity lead, ServerPlayer player) {
        CreatureEntity best = null;
        double value = 0;
        for (var animal : level.getEntitiesOfClass(CreatureEntity.class, new AABB(lead.blockPosition()).inflate(PREY_REACH),
                c -> c.isAlive() && !c.isTamed() && !c.species().predator && c.species().landHabitat()
                        && c.getBbWidth() <= lead.getBbWidth() * 1.3 && lead.distanceToSqr(c) <= PREY_REACH * PREY_REACH
                        && c.distanceToSqr(player) <= PLAYER_REACH * PLAYER_REACH
                        && HUNTS.stream().noneMatch(h -> h.prey == c))) {
            double score = Meal.worth(lead, animal) / (1 + lead.distanceTo(animal) / PREY_REACH);
            if (score > value) { value = score; best = animal; }
        }
        return best;
    }

    private static void start(ServerLevel level, ServerPlayer player, List<CreatureEntity> pack, CreatureEntity lead,
            CreatureEntity prey, long now) {
        var hunt = new Hunt(level, player.getUUID(), List.copyOf(pack), prey, now + HUNT_TICKS);
        HUNTS.add(hunt);
        keep(hunt);
        var group = HerdBoard.of(lead, pack, DailySchedule.Activity.HUNT);
        group.hunt(level, prey);
        if (SessionRecorder.on()) SessionRecorder.event(lead, "hunt_director", "prey=" + SessionRecorder.sid(prey) + " pack=" + pack.size());
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { HUNTS.clear(); }

    private HuntDirector() {}
}
