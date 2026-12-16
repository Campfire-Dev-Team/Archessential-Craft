package io.github.SanWhite0.archessential.alchemy;

import com.google.gson.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.CraftingHelper;
import java.util.*;

public final class AlchemyRecipe implements Recipe<SimpleContainer> {
    public record Input(Ingredient ingredient, int count) {}
    public final ResourceLocation id;
    public final String station, raw;
    public final List<Input> inputs;
    public final List<ItemStack> outputs;
    public final int[] aspects;
    public final int mana, power, duration;
    public final Ingredient catalyst;
    public final boolean consumeCatalyst;

    public AlchemyRecipe(ResourceLocation id, JsonObject json) {
        this.id = id;
        raw = json.toString();
        station = GsonHelper.getAsString(json, "station");
        if (!station.equals("furnace") && !station.equals("mixer")) throw new JsonParseException("Unknown station");
        List<Input> ingredients = new ArrayList<>();
        int[] bottled = new int[7];
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "ingredients")) {
            JsonObject input = element.getAsJsonObject();
            if (input.has("essence")) {
                String name=GsonHelper.getAsString(input,"essence");
                int index=Arrays.asList(Essences.NAMES).indexOf(name);
                if(index<0) throw new JsonParseException("Unknown bottled essence: "+name);
                bottled[index]=Math.addExact(bottled[index],positive(input,"count",1,16000));
            } else ingredients.add(new Input(Ingredient.fromJson(input.get("ingredient")), positive(input, "count", 1, 64)));
        }
        if (ingredients.size() > 12 || (ingredients.isEmpty() && Arrays.stream(bottled).allMatch(n -> n==0))) throw new JsonParseException("Expected 1..12 ingredients");
        inputs = List.copyOf(ingredients);
        List<ItemStack> results = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "results")) {
            ItemStack stack = CraftingHelper.getItemStack(element.getAsJsonObject(), true);
            if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) throw new JsonParseException("Invalid result stack");
            results.add(AlchemyEffects.normalized(stack));
        }
        if (results.isEmpty() || results.size() > 4) throw new JsonParseException("Expected 1..4 outputs");
        outputs = List.copyOf(results);
        aspects = json.has("aspects") ? Essences.read(json.getAsJsonObject("aspects")) : new int[7];
        for(int i=0;i<7;i++) aspects[i]=Math.addExact(aspects[i],bottled[i]);
        mana = bounded(json, "mana_cost", 0, 0, 30000);
        power = bounded(json, "power_per_tick", 0, 0, 100);
        duration = positive(json, "duration", 100, 30000);
        catalyst = json.has("catalyst") ? Ingredient.fromJson(json.get("catalyst")) : Ingredient.EMPTY;
        consumeCatalyst = GsonHelper.getAsBoolean(json, "consume_catalyst", false);
    }
    private static int positive(JsonObject j, String key, int def, int max) { return bounded(j, key, def, 1, max); }
    private static int bounded(JsonObject j, String key, int def, int min, int max) {
        int value = GsonHelper.getAsInt(j, key, def);
        if (value < min || value > max) throw new JsonParseException("Invalid " + key);
        return value;
    }
    /** Small maximum-flow allocation handles overlapping ingredients in bounded time. */
    public int[] consumption(List<ItemStack> stacks) {
        int count=stacks.size(), base=count+1;
        int sink = base + inputs.size(), size = sink + 1, demand = 0, flow = 0;
        int[][] remaining = new int[size][size];
        for (int slot = 0; slot < count; slot++) {
            remaining[0][slot+1] = stacks.get(slot).getCount();
            for (int i = 0; i < inputs.size(); i++)
                if (inputs.get(i).ingredient().test(stacks.get(slot))) remaining[slot+1][base+i] = 384;
        }
        for (int i = 0; i < inputs.size(); i++) { remaining[base+i][sink] = inputs.get(i).count(); demand += inputs.get(i).count(); }
        while (true) {
            int[] previous = new int[size]; Arrays.fill(previous, -1); previous[0] = 0;
            ArrayDeque<Integer> queue = new ArrayDeque<>(); queue.add(0);
            while (!queue.isEmpty() && previous[sink] < 0) {
                int from = queue.remove();
                for (int to = 0; to < size; to++) if (previous[to] < 0 && remaining[from][to] > 0) {
                    previous[to] = from; queue.add(to);
                }
            }
            if (previous[sink] < 0) break;
            int n = 384;
            for (int at = sink; at != 0; at = previous[at]) n = Math.min(n,remaining[previous[at]][at]);
            for (int at = sink; at != 0; at = previous[at]) { remaining[previous[at]][at] -= n; remaining[at][previous[at]] += n; }
            flow += n;
        }
        if (flow != demand) return null;
        int[] used = new int[count];
        for (int i = 0; i < count; i++) used[i] = stacks.get(i).getCount() - remaining[0][i+1];
        return used;
    }
    @Override public boolean matches(SimpleContainer c, Level level) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < 12; i++) stacks.add(i < c.getContainerSize() ? c.getItem(i) : ItemStack.EMPTY);
        int[] use=consumption(stacks);
        return use != null && BottledIngredients.plan(stacks,use,aspects)!=null;
    }
    @Override public ItemStack assemble(SimpleContainer c, RegistryAccess access) { return outputs.get(0).copy(); }
    @Override public ItemStack getResultItem(RegistryAccess access) { return outputs.get(0).copy(); }
    @Override public boolean canCraftInDimensions(int w, int h) { return true; }
    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return AlchemyContent.RECIPE_SERIALIZER.get(); }
    @Override public RecipeType<?> getType() { return AlchemyContent.RECIPE_TYPE.get(); }
    public static final class Serializer implements RecipeSerializer<AlchemyRecipe> {
        @Override public AlchemyRecipe fromJson(ResourceLocation id, JsonObject json) { return new AlchemyRecipe(id, json); }
        @Override public AlchemyRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return fromJson(id, JsonParser.parseString(buf.readUtf(32767)).getAsJsonObject());
        }
        @Override public void toNetwork(FriendlyByteBuf buf, AlchemyRecipe recipe) { buf.writeUtf(recipe.raw, 32767); }
    }
}
