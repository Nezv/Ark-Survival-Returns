package dev.nez.arksurvivalreturns.feature.station;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import dev.nez.arksurvivalreturns.feature.inventory.SidePockets;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Component-aware matching shared by the server and the client's affordability preview. A craft pays from everything
 * the player carries apart from the worn gear: the inventory's 36 slots, then the six side pockets.
 */
public record WorkstationInventory(List<ItemStack> stacks, List<String> selectors, int[] available, int[] cost, boolean[][] matches) {
    /** Each item or tag named by a cost, looked up once. Tag membership is still asked of the stack, so reloads count. */
    private static final Map<String, Predicate<ItemStack>> SELECTORS = new ConcurrentHashMap<>();
    private static Predicate<ItemStack> selector(String selector) { return SELECTORS.computeIfAbsent(selector, WorkstationInventory::resolve); }
    private static Predicate<ItemStack> resolve(String selector) {
        if (selector.equals("minecraft:water_bottle")) return stack -> {
            var contents = stack.get(DataComponents.POTION_CONTENTS);
            return stack.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
        };
        if (selector.startsWith("#")) {
            var tag = TagKey.create(Registries.ITEM, Identifier.parse(selector.substring(1)));
            return stack -> stack.is(tag);
        }
        var id = Identifier.tryParse(selector);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return stack -> false;
        var item = BuiltInRegistries.ITEM.getValue(id);
        return stack -> stack.is(item);
    }
    public static boolean matches(ItemStack stack, String selector) { return !stack.isEmpty() && selector(selector).test(stack); }
    /** The live stacks a craft can pay from, in payment slot order. */
    public static List<ItemStack> carried(Player player) {
        List<ItemStack> out = new ArrayList<>(player.getInventory().getNonEquipmentItems());
        out.addAll(SidePockets.of(player).stacks());
        return out;
    }
    /** All that the matching above can see of these stacks: equal fingerprints give equal answers. */
    public static int[] fingerprint(List<ItemStack> stacks) {
        int[] out = new int[stacks.size() * 3];
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStack stack = stacks.get(slot);
            if (stack.isEmpty()) continue;
            out[slot * 3] = BuiltInRegistries.ITEM.getId(stack.getItem());
            out[slot * 3 + 1] = stack.getCount();
            out[slot * 3 + 2] = matches(stack, "minecraft:water_bottle") ? 1 : 0;
        }
        return out;
    }
    public static int count(List<ItemStack> stacks, String selector) {
        var wanted = selector(selector);
        int count = 0;
        for (ItemStack stack : stacks) if (!stack.isEmpty() && wanted.test(stack)) count += stack.getCount();
        return count;
    }
    /** How many times these stacks pay the price, without copying them. */
    public static int maxCrafts(List<ItemStack> stacks, Map<String, Integer> price) { return of(stacks, price).maxCrafts(); }
    public static WorkstationInventory read(Player player, Map<String, Integer> price) {
        return of(carried(player).stream().map(ItemStack::copy).toList(), price);
    }
    private static WorkstationInventory of(List<ItemStack> stacks, Map<String, Integer> price) {
        int size = stacks.size(); int[] available = new int[size];
        for (int slot = 0; slot < size; slot++) available[slot] = stacks.get(slot).getCount();
        var selectors = new ArrayList<>(price.keySet()); int[] cost = new int[selectors.size()]; boolean[][] matches = new boolean[cost.length][size];
        for (int r = 0; r < cost.length; r++) {
            cost[r] = price.get(selectors.get(r));
            var wanted = selector(selectors.get(r));
            for (int slot = 0; slot < size; slot++) matches[r][slot] = !stacks.get(slot).isEmpty() && wanted.test(stacks.get(slot));
        }
        return new WorkstationInventory(stacks, selectors, available, cost, matches);
    }
    public int maxCrafts() { return WorkstationPayment.maxCrafts(available, cost, matches); }
    public WorkstationPayment.Plan plan(int times) { return WorkstationPayment.plan(available, cost, matches, times); }
    public ItemStack allocated(WorkstationPayment.Plan plan, String selector) {
        int r = selectors.indexOf(selector); if (r < 0) return ItemStack.EMPTY;
        for (int s = 0; s < stacks.size(); s++) if (plan.allocation()[r][s] > 0) return stacks.get(s);
        return ItemStack.EMPTY;
    }
    public boolean consume(Player player, WorkstationPayment.Plan plan) {
        // Check every snapshot before consuming any slot. The packet handler runs on the server thread.
        List<ItemStack> live = carried(player);
        if (live.size() != stacks.size()) return false;
        for (int s = 0; s < stacks.size(); s++) if (!ItemStack.matches(stacks.get(s), live.get(s))) return false;
        Inventory inventory = player.getInventory();
        int main = inventory.getNonEquipmentItems().size();
        SidePockets pockets = SidePockets.of(player);
        for (int s = 0; s < stacks.size(); s++) {
            if (plan.consumed()[s] <= 0) continue;
            if (s < main) inventory.removeItem(s, plan.consumed()[s]);
            else pockets.take(s - main, plan.consumed()[s]);
        }
        inventory.setChanged(); return true;
    }
}
