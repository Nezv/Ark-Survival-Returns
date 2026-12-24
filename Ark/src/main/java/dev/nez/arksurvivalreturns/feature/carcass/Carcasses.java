package dev.nez.arksurvivalreturns.feature.carcass;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import dev.nez.arksurvivalreturns.ArkSurvivalReturns;
import dev.nez.arksurvivalreturns.registry.ModContent;
import dev.nez.arksurvivalreturns.feature.creature.CreatureEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

/**
 * Carcasses: the body a wild animal leaves when another wild animal kills it. It is the dead
 * {@link CreatureEntity} itself, flagged {@link CreatureEntity#isCarcass()}, holding as much food as its
 * species' base health. Hunters eat it through this class; a player takes what is left by right-clicking or
 * hitting it. It goes when it is eaten up, taken, or older than {@code carcass.lifetimeMinutes}.
 *
 * <p>A carcass is not alive ({@code isAlive()} is false), so it is no target and no part of the wildlife:
 * code that wants one asks here. Everything but {@link #is} works on the server only.
 */
@EventBusSubscriber(modid = ArkSurvivalReturns.MOD_ID)
public final class Carcasses {
    /** The carcasses in the loaded land of each level. */
    private static final Map<ServerLevel, Set<CreatureEntity>> INDEX = new HashMap<>();

    /** Whether this entity is a carcass still in the world. Works on both sides. */
    public static boolean is(@Nullable Entity entity) {
        return entity instanceof CreatureEntity creature && creature.isCarcass() && !creature.isRemoved();
    }

    /** Food units left on a carcass; 0 for anything that is not one. */
    public static double food(CreatureEntity creature) {
        return is(creature) ? creature.carcassFood() : 0;
    }

    /**
     * Takes a bite out of a carcass; one eaten up is removed at once.
     *
     * @param units food units wanted
     * @return the units really eaten: no more than were left, 0 if this is no carcass
     */
    public static double eat(CreatureEntity carcass, double units) {
        if (!(carcass.level() instanceof ServerLevel) || !is(carcass)) return 0;
        double eaten = CarcassRules.eaten(carcass.carcassFood(), units);
        carcass.setCarcassFood(carcass.carcassFood() - eaten);
        if (carcass.carcassFood() <= 0) carcass.discard();
        return eaten;
    }

    /**
     * The carcass with food on it nearest to a point, or null if none lies within the radius. Reads the level's
     * index of loaded carcasses; no entity search.
     */
    public static @Nullable CreatureEntity nearest(ServerLevel level, Vec3 point, double radius) {
        var carcasses = INDEX.get(level);
        if (carcasses == null) return null;
        CreatureEntity found = null;
        double best = radius * radius;
        for (CreatureEntity carcass : carcasses) {
            if (!is(carcass) || carcass.carcassFood() <= 0) continue;
            double distance = carcass.position().distanceToSqr(point);
            if (distance <= best) {
                best = distance;
                found = carcass;
            }
        }
        return found;
    }

    /** Enters a carcass into its level's index; called when an animal dies into one. */
    public static void index(CreatureEntity carcass) {
        if (carcass.level() instanceof ServerLevel level)
            INDEX.computeIfAbsent(level, key -> new LinkedHashSet<>()).add(carcass);
    }

    /**
     * A player takes what is left: the species' loot, rolled with the player as the one who cut it, by the share
     * of food still on the body and halved without a knife or an axe in hand. The carcass is gone.
     */
    public static void claim(CreatureEntity carcass, Player player) {
        if (!(carcass.level() instanceof ServerLevel level) || !is(carcass) || player.isSpectator()) return;
        double share = CarcassRules.share(carcass.carcassFood(), CarcassRules.startFood(carcass.species().health));
        ItemStack held = player.getMainHandItem();
        boolean bladed = held.is(ItemTags.AXES) || held.is(ModContent.FLINT_KNIFE.get());
        var table = carcass.getLootTable();
        carcass.setCarcassFood(0);
        if (table.isPresent() && level.getGameRules().get(GameRules.MOB_DROPS)) {
            carcass.setLastHurtByPlayer(player, 100);
            carcass.dropFromLootTable(level, level.damageSources().playerAttack(player), true, table.get(), stack -> {
                int count = CarcassRules.lootCount(stack.getCount(), share, bladed);
                if (count <= 0) return;
                // At the player's feet: the middle of a large body is out of reach of the pickup.
                var drop = new ItemEntity(level, player.getX(), player.getY() + 0.25, player.getZ(), stack.copyWithCount(count), 0, 0, 0);
                drop.setNoPickUpDelay();
                level.addFreshEntity(drop);
            });
        }
        if (player instanceof ServerPlayer) player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        carcass.discard();
    }

    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CreatureEntity creature && creature.isCarcass()) index(creature);
    }

    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        var carcasses = event.getLevel() instanceof ServerLevel level ? INDEX.get(level) : null;
        if (carcasses != null && event.getEntity() instanceof CreatureEntity creature) carcasses.remove(creature);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { INDEX.clear(); }

    private Carcasses() {}
}
