package dev.nez.arksurvivalreturns.gametest;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import dev.nez.arksurvivalreturns.feature.behavior.*;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import dev.nez.arksurvivalreturns.feature.creature.Species;
import dev.nez.arksurvivalreturns.registry.ModContent;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Regression fixtures for the failures measured in the first packet-driven forest session. */
final class WildlifeRegressionGameTests {
    private static void floor(GameTestHelper h) {
        for (int x = 16; x < 112; x++) for (int z = 16; z < 112; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            h.setBlock(x, 2, z, Blocks.DIRT);
        }
    }
    private static CreatureEntity wild(GameTestHelper h, Species species, Vec3 relative) {
        var mob = ModContent.CREATURES.get(species).get().create(h.getLevel(), EntitySpawnReason.COMMAND);
        mob.initializeLevel(1); mob.setPersistenceRequired(); mob.getRandom().setSeed(0L);
        mob.setPos(h.absoluteVec(relative)); mob.setYRot(0); mob.yBodyRot = 0;
        mob.wildlife().mind().restoreNeeds(0.1, 0.1, 0.1);
        mob.wildlife().mind().interruptSleep(1200);
        h.getLevel().addFreshEntity(mob);
        GameTestCleanup.onFinish(h, mob::discard);
        return mob;
    }
    private static void wall(GameTestHelper h, int z, net.minecraft.world.level.block.Block block) {
        for (int x = 56; x <= 72; x++) for (int y = 3; y <= 15; y++) h.setBlock(x, y, z, block);
    }
    static void packets(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 3, 64.5)); mob.setNoAi(true);
        wall(h, 66, Blocks.STONE);
        var world = h.getLevel();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "wildlife-packet"), false);
        var player = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        // There is no client to negotiate mod payloads. Only outbound rendering/sync is suppressed;
        // incoming movement and client-tick-end packets use the unmodified server handlers.
        var listener = new ServerGamePacketListenerImpl(world.getServer(), connection, player, cookie) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet,
                    io.netty.channel.ChannelFutureListener completion) {}
        };
        player.setGameMode(GameType.SURVIVAL);
        Vec3 start = h.absoluteVec(new Vec3(64.5, 3, 68.5));
        player.absSnapTo(start.x, start.y, start.z);
        GameTestCleanup.onFinish(h, () -> { player.discard(); channel.finishAndReleaseAll(); });
        player.setOnGround(true); world.addNewPlayer(player); listener.markClientLoaded();
        listener.resetPosition();
        listener.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.position().add(0, 0, 0.2), true, false));
        h.assertTrue(player.position().distanceToSqr(new Vec3(player.xo, player.yo, player.zo)) == 0,
                "Fixture did not reproduce the movement packet overwriting previous position");
        h.assertTrue(player.getKnownMovement().lengthSqr() > 0.0004, "Movement packet did not retain its accepted delta");
        var walking = WildlifeSenses.detect(mob, player);
        h.assertFalse(walking.visible(), "Packet hearing fixture has a sight line through its wall");
        h.assertTrue(walking.strength() == 0.65, "Real packet movement was not heard through nearby cover");
        player.setShiftKeyDown(true);
        h.assertTrue(WildlifeSenses.detect(mob, player).strength() < 0.65, "Crouching retained walking earshot through cover");
        player.setShiftKeyDown(false);
        listener.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(h.absoluteVec(new Vec3(64.5, 3, 73.5)), true, false));
        h.assertTrue(WildlifeSenses.detect(mob, player).strength() < 0.65, "Walking was heard beyond its covered range");
        player.setSprinting(true);
        h.assertTrue(WildlifeSenses.detect(mob, player).strength() == 0.65, "Sprinting did not extend packet-driven hearing");
        listener.handleClientTickEnd(new ServerboundClientTickEndPacket());
        listener.handleClientTickEnd(new ServerboundClientTickEndPacket());
        h.assertTrue(player.getKnownMovement().lengthSqr() == 0, "A client tick without movement did not clear known movement");
        h.assertTrue(WildlifeSenses.detect(mob, player).strength() < 0.65, "A stopped player continued making movement noise");
        h.succeed();
    }
    static void cover(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.CARNOTAURUS, new Vec3(64.993, 3, 57.5)); mob.setNoAi(true); mob.setOnGround(true);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absoluteVec(new Vec3(64.993, 3, 63.5))); h.getLevel().addFreshEntity(player);
        GameTestCleanup.onFinish(h, player::discard);
        for (int y = 3; y <= 15; y++) h.setBlock(64, y, 61, Blocks.SPRUCE_LOG);
        var center = h.getLevel().clip(new ClipContext(mob.getEyePosition(), player.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        h.assertTrue(center.getType() == HitResult.Type.BLOCK, "Central ray did not clip the trunk's 7 mm corner");
        h.assertTrue(WildlifeSenses.detect(mob, player).visible(), "A trunk corner hid the exposed player from all sight lines");
        h.assertTrue(mob.hasLineOfSight(player), "Combat and sensing disagree about the exposed player");
        mob.wildlife().mind().resumeAs(BehaviorState.SLEEP); mob.setBehavior(BehaviorState.SLEEP);
        mob.wildlife().think();
        h.assertFalse(mob.behavior().sleeping(), "An exposed intruder within body reach did not wake the sleeper");
        wall(h, 60, Blocks.STONE);
        h.assertFalse(WildlifeSenses.detect(mob, player).visible(), "Alternate rays saw through a solid wall");
        h.assertFalse(mob.strike(player), "A strike began through a solid wall");
        wall(h, 60, Blocks.SPRUCE_LEAVES);
        h.assertFalse(WildlifeSenses.detect(mob, player).visible(), "Dense leaves stopped obstructing sight");
        h.succeed();
    }
    static void recovery(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 3, 64.5));
        Vec3 home = Vec3.atBottomCenterOf(mob.wildlife().home());
        mob.setOnGround(false);
        for (int i = 0; i < 8; i++) mob.wildlife().think();
        h.assertTrue(mob.wildlife().mind().recovery() == 0, "First airborne decisions abandoned ordinary roaming");
        mob.setOnGround(true);
        mob.wildlife().mind().abandonChase();
        mob.wildlife().think();
        h.assertTrue(mob.wildlife().mind().recovery() == 0 && mob.behavior() != BehaviorState.RETURN_HOME,
                "Arrival at the home block did not end recovery");
        // Repeat the refusal condition at an older age, as on a downhill hop in the real recording.
        mob.tickCount = 80; mob.setPos(home.add(0, 0.5, 12)); mob.setOnGround(false);
        mob.wildlife().mind().abandonChase();
        for (int i = 0; i < 8; i++) mob.wildlife().think();
        h.assertTrue(mob.wildlife().mind().recovery() == 120, "Later airborne home requests restarted recovery instead of letting it expire");
        mob.setPos(home.add(0, 0, 12)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.wildlife().mind().abandonChase(); mob.wildlife().think();
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        boolean[] arrived = {false};
        h.onEachTick(() -> {
            if (mob.position().distanceToSqr(home) < 1 && mob.wildlife().mind().recovery() == 0
                    && mob.behavior() != BehaviorState.RETURN_HOME) arrived[0] = true;
        });
        h.runAfterDelay(240, () -> {
            h.assertTrue(arrived[0], "Actual navigation never completed return-home recovery: " + mob.position() + " " + mob.behavior());
            noChunkLoads.run();
            h.succeed();
        });
    }
    /** No goals compete with the requested real path; AI, navigation, steering and physics all tick normally. */
    private static final class Walker extends CreatureEntity {
        Walker(net.minecraft.server.level.ServerLevel world) { this(world, Species.PEGOMASTAX); }
        Walker(net.minecraft.server.level.ServerLevel world, Species species) { super(ModContent.CREATURES.get(species).get(), world, species); }
        @Override protected void registerGoals() {}
    }
    /**
     * A grazer left alone in its feeding hours, living its real routine for twenty seconds. A recorded stag
     * walked for two minutes and a half without a pause; this one must have its head down most of the time,
     * take a few steps now and then, and never make a turn its body could not make.
     */
    static void grazing(GameTestHelper h) {
        floor(h);
        // Real grass: in this version it is not in the dirt tag, and a routine tested on bare dirt hid that.
        for (int x = 40; x < 90; x++) for (int z = 40; z < 90; z++) h.setBlock(x, 2, z, Blocks.GRASS_BLOCK);
        var mob = ModContent.CREATURES.get(Species.PARASAUR).get().create(h.getLevel(), EntitySpawnReason.COMMAND);
        // One known animal: the bouts of its routine come from its own identity.
        mob.setUUID(new UUID(0x5EEDL, 0xB0D1L));
        mob.initializeLevel(1); mob.setPersistenceRequired(); mob.getRandom().setSeed(0L);
        mob.setPos(h.absoluteVec(new Vec3(64.5, 3, 64.5))); mob.setYRot(0); mob.yBodyRot = 0;
        mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.wildlife().mind().restoreNeeds(0.05, 0.05, 0.05);
        h.getLevel().addFreshEntity(mob);
        GameTestCleanup.onFinish(h, mob::discard);
        int[] ticks = {0}, moving = {0}, head = {0}, feeding = {0};
        float[] yaw = {mob.getYRot()}, sharpest = {0};
        double[] at = {mob.getX(), mob.getZ()};
        h.onEachTick(() -> {
            ticks[0]++;
            if (Math.hypot(mob.getX() - at[0], mob.getZ() - at[1]) > 0.02) moving[0]++;
            if (mob.action() == BehaviorAction.GRAZE) head[0]++;
            if (mob.behavior() == BehaviorState.FORAGE) feeding[0]++;
            sharpest[0] = Math.max(sharpest[0], Math.abs(net.minecraft.util.Mth.wrapDegrees(mob.getYRot() - yaw[0])));
            at[0] = mob.getX(); at[1] = mob.getZ(); yaw[0] = mob.getYRot();
        });
        h.runAfterDelay(420, () -> {
            String seen = "feeding " + feeding[0] + " head down " + head[0] + " moving " + moving[0] + " of " + ticks[0] + " ticks";
            h.assertTrue(feeding[0] >= ticks[0] * 0.75, "A grazer on grass in its feeding hours was not feeding: " + seen);
            h.assertTrue(head[0] >= ticks[0] * 0.45, "A feeding grazer did not keep its head down: " + seen);
            h.assertTrue(moving[0] <= ticks[0] * 0.35, "A feeding grazer walked like a patrol: " + seen);
            h.assertTrue(sharpest[0] <= mob.turnRate(false) * 1.05f + 0.01f,
                    "A calm animal turned " + sharpest[0] + " degrees in a tick; its body allows " + mob.turnRate(false));
            h.succeed();
        });
    }
    /**
     * A big body has weight. A Triceratops sent to a point behind it turns about on the spot at the rate its
     * bulk allows, gathers pace over many ticks instead of one, and runs its pace out when the way ends.
     */
    static void weight(GameTestHelper h) {
        floor(h);
        var mob = new Walker(h.getLevel(), Species.TRICERATOPS); mob.initializeLevel(1); mob.setPersistenceRequired();
        Vec3 start = h.absoluteVec(new Vec3(64.5, 3, 64.5)), goal = start.add(0, 0, -24);
        mob.setPos(start); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.setYRot(0); mob.yBodyRot = 0; mob.setAction(BehaviorAction.WALK);
        h.getLevel().addFreshEntity(mob); GameTestCleanup.onFinish(h, mob::discard);
        h.assertTrue(mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 0, mob.wanderModifier()), "Weight fixture has no real path");
        double bulk = mob.bulk();
        float rate = mob.turnRate(false);
        int brake = dev.nez.arksurvivalreturns.feature.creature.Inertia.brakeTicks(bulk);
        // tick counters: now, first step, about-face done, stop ordered; speeds: fastest, three ticks into the walk, two ticks after the stop
        int[] now = {0}, stepped = {-1}, faced = {-1}, stopped = {-1}, rested = {-1};
        double[] at = {mob.getX(), mob.getZ()}, fastest = {0}, early = {-1}, coast = {-1}, ran = {0};
        float[] yaw = {mob.getYRot()}, sharpest = {0};
        h.onEachTick(() -> {
            now[0]++;
            double speed = Math.hypot(mob.getX() - at[0], mob.getZ() - at[1]);
            sharpest[0] = Math.max(sharpest[0], Math.abs(net.minecraft.util.Mth.wrapDegrees(mob.getYRot() - yaw[0])));
            if (faced[0] < 0 && Math.abs(net.minecraft.util.Mth.wrapDegrees(mob.getYRot() - 180)) < 20) faced[0] = now[0];
            if (stepped[0] < 0 && speed > 0.01) stepped[0] = now[0];
            if (stepped[0] > 0 && now[0] == stepped[0] + 3) early[0] = speed;
            if (stopped[0] < 0) fastest[0] = Math.max(fastest[0], speed);
            // Well under way and still far from the goal: the path is taken away.
            if (stopped[0] < 0 && stepped[0] > 0 && now[0] > stepped[0] + 60 && mob.position().distanceToSqr(goal) > 36) {
                mob.getNavigation().stop();
                stopped[0] = now[0];
            } else if (stopped[0] > 0) {
                ran[0] += speed;
                if (now[0] == stopped[0] + 2) coast[0] = speed;
                if (rested[0] < 0 && speed < 0.002) rested[0] = now[0];
            }
            at[0] = mob.getX(); at[1] = mob.getZ(); yaw[0] = mob.getYRot();
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(faced[0] > 0 && stepped[0] > 0 && stopped[0] > 0,
                    "The Triceratops never turned about, walked and was stopped: faced " + faced[0] + " stepped " + stepped[0] + " stopped " + stopped[0]);
            h.assertTrue(sharpest[0] <= rate * 1.05f + 0.01f, "Turned " + sharpest[0] + " degrees in a tick; its bulk allows " + rate);
            h.assertTrue(faced[0] >= 160 / rate, "An about-face took " + faced[0] + " ticks: quicker than its turn rate of " + rate + " a tick");
            h.assertTrue(early[0] >= 0 && early[0] < fastest[0] * 0.6, "Full pace three ticks after a standstill: " + early[0] + " of " + fastest[0]);
            h.assertTrue(coast[0] > 0.01, "The body stopped dead when its path ended: " + coast[0]);
            h.assertTrue(ran[0] > 0.1 && ran[0] < 3, "The pace ran out over " + ran[0] + " blocks");
            h.assertTrue(rested[0] > 0 && rested[0] <= stopped[0] + brake + 15, "Still moving " + (rested[0] - stopped[0]) + " ticks after the stop");
            h.succeed();
        });
    }
    static void turning(GameTestHelper h) {
        floor(h);
        var mob = new Walker(h.getLevel()); mob.initializeLevel(1); mob.setPersistenceRequired();
        Vec3 start = h.absoluteVec(new Vec3(64.5, 3, 64.5)), goal = start.add(0, 0, -12);
        mob.setPos(start); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.setYRot(0); mob.yBodyRot = 0; mob.setAction(BehaviorAction.WALK);
        h.getLevel().addFreshEntity(mob); GameTestCleanup.onFinish(h, mob::discard);
        h.assertTrue(mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 0, mob.wanderModifier()), "Turn fixture has no real path");
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        int[] consecutive = {0}, longest = {0}; boolean[] pivoted = {false};
        h.onEachTick(() -> {
            if (mob.isPivoting()) {
                pivoted[0] = true; longest[0] = Math.max(longest[0], ++consecutive[0]);
                h.assertTrue(mob.action() == BehaviorAction.TURN, "A pivoting animal still advertised WALK");
            } else consecutive[0] = 0;
        });
        h.runAfterDelay(180, () -> {
            h.assertTrue(pivoted[0], "Reverse path did not exercise a pivot");
            h.assertTrue(longest[0] < 20, "A small animal spent a second turning on the spot: " + longest[0]);
            h.assertTrue(mob.position().distanceToSqr(goal) < 4, "Reverse path did not produce actual forward travel: " + mob.position());
            h.assertTrue(mob.action() == BehaviorAction.WALK, "TURN did not restore the requested gait after alignment");
            noChunkLoads.run();
            h.succeed();
        });
    }
    static void drinking(GameTestHelper h) {
        floor(h);
        // A nearer enclosed source is unusable; the single exposed source must be found and reached.
        h.setBlock(74, 2, 64, Blocks.WATER);
        for (int x = 72; x <= 76; x++) for (int z = 62; z <= 66; z++) for (int y = 3; y <= 9; y++)
            if (x == 72 || x == 76 || z == 62 || z == 66) h.setBlock(x, y, z, Blocks.STONE);
        h.setBlock(81, 2, 64, Blocks.WATER);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 3, 64.5));
        mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.wildlife().mind().restoreNeeds(0.1, 0.9, 0.1);
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        Vec3 start = mob.position(); boolean[] drank = {false};
        h.onEachTick(() -> {
            if (mob.behavior() == BehaviorState.DRINK) {
                drank[0] = true;
                h.assertTrue(mob.position().distanceToSqr(start) > 64, "Animal drank through the nearer enclosure");
            }
            h.assertTrue(mob.wildlife().mind().recovery() == 0, "Water search failures abandoned a chase that never existed");
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(drank[0] && mob.wildlife().mind().thirst() < 0.5,
                    "Actual wildlife never reached and used the exposed water: " + mob.position() + " " + mob.behavior()
                            + " thirst=" + mob.wildlife().mind().thirst());
            noChunkLoads.run();
            h.succeed();
        });
    }
    static void pursuit(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.CARNOTAURUS, new Vec3(64.5, 3, 64.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); player.setHealth(1024);
        player.setPos(h.absoluteVec(new Vec3(64.5, 3, 73.5))); h.getLevel().addFreshEntity(player);
        GameTestCleanup.onFinish(h, player::discard);
        Vec3 start = mob.position();
        h.runAfterDelay(260, () -> {
            h.assertTrue(mob.position().distanceToSqr(start) > 4, "A wide pursuer never moved toward its intruder");
            h.assertTrue(player.getHealth() < 1024, "Wide-body navigation stopped outside actual melee reach");
            h.succeed();
        });
    }
    /** Trunk positions two blocks apart around a clearing ten blocks across: nothing three blocks wide walks in. */
    private static java.util.List<BlockPos> ring() {
        var trunks = new java.util.ArrayList<BlockPos>();
        for (int x = 59; x <= 69; x += 2) { trunks.add(new BlockPos(x, 3, 69)); trunks.add(new BlockPos(x, 3, 79)); }
        for (int z = 71; z <= 77; z += 2) { trunks.add(new BlockPos(59, 3, z)); trunks.add(new BlockPos(69, 3, z)); }
        return trunks;
    }
    private static net.minecraft.world.entity.player.Player intruder(GameTestHelper h, Vec3 relative) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); player.setHealth(1024);
        player.setPos(h.absoluteVec(relative)); h.getLevel().addFreshEntity(player);
        GameTestCleanup.onFinish(h, player::discard);
        return player;
    }
    /** The recorded failure: a Carnotaurus two and a half blocks from a player it could not reach past a spruce. */
    static void forest(GameTestHelper h) {
        floor(h);
        var trunks = ring();
        for (var base : trunks) {
            for (int y = 3; y <= 9; y++) h.setBlock(base.getX(), y, base.getZ(), Blocks.SPRUCE_LOG);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 8; y <= 10; y++) {
                var leaf = new BlockPos(base.getX() + dx, y, base.getZ() + dz);
                if (h.getBlockState(leaf).isAir()) h.setBlock(leaf, Blocks.SPRUCE_LEAVES);
            }
        }
        var mob = wild(h, Species.CARNOTAURUS, new Vec3(64.5, 3, 65.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        var player = intruder(h, new Vec3(64.5, 3, 74.5));
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        h.runAfterDelay(400, () -> {
            long felled = trunks.stream().filter(base -> !h.getBlockState(base).is(net.minecraft.tags.BlockTags.LOGS)).count();
            long saplings = trunks.stream().filter(base -> h.getBlockState(base).is(Blocks.SPRUCE_SAPLING)).count();
            h.assertTrue(felled > 0, "A large carnivore in pursuit left every trunk of a natural tree line standing");
            h.assertTrue(saplings > 0, "A felled rooted trunk left no sapling");
            h.assertTrue(player.getHealth() < 1024, "A large carnivore never reached the intruder behind the trees: "
                    + mob.position() + " " + mob.behavior() + " felled=" + felled);
            noChunkLoads.run();
            h.succeed();
        });
    }
    /** The same clearing behind stacked logs: no leaves grow on them, so they are a wall and stay one. */
    static void palisade(GameTestHelper h) {
        floor(h);
        var trunks = ring();
        for (var base : trunks) for (int y = 3; y <= 9; y++) h.setBlock(base.getX(), y, base.getZ(), Blocks.OAK_LOG);
        var mob = wild(h, Species.CARNOTAURUS, new Vec3(64.5, 3, 65.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        var player = intruder(h, new Vec3(64.5, 3, 74.5));
        boolean[] pursued = {false};
        h.onEachTick(() -> { if (mob.behavior().combat()) pursued[0] = true; });
        h.runAfterDelay(300, () -> {
            h.assertTrue(pursued[0], "Log wall fixture never provoked a pursuit");
            for (var base : trunks) for (int y = 3; y <= 9; y++)
                h.assertTrue(h.getBlockState(base.atY(y)).is(Blocks.OAK_LOG), "A pursuer broke a log wall at " + base.atY(y));
            h.assertTrue(player.getHealth() == 1024, "A strike landed across a log wall");
            h.succeed();
        });
    }
    /** The recorded failure: every point twenty blocks away is much higher, and a timid animal stood fleeing for minutes. */
    static void slope(GameTestHelper h) {
        floor(h);
        for (int x = 34; x <= 94; x++) for (int z = 34; z <= 94; z++) {
            double distance = Math.hypot(x + 0.5 - 64.5, z + 0.5 - 64.5);
            if (distance > 9.5 && distance <= 30) for (int y = 3; y <= 11; y++) h.setBlock(x, y, z, Blocks.DIRT);
        }
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 3, 64.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        var player = intruder(h, new Vec3(64.5, 3, 61.5));
        Vec3 start = mob.position();
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        boolean[] fled = {false};
        h.onEachTick(() -> { if (mob.behavior() == BehaviorState.FLEE) fled[0] = true; });
        h.runAfterDelay(160, () -> {
            h.assertTrue(fled[0], "Slope fixture never frightened the animal");
            h.assertTrue(mob.position().distanceToSqr(start) > 16 && mob.distanceToSqr(player) > 36,
                    "A frightened animal on a ledge found nowhere to run: " + mob.position() + " " + mob.behavior());
            noChunkLoads.run();
            h.succeed();
        });
    }
    /** The recorded failure: a bank just past the home range, and an animal that turned back at the line every second. */
    static void farBank(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(20.5, 3, 64.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        int leash = dev.nez.arksurvivalreturns.feature.land.LandWildlife.leash(Species.PEGOMASTAX);
        mob.wildlife().home();
        h.assertTrue(leash <= 64, "Water fixture needs a home range that fits the test floor: " + leash);
        // Two blocks inside the range, with the only water eleven blocks farther out.
        int reach = 20 + leash - 2;
        Vec3 start = h.absoluteVec(new Vec3(reach + 0.5, 3, 64.5));
        mob.setPos(start.x, start.y, start.z);
        h.setBlock(reach + 11, 2, 64, Blocks.WATER);
        mob.wildlife().mind().restoreNeeds(0.1, 0.9, 0.1);
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        boolean[] drank = {false}, returning = {false};
        h.onEachTick(() -> {
            if (mob.behavior() == BehaviorState.DRINK) drank[0] = true;
            if (drank[0] && mob.behavior() == BehaviorState.RETURN_HOME) returning[0] = true;
        });
        h.runAfterDelay(460, () -> {
            h.assertTrue(drank[0], "An animal never reached a bank just past its home range: " + mob.position() + " " + mob.behavior());
            h.assertTrue(returning[0], "An animal that drank past its home range did not start for home: " + GameTestCleanup.describe(mob));
            noChunkLoads.run();
            h.succeed();
        });
    }
    /**
     * The recorded failure on open plains: every path of a Giganotosaurus began half its body to one side, so on a
     * straight chase it veered off the line to its prey, turned away and lost sight of it.
     */
    static void giantPath(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.GIGANOTOSAURUS, new Vec3(64.5, 3, 88.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        var player = intruder(h, new Vec3(64.5, 3, 64.5));
        float toward = (float) (Math.atan2(-(player.getX() - mob.getX()), player.getZ() - mob.getZ()) * (180 / Math.PI));
        mob.setYRot(toward); mob.yBodyRot = toward; mob.yHeadRot = toward;
        // The structure may be rotated: measure drift across the start-to-prey line, whichever axis it runs along.
        Vec3 start = mob.position(), along = player.position().subtract(start).multiply(1, 0, 1).normalize();
        // A sated giant in daylight only warns; a blow from the intruder sends it after them at any hour.
        h.runAfterDelay(5, () -> mob.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(player), 1));
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        double[] drift = {0};
        int[] lostSight = {0};
        boolean[] pursuing = {false};
        h.onEachTick(() -> {
            if (mob.behavior().combat()) pursuing[0] = true;
            if (!pursuing[0] || player.getHealth() < 1024) return;
            if (mob.wildlife().mind().reason() == WildlifeMind.Reason.LOST_SIGHT) lostSight[0]++;
            Vec3 off = mob.position().subtract(start);
            drift[0] = Math.max(drift[0], Math.abs(off.x * along.z - off.z * along.x));
        });
        h.runAfterDelay(400, () -> {
            h.assertTrue(pursuing[0], "Giant path fixture never provoked a pursuit");
            h.assertTrue(player.getHealth() < 1024, "A pursuing giant never reached its intruder: " + mob.position() + " " + mob.behavior());
            h.assertTrue(drift[0] < 2.5, "A pursuing giant veered " + String.format("%.1f", drift[0]) + " blocks off the straight line to its prey");
            h.assertTrue(lostSight[0] == 0, "A pursuing giant lost sight of the intruder in the open on " + lostSight[0] + " ticks");
            noChunkLoads.run();
            h.succeed();
        });
    }
    /** The recorded failure: water eight blocks below the animal, a walkable slope down to it, and no attempt to go. */
    static void downhill(GameTestHelper h) {
        floor(h);
        for (int x = 60; x <= 69; x++) for (int z = 60; z <= 69; z++) for (int y = 3; y <= 9; y++) h.setBlock(x, y, z, Blocks.DIRT);
        for (int step = 1; step <= 6; step++) for (int z = 62; z <= 66; z++) for (int y = 3; y <= 9 - step; y++)
            h.setBlock(69 + step, y, z, Blocks.DIRT);
        h.setBlock(80, 2, 64, Blocks.WATER);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 10, 64.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.wildlife().mind().restoreNeeds(0.1, 0.9, 0.1);
        var noChunkLoads = NavigationGameTests.watchChunkLoads(h);
        boolean[] drank = {false};
        h.onEachTick(() -> { if (mob.behavior() == BehaviorState.DRINK) drank[0] = true; });
        h.runAfterDelay(400, () -> {
            h.assertTrue(drank[0], "An animal on high ground never went down to the water below: " + mob.position() + " " + mob.behavior());
            noChunkLoads.run();
            h.succeed();
        });
    }
    /**
     * The recorded failure: the body stops a step short of the bank it chose, in the next block, and from there
     * the water is one block out of reach. The only bank here is three blocks from the water, over planks.
     */
    static void arrival(GameTestHelper h) {
        floor(h);
        for (int x = 77; x <= 83; x++) for (int z = 61; z <= 67; z++)
            if (x != 83 || z != 64) h.setBlock(x, 2, z, Blocks.OAK_PLANKS);
        h.setBlock(80, 2, 64, Blocks.WATER);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(84.1, 3, 64.5)); mob.setNoAi(true); mob.setOnGround(true);
        mob.wildlife().mind().restoreNeeds(0.1, 0.9, 0.1);
        for (int i = 0; i < 6; i++) mob.wildlife().think();
        h.assertTrue(mob.behavior() == BehaviorState.DRINK,
                "An animal a step from its chosen bank kept looking for water: " + mob.behavior() + " thirst=" + mob.wildlife().mind().thirst());
        h.succeed();
    }
    /** No water anywhere: three short sweeps with a walk between them, then the animal makes do instead of searching without end. */
    static void dryRange(GameTestHelper h) {
        floor(h);
        var mob = wild(h, Species.PEGOMASTAX, new Vec3(64.5, 3, 64.5)); mob.setOnGround(true); mob.setDeltaMovement(0, -0.08, 0);
        mob.wildlife().mind().restoreNeeds(0.1, 0.9, 0.1);
        Vec3 start = mob.position();
        int[] seeking = {0};
        double[] farthest = {0};
        h.onEachTick(() -> {
            if (mob.behavior() != BehaviorState.SEEK_WATER) return;
            seeking[0]++;
            farthest[0] = Math.max(farthest[0], mob.position().distanceTo(start));
        });
        h.runAfterDelay(900, () -> {
            h.assertTrue(seeking[0] > 0, "Dry range fixture never made the animal look for water");
            h.assertTrue(farthest[0] > 3, "A thirsty animal never left the spot between its sweeps: " + farthest[0]);
            h.assertTrue(mob.wildlife().mind().thirst() < 0.6 && mob.behavior() != BehaviorState.SEEK_WATER,
                    "With no water in reach the search never ended: thirst=" + mob.wildlife().mind().thirst() + " " + mob.behavior()
                            + " after " + seeking[0] + " ticks");
            h.succeed();
        });
    }
    private WildlifeRegressionGameTests() {}
}
