package dev.nez.arksurvivalreturns.feature.behavior;

import dev.nez.arksurvivalreturns.feature.behavior.brain.BrainTuning;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Choice;
import dev.nez.arksurvivalreturns.feature.behavior.brain.HerdMind;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Option;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Personality;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Scoring;
import dev.nez.arksurvivalreturns.feature.behavior.brain.Stamina;
import java.util.EnumMap;
import java.util.UUID;

/**
 * Deterministic decision model. No world access, target coordinates, navigation or damage calculation.
 *
 * <p>Each step puts every option that is possible on a board with a score from 0 to 1 ({@link Option},
 * {@link BrainTuning}); the best one wins, unless commitment ({@link Choice}) keeps the running one. What an
 * outside event changes (a meal, restored needs, an abandoned chase, a new hour) releases the commitment.
 *
 * <p>What the body still has to hand over, each with a neutral default until it does:
 * <ul>
 * <li>{@link Personality#of} from the animal's UUID bits, in the constructor.</li>
 * <li>{@link Observation}: the prey's worth, a carcass within reach, {@link Stamina#value()} (ticking it while the
 * body sprints in HUNT or FLEE and slowing a spent one), whether the prey is a player, and the distance to it.</li>
 * <li>{@link Routine#huntHour()} from {@link DailySchedule#huntFactor}.</li>
 * <li>One {@link HerdMind} per herd or pack and the five-argument {@code step}.</li>
 * <li>Senses: a hunter due to sleep has to notice prey once its hunger reaches {@link BrainTuning#STARVING}, or it
 * cannot wake for it.</li>
 * </ul>
 */
public final class WildlifeMind {
    /**
     * @param pressing     the stimulus is inside this animal's flight distance, hunting, or coming for it. A timid
     *                     animal bolts from a pressing threat and only watches one that keeps its distance.
     * @param preyValue    what the prey in sight is worth, 0 (not worth a step) to 1; 0.5 when not told
     * @param carcass      a carcass within reach, from 0 (none) to 1 (a full one). While the mind answers FEED
     *                     with a carcass at hand it is eating it and its hunger falls; the body takes the meat.
     * @param stamina      the sprint left ({@code brain.Stamina.value()}), 1 when not told
     * @param playerPrey   the prey in sight is a player: worth hunting from hunger 0.25 at any hour
     * @param preyDistance blocks to the prey in sight; a spent hunter keeps after one within 6
     */
    public record Observation(double signal, boolean visible, boolean prey, boolean intruding, boolean attacked,
            boolean intimidating, boolean farFromHome, boolean water, boolean forage, boolean night, double health,
            boolean pressing, double preyValue, double carcass, double stamina, boolean playerPrey, double preyDistance) {
        public Observation(double signal, boolean visible, boolean prey, boolean intruding, boolean attacked,
                boolean intimidating, boolean farFromHome, boolean water, boolean forage, boolean night, double health,
                boolean pressing) {
            this(signal, visible, prey, intruding, attacked, intimidating, farFromHome, water, forage, night, health, pressing,
                    0.5, 0, 1, false, Double.MAX_VALUE);
        }
        public Observation(double signal, boolean visible, boolean prey, boolean intruding, boolean attacked,
                boolean intimidating, boolean farFromHome, boolean water, boolean forage, boolean night, double health) {
            this(signal, visible, prey, intruding, attacked, intimidating, farFromHome, water, forage, night, health, true);
        }
    }
    /** Ticks an animal keeps watching after a flight, and the least an investigation lasts. */
    public static final int WARY_TICKS = 100, INVESTIGATE_TICKS = 60;
    /** The least a drink lasts, the thirst that sends an animal to water at watering time, and how long a dry range is remembered. */
    public static final int DRINK_TICKS = 160, DRY_TICKS = 6000;
    public static final double HABIT_THIRST = 0.25;
    /**
     * @param activity what the hour asks of an awake animal: feeding, watering, lying up, or nothing in particular
     * @param huntHour how much the hour favours hunting ({@link DailySchedule#huntFactor}); NaN reads it from
     *                 {@code night} and {@code activity}
     */
    public record Routine(boolean enabled, boolean night, boolean sleepWanted, boolean safeToSleep,
            boolean danger, boolean defended, boolean cornered, int calmTicks, double hungerMultiplier, boolean regroup,
            DailySchedule.Activity activity, double huntHour) {
        public Routine(boolean enabled, boolean night, boolean sleepWanted, boolean safeToSleep,
                boolean danger, boolean defended, boolean cornered, int calmTicks, double hungerMultiplier, boolean regroup,
                DailySchedule.Activity activity) {
            this(enabled, night, sleepWanted, safeToSleep, danger, defended, cornered, calmTicks, hungerMultiplier, regroup,
                    activity, Double.NaN);
        }
        public Routine(boolean enabled, boolean night, boolean sleepWanted, boolean safeToSleep,
                boolean danger, boolean defended, boolean cornered, int calmTicks, double hungerMultiplier, boolean regroup) {
            this(enabled, night, sleepWanted, safeToSleep, danger, defended, cornered, calmTicks, hungerMultiplier, regroup,
                    DailySchedule.Activity.ROAM);
        }
        public Routine(boolean enabled, boolean night, boolean sleepWanted, boolean safeToSleep,
                boolean danger, boolean defended, boolean cornered, int calmTicks, double hungerMultiplier) {
            this(enabled, night, sleepWanted, safeToSleep, danger, defended, cornered, calmTicks, hungerMultiplier, false);
        }
        public static final Routine LEGACY = new Routine(false, false, false, true, false, false, false, 0, 1);
    }
    public record GroupRoutine(double hunger, BehaviorState state) {}
    /** Why the current state was chosen; the showcase matrices quote these. */
    public enum Reason {
        CORNERED("nowhere to run, or the attacker keeps up: turn and fight"),
        ESCAPE("critical health, a bigger predator, or a timid animal with a threat inside its flight distance"),
        NIGHT_HERD("night herd under threat: flee, or stand once defended or cornered"),
        HOME_RANGE("left its home range or gave up a chase"),
        LOST_SIGHT("stimulus out of sight: investigate (timid animals watch, or keep fleeing)"),
        NOTICED("something sensed, awareness still building"),
        PROVOKED("attacked: retaliate"),
        HUNT_READY("hungry predator, prey in sight after the warning"),
        INTRUDER("intruder stayed close through the warning"),
        WARNING("intruder or prey in sight: warn first"),
        MEAL("a kill, a carcass or a shared meal"),
        REGROUP("separated from the herd after an alarm"),
        WARY("the alarm is over: watch a while before going back to the routine"),
        SLEEP_TIME("scheduled sleep, safe and calm"),
        DRINK("thirsty, or watering time, with water at hand"),
        SEEK_WATER("thirsty, or watering time, no water in reach"),
        TIRED("fatigue, or the hour for lying up, while calm"),
        GRAZE("feeding hours, or hunger, on grazing ground"),
        SEARCH("hungry carnivore on its rounds"),
        SENTINEL("keeping watch while the herd grazes"),
        ROUTINE("nothing pressing");
        private final String label;
        Reason(String label) { this.label = label; }
        public String label() { return label; }
    }
    private final boolean predator, timid, nocturnal;
    private BehaviorState state = BehaviorState.ROAM;
    private Reason reason = Reason.ROUTINE;
    private double hunger = 0.55, thirst = 0.35, fatigue = 0.15, awareness;
    private int age, memory, warning, provoked, chase, recovery, feeding;
    private int calm, flight, wary, dry, digest;
    /** The body takes the meat from a carcass and tells the mind what it swallowed. */
    private boolean bodyFeeds;
    private final Personality who;
    /** The option being carried out; null when nothing holds the animal to what it was doing. */
    private Option option;
    private int optionAge;
    private DailySchedule.Activity hour;
    public WildlifeMind(boolean predator, boolean timid, boolean nocturnal) {
        this(predator, timid, nocturnal, Personality.NEUTRAL);
    }
    public WildlifeMind(boolean predator, boolean timid, boolean nocturnal, Personality who) {
        this.predator = predator; this.timid = timid; this.nocturnal = nocturnal; this.who = who;
    }
    public Personality personality() { return who; }
    /** The option behind the current state, or null right after an outside event released it. */
    public Option option() { return option; }
    public BehaviorState state() { return state; }
    /** The rule that chose the current state on the last step. */
    public Reason reason() { return reason; }
    public int age() { return age; }
    public double hunger() { return hunger; }
    public double thirst() { return thirst; }
    public double fatigue() { return fatigue; }
    public double awareness() { return awareness; }
    public boolean remembers() { return memory > 0; }
    /** Still watching where the last alarm came from. */
    public boolean wary() { return wary > 0; }
    // Timers in ticks, read by the session recorder: stimulus memory, warning build-up, retaliation,
    // time in combat, give-up recovery, meal and time fleeing.
    public int memory() { return memory; }
    public int warning() { return warning; }
    public int provoked() { return provoked; }
    public int chase() { return chase; }
    public int recovery() { return recovery; }
    public int feeding() { return feeding; }
    public int flight() { return flight; }
    public int calmTicksRemaining() { return calm; }
    public void restoreCalm(int ticks) { calm = Math.clamp(ticks, 0, 1200); }
    public void interruptSleep(int ticks) {
        option = null;
        calm = Math.max(calm, ticks);
        if (state.sleeping()) { state = BehaviorState.ALERT; age = 0; }
    }
    public void restoreNeeds(double food, double water, double tired) {
        hunger = clamp(food); thirst = clamp(water); fatigue = clamp(tired);
        option = null;
    }
    public void ate() { option = null; hunger = 0.05; feeding = BrainTuning.MEAL_TICKS; memory = 0; awareness = 0; provoked = 0; }
    /** From now on a carcass fills this animal only by what {@link #swallow} is told. */
    public void feedFromBody() { bodyFeeds = true; }
    /** A kill that leaves a carcass: the fight is over and nothing is eaten yet. */
    public void killed() { option = null; memory = 0; awareness = 0; warning = 0; provoked = 0; chase = 0; }
    /** At a carcass: stays at its meal for so long unless something urgent takes it away. */
    public void dine(int ticks) { killed(); feeding = ticks; }
    /** Meat taken from a carcass, as a share of a full belly. */
    public void swallow(double share) { hunger = clamp(hunger - share); }
    /**
     * The meal is over or was broken off.
     *
     * @param rest ticks it then lies up nearby; 0 when the meal was broken off
     */
    public void leaveTable(int rest) {
        feeding = 0; digest = rest;
        if (option == Option.EAT_CARCASS) option = null;
        if (rest > 0) calm = 0;
    }
    public int digesting() { return digest; }
    /**
     * Needs move on at half rate without a decision, for a body too far from every player to sense anything.
     *
     * @param shown what the body shows: sleeping, grazing and drinking still do their work
     */
    public void pass(int ticks, BehaviorState shown) {
        hunger = clamp(hunger + ticks / (predator ? 24000.0 : 48000.0) - (shown == BehaviorState.FORAGE ? ticks / 1600.0 : 0));
        thirst = clamp(thirst + ticks / 36000.0 - (shown == BehaviorState.DRINK ? ticks / 240.0 : 0));
        fatigue = clamp(fatigue + (shown.sleeping() ? -ticks / 1000.0 : ticks / 60000.0));
        digest = Math.max(0, digest - ticks);
    }
    /** Water-bound bodies never thirst: they live in what they would drink. */
    public void quench() { thirst = 0; }
    /**
     * No water within reach: the animal makes do with the moisture in its food until thirst builds again,
     * instead of searching without end and never resting. Real water still quenches it fully.
     */
    public void makeDo() { option = null; thirst = Math.min(thirst, 0.5); dry = DRY_TICKS; }
    /** Whether water is on this animal's mind: real thirst, or the watering hour with a little of it. */
    public boolean wantsWater(DailySchedule.Activity activity) {
        return thirst >= 0.6 || activity == DailySchedule.Activity.DRINK && thirst >= HABIT_THIRST && dry == 0;
    }
    /** Whether a grazer would feed here: hunger, or simply the hours it spends with its head down. */
    public boolean wantsForage(DailySchedule.Activity activity) {
        return !predator && (hunger >= 0.4 || activity == DailySchedule.Activity.FEED);
    }
    /** Adopts the state a cheaper routine was showing (sleeping, roaming, grazing) when full detail resumes. */
    public void resumeAs(BehaviorState shown) { if (shown != state) { state = shown; age = 0; option = null; } }
    public void abandonChase() { option = null; recovery = 200; memory = 0; awareness = 0; chase = 0; }
    /** The target is in reach: a fight at the body is not a chase that has gone on too long. */
    public void closedIn() { chase = 0; }
    /** It has watched long enough: what keeps its distance is let be, with nothing left to investigate. */
    public void loseInterest() { if (option != null && option.rank() > 0) option = null; memory = 0; awareness = 0; warning = 0; }
    /** A completed return ends recovery; a path request to the block beneath the body is not a new chase. */
    public void arrivedHome() { if (option == Option.GO_HOME) option = null; recovery = 0; }
    public void defendHerd() { option = null; provoked = 100; memory = 100; awareness = 1; }
    public BehaviorState step(Observation o, int ticks) {
        return step(o, ticks, Routine.LEGACY);
    }
    public BehaviorState step(Observation o, int ticks, Routine routine) {
        return step(o, ticks, routine, null);
    }
    public BehaviorState step(Observation o, int ticks, Routine routine, GroupRoutine group) {
        return decide(o, ticks, routine, group, null, null);
    }
    /**
     * A step inside a herd or pack: the plan pulls this member's matching option up, and a member named a sentinel
     * keeps watch while the others graze.
     *
     * @param plan this group's {@link HerdMind#plan} of the moment
     * @param self this animal's UUID, as the plan knows it
     */
    public BehaviorState step(Observation o, int ticks, Routine routine, HerdMind.Plan plan, UUID self) {
        return decide(o, ticks, routine, null, plan, self);
    }

    private record Candidate(double score, BehaviorState state, Reason reason) {}

    private static void offer(EnumMap<Option, Candidate> board, Option option, double score, BehaviorState state, Reason why) {
        var held = board.get(option);
        if (held == null || score > held.score) board.put(option, new Candidate(score, state, why));
    }

    private static void offer(EnumMap<Option, Candidate> board, Option option, double score, Reason why) {
        offer(board, option, score, option.state(), why);
    }

    private BehaviorState decide(Observation o, int ticks, Routine routine, GroupRoutine group, HerdMind.Plan plan, UUID self) {
        age += ticks;
        optionAge += ticks;
        // A carnivore's appetite builds twice as fast as a grazer's, so it spends most of its hours past the
        // hunting threshold; starvation never kills it (BoundedLife/SilentLife skip predators).
        hunger = group == null ? clamp(hunger + ticks / (predator ? 12000.0 : 24000.0) * (routine.enabled && predator && routine.night ? routine.hungerMultiplier : 1)) : clamp(group.hunger);
        thirst = clamp(thirst + ticks / 18000.0);
        fatigue = clamp(fatigue + ticks / (state.combat() || state == BehaviorState.FLEE ? 1200.0 : 30000.0));
        provoked = Math.max(0, provoked - ticks);
        recovery = Math.max(0, recovery - ticks);
        feeding = Math.max(0, feeding - ticks);
        calm = Math.max(0, calm - ticks);
        dry = Math.max(0, dry - ticks);
        digest = Math.max(0, digest - ticks);
        var activity = routine.enabled ? routine.activity : DailySchedule.Activity.ROAM;
        // A new hour is a new occasion: what the animal was passing the time with no longer holds it.
        if (activity != hour && option != null && option.rank() == 0) option = null;
        hour = activity;
        if (routine.enabled && (o.signal > 0 || o.attacked || routine.danger || !routine.safeToSleep)) calm = routine.calmTicks;
        flight = state == BehaviorState.FLEE ? flight + ticks : 0;
        wary = state == BehaviorState.FLEE ? WARY_TICKS : Math.max(0, wary - ticks);
        if (o.attacked) { provoked = 200; awareness = 1; }
        if (o.signal > 0 || o.attacked) {
            memory = 100;
            awareness = clamp(awareness + o.signal * ticks / 30.0);
        } else { memory = Math.max(0, memory - ticks); awareness = clamp(awareness - ticks / 100.0); }
        if (routine.enabled && routine.danger && o.visible) awareness = Math.max(0.6, awareness);

        double hourFactor = !routine.enabled ? BrainTuning.NIGHT_FACTOR : Double.isFinite(routine.huntHour) ? routine.huntHour
                : routine.night ? BrainTuning.NIGHT_FACTOR : activity == DailySchedule.Activity.DRINK ? BrainTuning.TWILIGHT_FACTOR : BrainTuning.DAY_FACTOR;
        double wish = predator ? Scoring.huntWish(hunger, hourFactor, o.preyValue, who) : 0;
        boolean hunting = state == BehaviorState.HUNT;
        if (hunting && Stamina.givesUp(o.stamina, o.preyDistance)) { abandonChase(); hunting = false; }
        boolean fresh = hunting || o.stamina >= BrainTuning.HUNT_STAMINA || o.preyDistance <= BrainTuning.CLOSE_PREY;
        // A given-up chase sticks, and a hunter outside its range goes back before it takes up another.
        boolean wantsPrey = predator && o.prey && fresh && recovery == 0 && !o.farFromHome
                && Scoring.wantsHunt(hunger, wish, o.preyValue, o.playerPrey, hunting);
        warning = o.visible && awareness >= 0.45 && (o.intruding || wantsPrey) ? warning + ticks : 0;
        chase = state.combat() ? chase + ticks : 0;
        // An animal that is being hit answers first: it neither gives up nor walks home under the blows.
        int limit = o.stamina < 1 ? BrainTuning.STAMINA_CHASE_LIMIT : BrainTuning.CHASE_LIMIT;
        if (provoked == 0 && (chase >= limit || o.farFromHome && state.combat() && !o.intruding)) abandonChase();

        var board = new EnumMap<Option, Candidate>(Option.class);
        boolean aware = memory > 0 && awareness >= 0.45;
        boolean nightHerd = routine.enabled && !predator && routine.night;
        boolean overmatched = o.health < 0.25 || o.intimidating;
        // Whatever can bite turns on what it cannot get away from. A night herd has its own rule below.
        if (aware && routine.cornered && !timid && !nightHerd && o.visible && (overmatched || state == BehaviorState.FLEE))
            offer(board, Option.FIGHT, BrainTuning.CORNERED, Reason.CORNERED);
        // An animal runs from what presses it, and once running keeps going while it remembers why: it has its
        // back to the threat, so losing sight of it is no reason to stop and look.
        // A hunter in good shape that was only keeping its distance answers a blow instead of running on.
        boolean struckStanding = predator && !timid && o.attacked && !overmatched;
        if (aware && (overmatched || timid && o.pressing || state == BehaviorState.FLEE && (timid || !nightHerd) && !struckStanding))
            offer(board, Option.FLEE, BrainTuning.ESCAPE, Reason.ESCAPE);
        if (nightHerd && aware && (routine.danger || state == BehaviorState.FLEE || (state == BehaviorState.DEFEND && provoked > 0))) {
            boolean stand = o.health >= 0.5 && o.visible && (routine.defended && flight >= 60
                    || routine.cornered || (routine.defended && state == BehaviorState.DEFEND));
            offer(board, stand ? Option.FIGHT : Option.FLEE, BrainTuning.NIGHT_HERD, Reason.NIGHT_HERD);
        }
        if ((recovery > 0 || o.farFromHome) && provoked == 0 && !(o.visible && o.intruding))
            offer(board, Option.GO_HOME, BrainTuning.GO_HOME, Reason.HOME_RANGE);
        // Prey a fed hunter has no use for is part of the landscape, not something to stare at.
        boolean scenery = predator && o.prey && o.visible && !wantsPrey && !o.intruding && provoked == 0 && !routine.danger && !overmatched;
        if (memory > 0 && awareness >= 0.20 && !scenery) {
            // Timid animals never walk toward what scared them, and nobody walks back to what it has just run
            // from: they watch where it was.
            if (!o.visible) {
                if (!timid && wary == 0) offer(board, Option.INVESTIGATE, BrainTuning.INVESTIGATE, Reason.LOST_SIGHT);
                else if (awareness >= 0.6 && (o.pressing || state == BehaviorState.FLEE)) offer(board, Option.FLEE, BrainTuning.LOST_FLEE, Reason.LOST_SIGHT);
                else offer(board, Option.WATCH, BrainTuning.NOTICE, Reason.LOST_SIGHT);
            }
            else if (awareness < 0.55) offer(board, Option.WATCH, BrainTuning.NOTICE, Reason.NOTICED);
            else if (provoked > 0) offer(board, Option.FIGHT, BrainTuning.PROVOKED, Reason.PROVOKED);
            // A chase already running never drops back to the stare: the warning is given once, before the
            // first lunge, and a predator that momentarily loses the warning count keeps coming.
            else if (wantsPrey && (hunting || warning >= BrainTuning.HUNT_WARNING / who.boldness()))
                offer(board, Option.HUNT, Scoring.hunt(wish), Reason.HUNT_READY);
            else if (o.intruding && (warning >= BrainTuning.INTRUDER_WARNING / who.boldness() || state == BehaviorState.DEFEND))
                offer(board, Option.FIGHT, BrainTuning.INTRUDER, Reason.INTRUDER);
            else if (o.intruding || wantsPrey) offer(board, Option.WATCH, BrainTuning.WARN, BehaviorState.THREATEN, Reason.WARNING);
            else offer(board, Option.WATCH, BrainTuning.NOTICE, Reason.NOTICED);
        }
        if (feeding > 0 || group != null && group.state == BehaviorState.FEED) offer(board, Option.EAT_CARCASS, BrainTuning.MEAL, Reason.MEAL);
        if (predator && o.carcass > 0 && hunger > (option == Option.EAT_CARCASS ? BrainTuning.CARCASS_STOP : BrainTuning.CARCASS_START))
            offer(board, Option.EAT_CARCASS, Scoring.carcass(hunger, o.carcass), Reason.MEAL);
        if (routine.enabled && routine.regroup) offer(board, Option.REGROUP, BrainTuning.REGROUP, Reason.REGROUP);
        if (wary > 0) offer(board, Option.WATCH, BrainTuning.WARY, Reason.WARY);
        if (state == BehaviorState.INVESTIGATE && age < INVESTIGATE_TICKS) offer(board, Option.INVESTIGATE, BrainTuning.LINGER, Reason.LOST_SIGHT);

        // The calm day.
        var herd = plan == null ? null : plan.activity();
        boolean starving = predator && hunger >= BrainTuning.STARVING
                && fatigue < (state.sleeping() ? BrainTuning.WAKE_FATIGUE : BrainTuning.DOZE_FATIGUE);
        boolean asleep = state == BehaviorState.SLEEP;
        // A player at its side is answered before sleep is thought of.
        boolean maySleep = routine.enabled && routine.sleepWanted && routine.safeToSleep && !starving
                && !(o.visible && o.intruding && o.playerPrey);
        if (maySleep && (calm == 0 || asleep) && thirst < (asleep ? BrainTuning.URGENT_THIRST : 0.9) && (predator || asleep || hunger < 0.9)
                && !(state == BehaviorState.DRINK && thirst > BrainTuning.DRINK_STOP)
                && !(state == BehaviorState.FORAGE && hunger > BrainTuning.GRAZE_STOP))
            offer(board, Option.SLEEP, BrainTuning.SLEEP, Reason.SLEEP_TIME);
        // A drink lasts: an animal at the bank does not sip for a second and walk off.
        boolean drinking = state == BehaviorState.DRINK && (thirst > BrainTuning.DRINK_STOP || age < DRINK_TICKS);
        if (o.water && (wantsWater(activity) || drinking || herd == HerdMind.Activity.DRINK && thirst >= HABIT_THIRST))
            offer(board, Option.DRINK, Scoring.drink(thirst), Reason.DRINK);
        if (!o.water && (wantsWater(activity) || herd == HerdMind.Activity.DRINK && thirst >= HABIT_THIRST && dry == 0))
            offer(board, Option.SEEK_WATER, Scoring.seekWater(thirst), Reason.SEEK_WATER);
        boolean lying = state == BehaviorState.REST;
        boolean mayRest = routine.safeToSleep && (!routine.enabled || calm == 0 || lying) && !starving;
        if (mayRest && (group != null ? group.state == BehaviorState.REST || fatigue >= 0.95
                : digest > 0 || fatigue >= BrainTuning.REST_START || activity == DailySchedule.Activity.REST || herd == HerdMind.Activity.REST
                || (!routine.enabled && o.night != nocturnal && fatigue >= 0.2)
                || (lying && fatigue > BrainTuning.REST_STOP)))
            offer(board, Option.REST, Scoring.rest(fatigue, wish), Reason.TIRED);
        boolean grazing = state == BehaviorState.FORAGE;
        if (o.forage && (group != null ? !predator && group.state == BehaviorState.FORAGE
                : wantsForage(activity) || !predator && (grazing && hunger > BrainTuning.GRAZE_STOP || herd == HerdMind.Activity.GRAZE)))
            offer(board, Option.GRAZE, Scoring.graze(hunger, who), Reason.GRAZE);
        // A hunter due to sleep looks for cover rather than for prey, unless it is starving.
        if (predator && routine.enabled && (!routine.sleepWanted || starving || group != null) && (group != null ? group.state == BehaviorState.SEARCH
                : hunger >= (option == Option.PATROL ? BrainTuning.PATROL_STOP : BrainTuning.PATROL_START)))
            offer(board, Option.PATROL, Scoring.patrol(wish), Reason.SEARCH);
        offer(board, Option.LOAF, BrainTuning.LOAF, Reason.ROUTINE);
        if (plan != null) follow(board, plan, self);

        Option best = Option.LOAF;
        for (var entry : board.entrySet()) if (entry.getValue().score > board.get(best).score) best = entry.getKey();
        var running = option == null ? null : board.get(option);
        boolean urgent = o.attacked || o.signal > 0 && o.pressing || routine.danger
                || best == Option.FLEE || best == Option.FIGHT
                || thirst >= BrainTuning.URGENT_THIRST && (best == Option.DRINK || best == Option.SEEK_WATER)
                || starving && option != null && (option == Option.SLEEP || option == Option.REST);
        boolean possible = option != null && switch (option) {
            case HUNT -> o.visible && o.prey;
            case FIGHT -> provoked > 0 || o.visible && (o.intruding || routine.cornered);
            case GRAZE -> o.forage;
            case DRINK -> o.water;
            case SEEK_WATER -> !o.water && running != null;
            case SLEEP -> maySleep;
            case REST -> routine.safeToSleep && !starving;
            case EAT_CARCASS -> o.carcass > 0 || feeding > 0;
            case PATROL -> running != null;
            default -> true;
        };
        Candidate chosen;
        if (Choice.switches(option, optionAge, possible, running == null ? -1 : running.score, best, board.get(best).score, urgent)) {
            chosen = board.get(best);
            if (best != option) { option = best; optionAge = 0; }
        } else {
            chosen = running != null ? running : new Candidate(0, state, reason);
        }
        reason = chosen.reason;
        if (chosen.state != state) { state = chosen.state; age = 0; }
        if (group == null && state == BehaviorState.FORAGE) hunger = clamp(hunger - ticks / 1200.0);
        if (state == BehaviorState.FEED && !bodyFeeds && o.carcass > 0 && feeding == 0) hunger = clamp(hunger - ticks / 300.0);
        if (state == BehaviorState.DRINK) thirst = clamp(thirst - ticks / 240.0);
        if (state.sleeping()) fatigue = clamp(fatigue - ticks / 1000.0);
        return state;
    }

    /** The herd's plan adds to the matching option; a sentinel watches instead of grazing with the others. */
    private void follow(EnumMap<Option, Candidate> board, HerdMind.Plan plan, UUID self) {
        double pull = BrainTuning.HERD_PULL * plan.strength() * who.sociability();
        for (var option : switch (plan.activity()) {
            case GRAZE -> new Option[]{Option.GRAZE};
            case DRINK -> new Option[]{Option.DRINK, Option.SEEK_WATER};
            case REST -> new Option[]{Option.REST};
            case SLEEP -> new Option[]{Option.SLEEP};
            case HUNT -> new Option[]{Option.PATROL};
            case ROAM -> new Option[0];
        }) board.computeIfPresent(option, (key, c) -> new Candidate(
                // A search stays calm-day business with the pack behind it: an answer to something sensed outranks it.
                option == Option.PATROL ? Math.min(c.score + pull, Math.max(c.score, BrainTuning.LINGER - 0.01)) : Math.min(1, c.score + pull),
                c.state, c.reason));
        if (plan.sentinel(self)) offer(board, Option.WATCH, BrainTuning.SENTINEL, Reason.SENTINEL);
    }
    private static double clamp(double value) { return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0.3; }
}
