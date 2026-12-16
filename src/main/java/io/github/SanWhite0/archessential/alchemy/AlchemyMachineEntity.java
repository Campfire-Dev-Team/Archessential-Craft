package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.magic.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.items.*;
import org.jetbrains.annotations.Nullable;
import java.util.*;

public final class AlchemyMachineEntity extends BlockEntity implements MenuProvider {
    public static final int SLOTS = 22, FUEL = 6, BOTTLES = 7, OUT = 8, END_OUT = 12, ESSENCE = 12, CATALYST = 13;
    public static final int[] INPUTS={0,1,2,3,4,5,7,12,14,15,16,17};
    public static final int[] OUTPUTS={8,9,10,11,18,19,20,21};
    public static boolean isInput(int slot) { return java.util.Arrays.stream(INPUTS).anyMatch(i -> i==slot); }
    public static boolean isOutput(int slot) { return java.util.Arrays.stream(OUTPUTS).anyMatch(i -> i==slot); }
    public static final TagKey<Block> HEAT = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("archessential", "alchemical_heat_sources"));
    public final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (isOutput(slot)) return false;
            if (locked(slot)) return false;
            if (kind()==MachineKind.FURNACE || kind()==MachineKind.MIXER)
                return isInput(slot) || (slot==CATALYST && kind()==MachineKind.FURNACE);
            if (slot==0) return true;
            if (kind()==MachineKind.DISTILLER && slot==FUEL) return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING)>0;
            return kind()==MachineKind.DISTILLER && slot==BOTTLES && stack.is(Items.GLASS_BOTTLE);
        }
        @Override public int getSlotLimit(int slot) { return kind()==MachineKind.CRUCIBLE && slot==0 ? 1 : super.getSlotLimit(slot); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return locked(slot) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }
    };
    public final int[] aspects = new int[7];
    public int mana, progress, duration, burn, turbulence, selected = -1, status;
    public boolean enabled = true, licensed, drainAll;
    private Job job;
    private final Map<Direction, LazyOptional<IItemHandler>> sided = new EnumMap<>(Direction.class);
    private LazyOptional<IItemHandler> all = LazyOptional.of(() -> inventory);
    private LazyOptional<ManaPort> manaPort = LazyOptional.of(this::makeManaPort);

    private ManaPort makeManaPort() {
        return new ManaPort() {
            public int receive(int amount, boolean simulate) {
                if (amount <= 0 || level == null || level.isClientSide) return 0;
                int accepted = Math.min(amount, Math.max(0, capacity() - stored()));
                if (!simulate) { mana += accepted; setChanged(); }
                return accepted;
            }
            public int stored() { return mana + (job == null ? 0 : job.mana); }
            public int capacity() { return AlchemyConfig.MANA_CAPACITY.get(); }
        };
    }

    public AlchemyMachineEntity(BlockPos pos, BlockState state) {
        super(AlchemyContent.ENTITY.get(), pos, state);
        for (Direction side : Direction.values()) sided.put(side, LazyOptional.of(() -> new SidedInventory(side)));
    }
    public MachineKind kind() { return ((AlchemyMachineBlock)getBlockState().getBlock()).kind; }
    private boolean locked(int slot) { return job != null && (isInput(slot) || slot == CATALYST || job.use[slot] > 0); }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap == ManaPort.CAPABILITY && (kind() == MachineKind.FURNACE || kind() == MachineKind.MIXER)) return manaPort.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) return (side == null ? all : sided.get(side)).cast();
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() {
        super.invalidateCaps(); all.invalidate(); manaPort.invalidate(); sided.values().forEach(LazyOptional::invalidate);
    }
    @Override public void reviveCaps() {
        super.reviveCaps(); all = LazyOptional.of(() -> inventory);
        manaPort = LazyOptional.of(this::makeManaPort);
        for (Direction side : Direction.values()) sided.put(side, LazyOptional.of(() -> new SidedInventory(side)));
    }
    private final class SidedInventory implements IItemHandler {
        private final int[] slots;
        SidedInventory(Direction side) {
            slots = side == Direction.UP ? ((kind()==MachineKind.FURNACE || kind()==MachineKind.MIXER)?INPUTS:new int[]{0})
                    : side == Direction.DOWN ? (kind()==MachineKind.DISTILLER?java.util.stream.IntStream.concat(Arrays.stream(OUTPUTS),java.util.stream.IntStream.of(FUEL)).toArray():OUTPUTS) : new int[]{6,7,12,13};
        }
        @Override public int getSlots() { return slots.length; }
        @Override public ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(slots[slot]); }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slots[slot]); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return inventory.isItemValid(slots[slot], stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return inventory.insertItem(slots[slot], stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isOutput(slots[slot]) || (slots[slot]==FUEL && inventory.getStackInSlot(FUEL).is(Items.BUCKET)) ? inventory.extractItem(slots[slot], amount, simulate) : ItemStack.EMPTY;
        }
    }
    public static void tick(Level world, BlockPos pos, BlockState state, AlchemyMachineEntity machine) {
        machine.serverTick();
    }
    private void serverTick() {
        status = 0;
        if (burn > 0) burn--;
        if(kind()==MachineKind.DISTILLER) {
            for(int slot:new int[]{1,2,3,4,5,12,13,14,15,16,17}) {
                ItemStack legacy=inventory.getStackInSlot(slot);
                if(!legacy.isEmpty() && output(List.of(legacy.copy()))) inventory.setStackInSlot(slot,ItemStack.EMPTY);
            }
        }
        if (level.getGameTime() % 20 == 0 && kind() != MachineKind.CRUCIBLE && kind() != MachineKind.DISTILLER) {
            int ambient = ManaSystem.chunkMana(level, worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
            int max = Math.max(0, AlchemyConfig.MANA_CAPACITY.get() - (job == null ? 0 : job.mana));
            mana = Math.min(max, mana + Math.max(1, ambient / 100));
        }
        // Bottled essences are ingredients in the furnace/mixer, never an invisible input cache.
        if (kind()==MachineKind.FURNACE || kind()==MachineKind.MIXER) {
            for(int i=0;i<7;i++) if(aspects[i]>0 && output(List.of(Essences.residue(i,Math.min(16,aspects[i]))))) aspects[i]-=Math.min(16,aspects[i]);
        }
        if (drainAll && kind()==MachineKind.DISTILLER) exportBottle();
        if (kind() != MachineKind.CRUCIBLE && (!enabled || level.hasNeighborSignal(worldPosition))) {
            status = 1; updateActive(false); setChanged(); return;
        }
        if (!licensed && AlchemyConfig.REQUIRE_RESEARCH.get()) {
            status = 8; updateActive(false); return;
        }
        if (kind() == MachineKind.CRUCIBLE || kind() == MachineKind.DISTILLER) extract();
        else manufacture();
        updateActive(status == 2);
        if (level.getGameTime() % 20 == 0) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        setChanged();
    }
    private void updateActive(boolean active) {
        BlockState state = getBlockState();
        boolean filled = Arrays.stream(aspects).anyMatch(value -> value > 0);
        if (state.getValue(AlchemyMachineBlock.ACTIVE) != active || state.getValue(AlchemyMachineBlock.FILLED) != filled)
            level.setBlock(worldPosition, state.setValue(AlchemyMachineBlock.ACTIVE, active).setValue(AlchemyMachineBlock.FILLED, filled), 3);
    }

    public InteractionResult useCrucible(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.GLASS_BOTTLE)) {
            int type = largestAspect();
            if (type < 0) { player.displayClientMessage(Component.translatable("message.archessential.crucible_empty"),true); return InteractionResult.CONSUME; }
            int amount = Math.min(16,aspects[type]);
            ItemStack bottle = Essences.bottle(type,amount);
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (held.isEmpty()) player.setItemInHand(hand,bottle);
            else if (!player.getInventory().add(bottle)) player.drop(bottle,false);
            aspects[type] -= amount;
            player.displayClientMessage(Component.translatable("message.archessential.crucible_bottled",Essences.name(type),amount),true);
        } else if (held.isEmpty() && player.isShiftKeyDown()) {
            int slot=0;
            // Old saves may contain bottles or materials in slots the crucible no longer exposes.
            while(slot<SLOTS && inventory.getStackInSlot(slot).isEmpty()) slot++;
            ItemStack returned = slot<SLOTS ? inventory.extractItem(slot,64,false) : ItemStack.EMPTY;
            if (!returned.isEmpty() && !player.getInventory().add(returned)) player.drop(returned,false);
        } else if (!held.isEmpty() && ItemAspectData.forItem(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(held.getItem())).isPresent()) {
            if (!inventory.getStackInSlot(0).isEmpty()) { player.displayClientMessage(Component.translatable("message.archessential.crucible_busy"),true); return InteractionResult.CONSUME; }
            inventory.setStackInSlot(0,held.copyWithCount(1));
            if (!player.getAbilities().instabuild) held.shrink(1);
            player.displayClientMessage(Component.translatable("message.archessential.crucible_added"),true);
        } else {
            Component report = Component.translatable("message.archessential.crucible_hint");
            for (int i=0;i<7;i++) if(aspects[i]>0) report = report.copy().append(" · ").append(Essences.name(i)).append(" "+aspects[i]);
            player.displayClientMessage(report,true);
        }
        updateActive(status==2); setChanged(); return InteractionResult.CONSUME;
    }
    private void extract() {
        boolean crucible = kind() == MachineKind.CRUCIBLE;
        boolean heated = false, strong = false;
        if (crucible) {
            BlockState source = level.getBlockState(worldPosition.below());
            heated = source.is(HEAT) && (!source.hasProperty(BlockStateProperties.LIT) || source.getValue(BlockStateProperties.LIT));
            strong = heated && AlchemyConfig.HOT_SOURCES.get().contains(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(source.getBlock()).toString());
            turbulence = Math.max(0, turbulence + (strong && !inventory.getStackInSlot(0).isEmpty() ? 1 : -2));
            if (turbulence >= AlchemyConfig.TURBULENCE.get()) { accident(); return; }
        } else heated = burn > 0;
        ItemStack input = inventory.getStackInSlot(0);
        Optional<AspectVector> vector = input.isEmpty() ? Optional.empty() : ItemAspectData.forItem(
                net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(input.getItem()));
        if (vector.isEmpty() || vector.get().isEmpty()) { progress = 0; status = 3; return; }
        int[] result = Essences.values(vector.get());
        for (int i = 0; i < 7; i++) if (aspects[i] + result[i] > AlchemyConfig.CAPACITY.get()) { status = 4; return; }
        if (!crucible && !heated) {
            ItemStack fuel = inventory.getStackInSlot(FUEL);
            int value = ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
            ItemStack remainder = fuel.hasCraftingRemainingItem() ? fuel.getCraftingRemainingItem() : ItemStack.EMPTY;
            if (value > 0) {
                burn = value; fuel.shrink(1);
                if (fuel.isEmpty() && !remainder.isEmpty()) inventory.setStackInSlot(FUEL,remainder);
                heated = true;
            }
        }
        if (!heated) { status = 5; return; }
        duration = crucible ? AlchemyConfig.CRUCIBLE_TIME.get() : AlchemyConfig.DISTILLER_TIME.get();
        status = 2;
        if (++progress >= duration) {
            input.shrink(1);
            for (int i = 0; i < 7; i++) aspects[i] += result[i];
            progress = 0;
        }
    }
    private void accident() {
        turbulence = 0; progress = 0; status = 9;
        int i = largestAspect();
        if (i >= 0) aspects[i] = Math.max(0, aspects[i] - Math.min(4, aspects[i]));
        if (level instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, worldPosition.getX()+.5, worldPosition.getY()+1, worldPosition.getZ()+.5, 1, 0,0,0,0);
            server.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.BLOCKS, .35F, 1.5F);
            MobEffect[] effects = {MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.CONFUSION};
            // Exactly a 3 x 3 x 3 box centered on the crucible, with no block explosion.
            for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(1)))
                player.addEffect(new MobEffectInstance(effects[server.random.nextInt(effects.length)], 100));
        }
    }
    private List<ItemStack> inputs() {
        List<ItemStack> list = new ArrayList<>();
        for (int i : INPUTS) list.add(inventory.getStackInSlot(i));
        return list;
    }
    private void manufacture() {
        if (job == null) {
            String station = kind() == MachineKind.MIXER ? "mixer" : "furnace";
            for (AlchemyRecipe recipe : level.getRecipeManager().getAllRecipesFor(AlchemyContent.RECIPE_TYPE.get()).stream()
                    .sorted(Comparator.comparing(r -> r.id.toString())).toList()) {
                if (!recipe.station.equals(station)) continue;
                int[] consumed = recipe.consumption(inputs());
                if (consumed == null) continue;
                if (!recipe.catalyst.isEmpty() && !recipe.catalyst.test(inventory.getStackInSlot(CATALYST))) continue;
                int[] use = new int[SLOTS];
                for(int i=0;i<INPUTS.length;i++) use[INPUTS[i]]=consumed[i];
                if (recipe.consumeCatalyst) use[CATALYST] = 1;
                int[] cost = recipe.aspects.clone();
                int magic = recipe.mana;
                List<ItemStack> results = new ArrayList<>(recipe.outputs.stream().map(ItemStack::copy).toList());
                ItemStack catalyst = inventory.getStackInSlot(CATALYST);
                if (kind() == MachineKind.FURNACE && results.get(0).getItem() instanceof ElixirItem) {
                    if (catalyst.is(Items.SUGAR)) {
                        int bottleSlot = -1;
                        for (int i : INPUTS) if (inventory.getStackInSlot(i).is(Items.GLASS_BOTTLE)
                                && inventory.getStackInSlot(i).getCount() > use[i]) { bottleSlot=i; break; }
                        if (bottleSlot < 0) { status=3; continue; }
                        use[bottleSlot]++; use[CATALYST]=1; cost[5]+=4; magic+=10;
                        results.set(0,results.get(0).copyWithCount(results.get(0).getCount()*2));
                    } else if (catalyst.is(Items.REDSTONE) || catalyst.is(Items.GLOWSTONE_DUST)) {
                        boolean potency = catalyst.is(Items.GLOWSTONE_DUST);
                        use[CATALYST]=1; cost[6]+=potency?8:4; magic+=10;
                        results.set(0,ElixirFormulation.refine(results.get(0),potency));
                    }
                }
                if (mana < magic) { status = 6; continue; }
                int[] materialUse = new int[INPUTS.length];
                for(int i=0;i<INPUTS.length;i++) materialUse[i]=use[INPUTS[i]];
                var payment=BottledIngredients.plan(inputs(),materialUse,cost);
                if(payment==null) { status=6; continue; }
                for(int i=0;i<INPUTS.length;i++) use[INPUTS[i]]=payment.use()[i];
                results.addAll(payment.returns());
                if (!canOutput(results)) { status = 4; continue; }
                job = new Job(recipe.id.toString(), recipe.raw, new int[7], magic, recipe.power, recipe.duration, use, results);
                reserve(); break;
            }
            if (job == null && kind() == MachineKind.MIXER) {
                PotionMixing.Mix mix = PotionMixing.mix(inputs());
                int emptySlot=-1;
                if (mix != null) for(int i : INPUTS) if(inventory.getStackInSlot(i).is(Items.GLASS_BOTTLE)) { emptySlot=i; break; }
                if (mix != null && emptySlot>=0) {
                    List<ItemStack> results = new ArrayList<>();
                    results.add(mix.output());
                    int bottles = 0;
                    for (int i = 0; i < INPUTS.length; i++) if (mix.used()[i] > 0 && inventory.getStackInSlot(INPUTS[i]).getItem() instanceof PotionItem) bottles++;
                    results.add(new ItemStack(Items.GLASS_BOTTLE, bottles));
                    // The fresh output container occupies one bottle. Dragon's breath returns its own bottle.
                    for (int i = 0; i < INPUTS.length; i++) if (mix.used()[i] > 0 && inventory.getStackInSlot(INPUTS[i]).is(Items.DRAGON_BREATH))
                        results.add(new ItemStack(Items.GLASS_BOTTLE));
                    if (mana >= 10 && canOutput(results)) {
                        int[] use=new int[SLOTS];
                        for(int i=0;i<INPUTS.length;i++) use[INPUTS[i]]=mix.used()[i];
                        use[emptySlot]++;
                        job = new Job("", "", new int[7], 10, 0, 100, use, results); reserve();
                    }
                }
            }
            if (job == null) { if (status == 0) status = 3; return; }
        }
        if (!job.recipe.isEmpty()) {
            var current = level.getRecipeManager().byKey(ResourceLocation.parse(job.recipe)).orElse(null);
            if (!(current instanceof AlchemyRecipe r) || !r.raw.equals(job.fingerprint)) { cancel(); status = 10; return; }
        }
        if (mana < job.power) { status = 6; return; }
        duration = job.duration;
        if (progress < duration) { mana -= job.power; progress++; }
        if (progress >= duration) {
            if (!canOutput(job.results)) { status = 4; return; }
            for (int i = 0; i < SLOTS; i++) {
                if (inventory.getStackInSlot(i).getCount() < job.use[i]) { cancel(); status = 10; return; }
            }
            Job completed = job;
            job = null;
            for (int i = 0; i < SLOTS; i++) if (completed.use[i] > 0) inventory.getStackInSlot(i).shrink(completed.use[i]);
            output(completed.results);
            progress = 0; duration = 0;
        }
        status = 2;
    }
    private void reserve() {
        mana -= job.mana; progress = 0;
    }
    public void cancel() {
        if (job == null) return;
        for (int i = 0; i < 7; i++) aspects[i] += job.aspects[i];
        mana += job.mana; job = null; progress = 0; duration = 0; setChanged();
    }
    public boolean canOutput(List<ItemStack> output) { return outputPlan(output) != null; }
    private ItemStack[] outputPlan(List<ItemStack> items) {
        ItemStack[] stacks = new ItemStack[OUTPUTS.length];
        for (int i = 0; i < stacks.length; i++) stacks[i] = inventory.getStackInSlot(OUTPUTS[i]).copy();
        for (ItemStack item : items) {
            ItemStack rest = item.copy();
            for (int i = 0; i < stacks.length && !rest.isEmpty(); i++) {
                ItemStack existing = stacks[i];
                if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, rest)) {
                    int n = Math.min(rest.getCount(), existing.getMaxStackSize() - existing.getCount());
                    existing.grow(n); rest.shrink(n);
                }
            }
            for (int i = 0; i < stacks.length && !rest.isEmpty(); i++) if (stacks[i].isEmpty()) {
                int n = Math.min(rest.getCount(), rest.getMaxStackSize());
                stacks[i] = rest.copyWithCount(n); rest.shrink(n);
            }
            if (!rest.isEmpty()) return null;
        }
        return stacks;
    }
    private boolean output(List<ItemStack> items) {
        ItemStack[] plan = outputPlan(items);
        if (plan == null) return false;
        for (int i = 0; i < plan.length; i++) inventory.setStackInSlot(OUTPUTS[i], plan[i]);
        return true;
    }
    private int largestAspect() {
        int max = -1;
        for (int i = 0; i < 7; i++) if (aspects[i] > 0 && (max < 0 || aspects[i] > aspects[max])) max = i;
        return max;
    }
    public boolean exportBottle() {
        if (job != null && job.use[BOTTLES] > 0) return false;
        int type = kind() == MachineKind.CRUCIBLE || selected < 0 ? largestAspect() : selected;
        if (type < 0 || aspects[type] == 0 || !inventory.getStackInSlot(BOTTLES).is(Items.GLASS_BOTTLE)) return false;
        int amount = Math.min(16, aspects[type]);
        if (!output(List.of(Essences.bottle(type, amount)))) return false;
        aspects[type] -= amount; inventory.getStackInSlot(BOTTLES).shrink(1); setChanged(); return true;
    }
    public boolean charge(ServerPlayer player) {
        int reserved = job == null ? 0 : job.mana;
        int amount = Math.min(50, Math.min(AlchemyConfig.MANA_CAPACITY.get() - mana - reserved, ManaSystem.current(player)));
        if (amount <= 0 || !ManaSystem.tryConsume(player, amount)) return false;
        mana += amount; setChanged(); return true;
    }
    public int comparator() {
        if (job != null) return Math.min(15, 1 + progress * 14 / Math.max(1, job.duration));
        return Arrays.stream(aspects).anyMatch(i -> i > 0) ? 1 : 0;
    }
    public void dropContents() {
        cancel();
        for (int i = 0; i < SLOTS; i++) Containers.dropItemStack(level, worldPosition.getX()+.5, worldPosition.getY()+.5, worldPosition.getZ()+.5, inventory.getStackInSlot(i).copy());
        for (int i = 0; i < 7; i++) for (int remaining = aspects[i]; remaining > 0; remaining -= 16)
            Containers.dropItemStack(level, worldPosition.getX()+.5, worldPosition.getY()+.5, worldPosition.getZ()+.5, Essences.residue(i, Math.min(16, remaining)));
    }
    public final ContainerData data = new ContainerData() {
        @Override public int getCount() { return 19; }
        @Override public int get(int i) {
            if (i >= 10 && i < 17) return aspects[i-10];
            return switch(i) { case 0 -> kind().ordinal(); case 1 -> progress; case 2 -> duration; case 3 -> mana;
                case 4 -> burn; case 5 -> turbulence; case 6 -> selected; case 7 -> status; case 8 -> enabled ? 1 : 0;
                case 9 -> job != null ? 1 : 0; case 17 -> licensed ? 1 : 0; case 18 -> drainAll ? 1 : 0; default -> 0; };
        }
        @Override public void set(int index, int value) {}
    };
    @Override public Component getDisplayName() { return Component.translatable("block.archessential." + kind().id); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory player, Player owner) { return kind()==MachineKind.CRUCIBLE?null:new AlchemyMenu(id, player, this); }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT()); tag.putIntArray("Aspects", aspects);
        tag.putInt("Mana", mana); tag.putInt("Progress", progress); tag.putInt("Duration", duration); tag.putInt("Burn", burn);
        tag.putInt("Turbulence", turbulence); tag.putInt("Selected", selected);
        tag.putBoolean("Enabled", enabled); tag.putBoolean("Licensed", licensed); tag.putBoolean("DrainAll", drainAll);
        tag.putInt("Schema",2);
        if (job != null) tag.put("Job", job.save());
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        CompoundTag inv=tag.getCompound("Inventory").copy(); inv.putInt("Size",SLOTS);
        inventory.deserializeNBT(inv);
        System.arraycopy(Essences.load(tag,"Aspects"), 0, aspects, 0, 7);
        mana = Math.max(0, tag.getInt("Mana")); progress = Math.max(0,tag.getInt("Progress"));
        duration = Math.max(0,tag.getInt("Duration")); burn = Math.max(0,tag.getInt("Burn"));
        turbulence = Math.max(0,tag.getInt("Turbulence"));
        selected = Math.max(-1,Math.min(6,tag.getInt("Selected")));
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled"); licensed = tag.getBoolean("Licensed"); drainAll = tag.getBoolean("DrainAll");
        job = tag.contains("Job", 10) ? Job.load(tag.getCompound("Job")) : null;
        if(tag.getInt("Schema")<2 && job!=null) cancel();
    }
    private static final class Job {
        final String recipe, fingerprint;
        final int[] aspects, use;
        final int mana, power, duration;
        final List<ItemStack> results;
        Job(String recipe, String fingerprint, int[] aspects, int mana, int power, int duration, int[] use, List<ItemStack> results) {
            this.recipe = recipe; this.fingerprint = fingerprint; this.aspects = aspects;
            this.mana = mana; this.power = power; this.duration = duration; this.use = use;
            this.results = results.stream().map(ItemStack::copy).toList();
        }
        CompoundTag save() {
            CompoundTag tag = new CompoundTag(); tag.putString("Recipe",recipe); tag.putString("Fingerprint",fingerprint);
            tag.putIntArray("Aspects",aspects); tag.putIntArray("Use",use); tag.putInt("Mana",mana); tag.putInt("Power",power); tag.putInt("Duration",duration);
            ListTag list = new ListTag(); results.forEach(item -> list.add(item.save(new CompoundTag()))); tag.put("Results",list);
            return tag;
        }
        static Job load(CompoundTag tag) {
            int[] use = Arrays.copyOf(tag.getIntArray("Use"), SLOTS);
            List<ItemStack> results = new ArrayList<>();
            ListTag list = tag.getList("Results",10);
            for (int i = 0; i < list.size(); i++) results.add(ItemStack.of(list.getCompound(i)));
            return new Job(tag.getString("Recipe"), tag.getString("Fingerprint"), Essences.load(tag,"Aspects"),
                    Math.max(0,tag.getInt("Mana")), Math.max(0,tag.getInt("Power")), Math.max(1,tag.getInt("Duration")), use, results);
        }
    }
}
