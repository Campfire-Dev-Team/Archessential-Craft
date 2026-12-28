package io.github.SanWhite0.archessential.alchemy;

import com.google.gson.JsonParser;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.alchemy.machine.MachineFluidStorage;
import io.github.SanWhite0.archessential.magic.FluidAspectData;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder(ArchessentialCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AlchemyGameTests {
    private static AlchemyMachineEntity machine(GameTestHelper h, MachineKind kind) {
        h.setBlock(new BlockPos(2,2,2), AlchemyContent.MACHINES.get(kind).get());
        var m = (AlchemyMachineEntity)h.getBlockEntity(new BlockPos(2,2,2));
        m.licensed = true;
        return m;
    }
    private static void tick(GameTestHelper h, AlchemyMachineEntity m, int times) {
        for (int i = 0; i < times; i++) AlchemyMachineEntity.tick(h.getLevel(),m.getBlockPos(),m.getBlockState(),m);
    }
    private static void standardPotionEffect(ItemStack stack,MobEffect effect,int duration,int amplifier) {
        ListTag list=stack.getOrCreateTag().getList("CustomPotionEffects",10);
        list.add(new MobEffectInstance(effect,duration,amplifier).save(new CompoundTag()));
        stack.getOrCreateTag().put("CustomPotionEffects",list);
    }
    private static void customBrewEffect(ItemStack stack,String id,int duration,int amplifier) {
        ListTag list=stack.getOrCreateTag().getList("CustomBrewEffects",10);
        CompoundTag effect=new CompoundTag();
        effect.putString("BrewId",id);
        effect.putByte("Amplifier",(byte)amplifier);
        effect.putInt("Duration",duration);
        list.add(effect);
        stack.getOrCreateTag().put("CustomBrewEffects",list);
    }
    private static void assertEffect(GameTestHelper h,LivingEntity entity,MobEffect effect,int duration,int amplifier) {
        MobEffectInstance actual=entity.getEffect(effect);
        h.assertTrue(actual!=null&&actual.getDuration()==duration&&actual.getAmplifier()==amplifier,
                "Unexpected "+effect.getDescriptionId()+" duration/amplifier: "+actual);
    }
    @GameTest(template="alchemy_test") public static void distillationAndCapacity(GameTestHelper h) {
        var m = machine(h,MachineKind.DISTILLER);
        m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE,2));
        m.inventory.setStackInSlot(6,new ItemStack(Items.COAL));
        tick(h,m,AlchemyConfig.DISTILLER_TIME.get());
        h.assertTrue(m.aspects[0]==2 && m.aspects[2]==1 && m.aspects[4]==3 && m.aspects[5]==1,"Fixed per-item aspects");
        h.assertTrue(m.inventory.getStackInSlot(0).getCount()==1,"Exactly one input consumed");
        m.aspects[0]=AlchemyConfig.CAPACITY.get();
        tick(h,m,AlchemyConfig.DISTILLER_TIME.get());
        h.assertTrue(m.inventory.getStackInSlot(0).getCount()==1,"Full tank must not consume input");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void bottleRoundTrip(GameTestHelper h) {
        var m=machine(h,MachineKind.DISTILLER);
        m.aspects[1]=20;
        m.inventory.setStackInSlot(7,new ItemStack(Items.GLASS_BOTTLE));
        h.assertTrue(m.exportBottle(),"Bottle export");
        var bottle=m.inventory.getStackInSlot(8).copy();
        h.assertTrue(Essences.type(bottle)==1 && Essences.amount(bottle)==16 && m.aspects[1]==4,"Exact amounts");
        var target=machine(h,MachineKind.FURNACE);
        target.inventory.setStackInSlot(0,bottle);
        tick(h,target,1);
        h.assertTrue(target.aspects[1]==0 && target.inventory.getStackInSlot(0).getCount()==1,"Bottled ingredients must not be silently drained into a cache");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void overlapMatching(GameTestHelper h) {
        String json="""
          {"station":"furnace","ingredients":[
           {"ingredient":[{"item":"minecraft:iron_ingot"},{"item":"minecraft:copper_ingot"}],"count":1},
           {"ingredient":{"item":"minecraft:iron_ingot"},"count":1}],
           "results":[{"item":"minecraft:gold_ingot"}],"duration":2}
          """;
        var recipe = new AlchemyRecipe(ResourceLocation.fromNamespaceAndPath("archessential","test"),JsonParser.parseString(json).getAsJsonObject());
        var stacks = new ArrayList<>(Collections.nCopies(6,ItemStack.EMPTY));
        stacks.set(0,new ItemStack(Items.IRON_INGOT)); stacks.set(1,new ItemStack(Items.COPPER_INGOT));
        int[] used=recipe.consumption(stacks);
        h.assertTrue(used!=null && used[0]==1 && used[1]==1,"Overlapping ingredients must allocate correctly");
        stacks.set(1,ItemStack.EMPTY);
        h.assertTrue(recipe.consumption(stacks)==null,"Cannot double count a shared ingredient");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void reserveSaveBlockAndCommit(GameTestHelper h) {
        var m=machine(h,MachineKind.FURNACE);
        m.mana=100;
        m.inventory.setStackInSlot(2,Essences.bottle(3,4)); m.inventory.setStackInSlot(3,Essences.bottle(5,6)); m.inventory.setStackInSlot(4,Essences.bottle(6,2));
        m.inventory.setStackInSlot(0,new ItemStack(ArchessentialCraft.MITHRIL_INGOT.get()));
        m.inventory.setStackInSlot(1,new ItemStack(Items.COPPER_INGOT));
        tick(h,m,1);
        h.assertTrue(m.inventory.extractItem(0,1,false).isEmpty(),"Reserved input cannot be removed");
        CompoundTag saved=m.saveWithoutMetadata();
        var reloaded=new AlchemyMachineEntity(m.getBlockPos(),m.getBlockState());
        reloaded.setLevel(h.getLevel()); reloaded.load(saved);
        for(int i:AlchemyMachineEntity.OUTPUTS) reloaded.inventory.setStackInSlot(i,new ItemStack(Items.DIRT,64));
        tick(h,reloaded,200);
        h.assertTrue(!reloaded.inventory.getStackInSlot(0).isEmpty(),"Blocked output keeps input");
        h.assertTrue(reloaded.inventory.getStackInSlot(2).getCount()==1,"Reserved bottles stay visible across reload");
        for(int i:AlchemyMachineEntity.OUTPUTS) reloaded.inventory.setStackInSlot(i,ItemStack.EMPTY);
        tick(h,reloaded,1);
        h.assertTrue(reloaded.inventory.getStackInSlot(0).isEmpty(),"Completion consumes input");
        h.assertTrue(reloaded.inventory.getStackInSlot(8).is(AlchemyContent.MATERIALS.get("conductive_mithril_ingot").get()),"Correct output");
        tick(h,reloaded,200);
        h.assertTrue(reloaded.inventory.getStackInSlot(8).getCount()==1,"Reload and repeated tick cannot duplicate result");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void cancellationRefund(GameTestHelper h) {
        var m=machine(h,MachineKind.FURNACE); m.mana=100;
        m.inventory.setStackInSlot(2,Essences.bottle(3,4)); m.inventory.setStackInSlot(3,Essences.bottle(5,6)); m.inventory.setStackInSlot(4,Essences.bottle(6,2));
        m.inventory.setStackInSlot(0,new ItemStack(ArchessentialCraft.MITHRIL_INGOT.get()));
        m.inventory.setStackInSlot(1,new ItemStack(Items.COPPER_INGOT));
        tick(h,m,1);
        int reservedMana=m.mana;
        m.cancel();
        h.assertTrue(m.mana==reservedMana+24 && m.inventory.getStackInSlot(2).getCount()==1 && m.inventory.getStackInSlot(3).getCount()==1,"Refund reserved resources once");
        m.cancel();h.assertTrue(m.inventory.getStackInSlot(3).getCount()==1,"Repeated cancellation cannot refund twice");
        h.assertTrue(m.inventory.getStackInSlot(0).getCount()==1,"Cancel preserves input");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void potionMixDoesNotAmplify(GameTestHelper h) {
        var items=new ArrayList<>(Collections.nCopies(6,ItemStack.EMPTY));
        items.set(0,AlchemyContent.ELIXIRS.get("windwalking").get().getDefaultInstance());
        items.set(1,AlchemyContent.ELIXIRS.get("windwalking").get().getDefaultInstance());
        items.set(2,new ItemStack(Items.GUNPOWDER));
        var mix=PotionMixing.mix(items);
        h.assertTrue(mix!=null && mix.output().is(Items.SPLASH_POTION),"Splash blend");
        var effects=PotionUtils.getMobEffects(mix.output());
        h.assertTrue(effects.size()==2,"Repeated effect deduplicated");
        h.assertTrue(effects.get(0).getDuration()==600 && effects.get(0).getAmplifier()==0,"No duration/potency multiplication");
        var longDose=ElixirFormulation.refine(items.get(0),false);
        h.assertTrue(PotionUtils.getMobEffects(longDose).get(0).getDuration()==1200,"Stable essence duration refinement");
        var strongDose=ElixirFormulation.refine(items.get(0),true);
        h.assertTrue(PotionUtils.getMobEffects(strongDose).get(0).getAmplifier()==1,"Stable essence potency refinement");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void goetyBrewSplit(GameTestHelper h) {
        var elixir=AlchemyContent.ELIXIRS.get("restoration").get().getDefaultInstance();
        List<ItemStack> slots=new ArrayList<>(Collections.nCopies(6,ItemStack.EMPTY));
        ItemStack brew=new ItemStack(Items.PAPER);
        PotionUtils.setPotion(brew,Potions.WATER);
        standardPotionEffect(brew,MobEffects.MOVEMENT_SPEED,200,0);
        standardPotionEffect(brew,MobEffects.REGENERATION,100,1);
        customBrewEffect(brew,"effect.goety.harvest",20,2);
        brew.getOrCreateTag().putInt("CustomPotionColor",0x123456);
        brew.getOrCreateTag().putInt("AreaOfEffect",2);
        brew.getOrCreateTag().putFloat("Lingering",1.5F);
        brew.getOrCreateTag().putInt("Quaff",4);
        brew.getOrCreateTag().putFloat("Velocity",0.3F);
        brew.getOrCreateTag().putBoolean("Aquatic",true);
        brew.getOrCreateTag().putBoolean("FireProof",true);
        brew.getOrCreateTag().putBoolean("CustomBrew",true);
        CompoundTag original=brew.getTag().copy();
        slots.set(0,brew);
        slots.set(1,elixir);
        var mix=PotionMixing.mix(slots,stack -> stack.is(Items.PAPER));
        h.assertTrue(mix!=null&&mix.residuals().size()==1,"Goety brew splits into a mixed potion and one residual brew");
        h.assertTrue(PotionMixing.emptyBottleCount(mix,slots,stack -> stack.is(Items.PAPER))==1,
                "The residual brew occupies its bottle while the ordinary potion returns one empty bottle");
        List<MobEffectInstance> effects=PotionUtils.getMobEffects(mix.output());
        h.assertTrue(effects.stream().anyMatch(effect -> effect.getEffect()==MobEffects.MOVEMENT_SPEED&&effect.getDuration()==200)
                &&effects.stream().anyMatch(effect -> effect.getEffect()==MobEffects.REGENERATION&&effect.getAmplifier()==1),
                "Standard brew effects transfer to the mixed potion");
        ItemStack residual=mix.residuals().get(0);
        h.assertTrue(residual.is(Items.PAPER)&&residual.getCount()==1,"Residual brew keeps the original item and one bottle");
        h.assertTrue(PotionUtils.getMobEffects(residual).isEmpty(),"Residual brew has no standard potion effects");
        CompoundTag residualTag=residual.getOrCreateTag();
        ListTag nativeEffects=residualTag.getList("CustomBrewEffects",10);
        h.assertTrue(nativeEffects.size()==1&&"effect.goety.harvest".equals(nativeEffects.getCompound(0).getString("BrewId"))
                &&nativeEffects.getCompound(0).getInt("Duration")==20&&nativeEffects.getCompound(0).getByte("Amplifier")==2,
                "Residual brew keeps native BrewEffect data");
        h.assertTrue(residualTag.getInt("AreaOfEffect")==2&&residualTag.getInt("Quaff")==4
                &&residualTag.getFloat("Lingering")==1.5F&&residualTag.getFloat("Velocity")==0.3F
                &&residualTag.getBoolean("Aquatic")&&residualTag.getBoolean("FireProof")&&residualTag.getBoolean("CustomBrew"),
                "Residual brew keeps Goety modifiers");
        h.assertTrue(!residualTag.contains("Potion")&&!residualTag.contains("CustomPotionEffects")
                &&!residualTag.contains("CustomPotionColor"),"Residual brew strips standard potion data and stale color");
        h.assertTrue(brew.getTag().equals(original),"Original Goety brew stack is not mutated");

        ItemStack standardOnly=new ItemStack(Items.PAPER);
        standardPotionEffect(standardOnly,MobEffects.NIGHT_VISION,300,0);
        slots.set(0,standardOnly);
        var standardMix=PotionMixing.mix(slots,stack -> stack.is(Items.PAPER));
        h.assertTrue(standardMix!=null&&standardMix.residuals().isEmpty(),"A standard-only Goety brew leaves no residual brew");
        h.assertTrue(PotionUtils.getMobEffects(standardMix.output()).stream().anyMatch(effect -> effect.getEffect()==MobEffects.NIGHT_VISION),
                "Standard-only Goety brew transfers its effects");
        h.assertTrue(PotionMixing.emptyBottleCount(standardMix,slots,stack -> stack.is(Items.PAPER))==2,
                "Both a standard-only Goety brew and an ordinary potion return empty bottles");

        ItemStack nativeOnly=new ItemStack(Items.PAPER);
        customBrewEffect(nativeOnly,"effect.goety.harvest",20,0);
        slots.set(0,nativeOnly);
        var nativeOnlyMix=PotionMixing.mix(slots,stack -> stack.is(Items.PAPER));
        h.assertTrue(nativeOnlyMix!=null&&nativeOnlyMix.residuals().size()==1
                &&PotionUtils.getMobEffects(nativeOnlyMix.output()).stream().anyMatch(effect -> effect.getEffect()==AlchemyEffects.RESTORE.get()),
                "A native-only Goety brew can accompany another standard potion");
        h.assertTrue(PotionMixing.emptyBottleCount(nativeOnlyMix,slots,stack -> stack.is(Items.PAPER))==1,
                "A native-only brew returns a residual brew, not an extra empty bottle");

        slots.set(0,nativeOnly.copy());
        slots.set(1,nativeOnly.copy());
        h.assertTrue(PotionMixing.mix(slots,stack -> stack.is(Items.PAPER))==null,
                "Native-only Goety brews without any standard effect produce no empty potion");

        Collections.fill(slots,ItemStack.EMPTY);
        ItemStack nativeA=new ItemStack(Items.PAPER);
        customBrewEffect(nativeA,"effect.goety.harvest",20,2);
        ItemStack nativeB=new ItemStack(Items.PAPER);
        customBrewEffect(nativeB,"effect.goety.love",30,0);
        slots.set(0,nativeA);
        slots.set(1,nativeB);
        slots.set(2,elixir);
        var twoNativeMix=PotionMixing.mix(slots,stack -> stack.is(Items.PAPER));
        h.assertTrue(twoNativeMix!=null&&twoNativeMix.residuals().size()==2,
                "Two Goety brews produce two separate residual brews");
        h.assertTrue(PotionMixing.emptyBottleCount(twoNativeMix,slots,stack -> stack.is(Items.PAPER))==1,
                "Only the ordinary potion returns an empty bottle when two residual brews are produced");

        Collections.fill(slots,ItemStack.EMPTY);
        ItemStack infinite=new ItemStack(Items.PAPER);
        standardPotionEffect(infinite,MobEffects.NIGHT_VISION,-1,0);
        ItemStack finite=new ItemStack(Items.PAPER);
        standardPotionEffect(finite,MobEffects.NIGHT_VISION,200,0);
        slots.set(0,infinite);
        slots.set(1,finite);
        var infiniteMix=PotionMixing.mix(slots,stack -> stack.is(Items.PAPER));
        h.assertTrue(infiniteMix!=null&&PotionUtils.getMobEffects(infiniteMix.output()).stream()
                .anyMatch(effect -> effect.getEffect()==MobEffects.NIGHT_VISION&&effect.isInfiniteDuration()),
                "An infinite-duration standard effect is not shortened by mixing");
        h.succeed();
    }
@GameTest(template="alchemy_test") public static void cooldownAndPercentageRestoration(GameTestHelper h) {
        var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        io.github.SanWhite0.archessential.magic.ManaSystem.setMaximum(player,200);
        int current=io.github.SanWhite0.archessential.magic.ManaSystem.current(player);
        io.github.SanWhite0.archessential.magic.ManaSystem.tryConsume(player,current);
        player.getPersistentData().putLong("archessential_restore_ready",0);
        AlchemyEffects.RESTORE.get().applyInstantenousEffect(null,null,player,0,1);
        h.assertTrue(io.github.SanWhite0.archessential.magic.ManaSystem.current(player)==70,"35 percent of maximum, not fixed 35");
        AlchemyEffects.RESTORE.get().applyInstantenousEffect(null,null,player,0,1);
        h.assertTrue(io.github.SanWhite0.archessential.magic.ManaSystem.current(player)==70,"Second dose blocked by shared cooldown");
        player.removeEffect(AlchemyEffects.EMPOWER.get());
        player.addEffect(new MobEffectInstance(AlchemyEffects.EMPOWER.get(),240));
        h.assertTrue(Math.abs(AlchemyEffects.power(player)-1.25)<.0001,"Empowerment modifies live attribute");
        h.assertTrue(AlchemyEffects.cooldown(player,100)==75,"Empowerment reduces spell cooldown");
        player.removeEffect(AlchemyEffects.EMPOWER.get());
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void automationAndSimulation(GameTestHelper h) {
        var m=machine(h,MachineKind.FURNACE);
        var top=m.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        var bottom=m.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        top.insertItem(0,new ItemStack(Items.IRON_INGOT),false);
        h.assertTrue(top.extractItem(0,1,false).isEmpty(),"Automatic input faces cannot drain raw ingredients");
        h.assertTrue(!bottom.insertItem(0,new ItemStack(Items.IRON_INGOT),false).isEmpty(),"Output face rejects insertion");
        var port=m.getCapability(ManaPort.CAPABILITY).orElseThrow(IllegalStateException::new);
        h.assertTrue(port.receive(50,true)==50 && m.mana==0,"Simulating transfer must not generate mana");
        port.receive(50,false);
        h.assertTrue(m.mana==50,"Actual transfer inserts once");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void preventFireBeforeIgnition(GameTestHelper h) {
        var pig=h.spawn(EntityType.PIG,new BlockPos(2,2,2));
        pig.setSecondsOnFire(5);
        h.assertTrue(pig.getRemainingFireTicks()>0,"Control entity ignites");
        var elixir=AlchemyContent.ELIXIRS.get("salamander").get().getDefaultInstance();
        elixir.getItem().finishUsingItem(elixir,h.getLevel(),pig);
        h.assertTrue(pig.hasEffect(AlchemyEffects.SALAMANDER.get()),"Drinking grants advanced fire protection");
        h.assertTrue(pig.hasEffect(MobEffects.FIRE_RESISTANCE),"Drinking includes vanilla fire resistance");
        h.assertTrue(pig.getEffect(MobEffects.FIRE_RESISTANCE).getDuration()==1200,"Vanilla resistance lasts one minute");
        float health=pig.getHealth();
        h.assertTrue(!pig.hurt(h.getLevel().damageSources().lava(),4),"Lava damage is blocked by vanilla fire resistance");
        h.assertTrue(!pig.hurt(h.getLevel().damageSources().inFire(),4),"Fire damage is blocked by vanilla fire resistance");
        h.assertTrue(pig.getHealth()==health,"Fire and lava cannot reduce health while protected");
        pig.setSecondsOnFire(15);
        pig.setRemainingFireTicks(100);
        h.assertTrue(pig.getRemainingFireTicks()<=0,"Salamander blocks both fire entry points");
        h.assertTrue(!pig.isOnFire(),"No one-tick fire window");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void salamanderResistanceSurvivesMixingAndRefining(GameTestHelper h) {
        var elixir=AlchemyContent.ELIXIRS.get("salamander").get().getDefaultInstance();
        var refined=ElixirFormulation.refine(elixir,false);
        h.assertTrue(PotionUtils.getMobEffects(refined).stream().anyMatch(effect ->
                effect.getEffect()==MobEffects.FIRE_RESISTANCE && effect.getDuration()==2400),
                "Duration refinement extends vanilla fire resistance");
        var inputs=new ArrayList<>(Collections.nCopies(6,ItemStack.EMPTY));
        inputs.set(0,refined); inputs.set(1,new ItemStack(Items.GUNPOWDER));
        var splash=PotionMixing.mix(inputs);
        h.assertTrue(splash!=null && splash.output().is(Items.SPLASH_POTION),"Salamander can become a splash potion");
        h.assertTrue(PotionUtils.getMobEffects(splash.output()).stream().anyMatch(effect ->
                effect.getEffect()==MobEffects.FIRE_RESISTANCE && effect.getDuration()==2400),
                "Splash blend preserves vanilla fire resistance");
        inputs.set(0,splash.output()); inputs.set(1,new ItemStack(Items.DRAGON_BREATH));
        var lingering=PotionMixing.mix(inputs);
        h.assertTrue(lingering!=null && lingering.output().is(Items.LINGERING_POTION),
                "Splash potion can become lingering");
        h.assertTrue(PotionUtils.getMobEffects(lingering.output()).stream().anyMatch(effect ->
                effect.getEffect()==MobEffects.FIRE_RESISTANCE),"Lingering blend preserves vanilla fire resistance");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void crucibleWorldInteraction(GameTestHelper h) {
        var m=machine(h,MachineKind.CRUCIBLE);
        var p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        p.getAbilities().instabuild=false;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.APPLE,2));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(m.inventory.getStackInSlot(0).isEmpty()&&p.getMainHandItem().getCount()==2,"Crucible rejects interaction without heat");
        h.setBlock(new BlockPos(2,1,2),Blocks.CAMPFIRE.defaultBlockState());
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(m.inventory.getStackInSlot(0).is(Items.APPLE)&&p.getMainHandItem().getCount()==1,"Right-click inserts one item");
        h.assertTrue(m.createMenu(1,p.getInventory(),p)==null,"Crucible never opens a GUI");
        m.aspects[0]=4;p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(Essences.type(p.getMainHandItem())==0&&Essences.amount(p.getMainHandItem())==4&&m.aspects[0]==0,"Right-click bottles exact amount");
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(m.inventory.getStackInSlot(0).isEmpty()&&m.aspects[0]==2&&m.aspects[2]==1&&m.aspects[4]==3&&m.aspects[5]==1,"Lit campfire heats the crucible");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void crucibleFluidProcessing(GameTestHelper h) {
        var m=machine(h,MachineKind.CRUCIBLE);
        var tank=m.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        h.assertTrue(tank.getTankCapacity(0)==AlchemyConfig.CRUCIBLE_FLUID_CAPACITY.get(),"Crucible tank exposes its configured capacity");
        h.assertTrue(tank.fill(new FluidStack(Fluids.WATER,2000),IFluidHandler.FluidAction.EXECUTE)==2000,"Crucible accepts Forge fluids");
        h.assertTrue(tank.fill(new FluidStack(Fluids.LAVA,1000),IFluidHandler.FluidAction.EXECUTE)==0,"Single-fluid tank rejects a second fluid");
        tick(h,m,1);
        h.assertTrue(m.getBlockState().getValue(AlchemyMachineBlock.FILLED),"Stored fluid marks the crucible as filled");
        CompoundTag saved=m.saveWithoutMetadata();
        var reloaded=new AlchemyMachineEntity(m.getBlockPos(),m.getBlockState());
        reloaded.setLevel(h.getLevel()); reloaded.load(saved);
        h.assertTrue(reloaded.fluidStorage().amount()==2000&&reloaded.fluidStorage().fluid().getFluid()==Fluids.WATER,"Fluid survives save and load");
        tick(h,m,5);
        h.assertTrue(m.aspects[0]==0&&tank.getFluidInTank(0).getAmount()==2000,"No heat means no fluid decomposition");
        h.setBlock(new BlockPos(2,1,2),Blocks.CAMPFIRE.defaultBlockState());
        m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE));
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(m.inventory.getStackInSlot(0).isEmpty()&&m.aspects[0]==2&&m.aspects[2]==1&&m.aspects[4]==3&&m.aspects[5]==1
                &&tank.getFluidInTank(0).getAmount()==2000,"Items keep priority over stored fluid");
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(tank.getFluidInTank(0).getAmount()==1000&&m.aspects[0]==3&&m.aspects[2]==1&&m.aspects[4]==3&&m.aspects[5]==2,
                "One water batch yields water and flowing aspects");
        tank.drain(1000,IFluidHandler.FluidAction.EXECUTE);
        tank.fill(new FluidStack(Fluids.LAVA,1000),IFluidHandler.FluidAction.EXECUTE);
        var p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        p.getAbilities().instabuild=false;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.APPLE,2));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(m.inventory.getStackInSlot(0).is(Items.APPLE)&&p.getMainHandItem().getCount()==1,"Contaminated crucible still accepts items");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().is(Items.GLASS_BOTTLE)&&m.aspects[0]==3,"Contaminated crucible blocks bottling");
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(m.inventory.getStackInSlot(0).is(Items.APPLE)&&m.aspects[0]==3&&m.aspects[5]==2,"Contaminated crucible stops alchemy");
        tank.drain(1000,IFluidHandler.FluidAction.EXECUTE);
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(m.inventory.getStackInSlot(0).isEmpty()&&m.aspects[0]==5&&m.aspects[2]==2&&m.aspects[4]==6&&m.aspects[5]==3,
                "Draining the contaminant resumes item processing");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void crucibleFluidProgressSwitch(GameTestHelper h) {
        var m=machine(h,MachineKind.CRUCIBLE);
        var tank=m.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        tank.fill(new FluidStack(Fluids.WATER,2000),IFluidHandler.FluidAction.EXECUTE);
        h.setBlock(new BlockPos(2,1,2),Blocks.CAMPFIRE.defaultBlockState());
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get()-1);
        h.assertTrue(m.aspects[0]==0&&tank.getFluidInTank(0).getAmount()==2000,"Fluid progress has not completed");
        h.assertTrue(m.comparator()>1,"Comparator shows crucible progress");
        m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE));
        tick(h,m,1);
        h.assertTrue(m.inventory.getStackInSlot(0).is(Items.APPLE)&&m.aspects[0]==0&&tank.getFluidInTank(0).getAmount()==2000&&m.progress==1,
                "Switching from fluid to an item resets progress");
        m.inventory.setStackInSlot(0,ItemStack.EMPTY);
        tick(h,m,1);
        h.assertTrue(m.aspects[0]==0&&tank.getFluidInTank(0).getAmount()==2000&&m.progress==1,
                "Switching from an item to fluid resets progress");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void crucibleFluidEdgeCases(GameTestHelper h) {
        var m=machine(h,MachineKind.CRUCIBLE);
        var tank=m.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        var p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        p.getAbilities().instabuild=false;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(tank.getFluidInTank(0).getAmount()==1000&&tank.getFluidInTank(0).getFluid()==Fluids.WATER
                &&p.getMainHandItem().is(Items.BUCKET),"A water bucket fills the cold crucible and leaves an empty bucket");
        h.assertTrue(m.comparator()==1,"Stored fluid is visible to comparators");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.BUCKET));
        m.useCrucible(p,net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(tank.getFluidInTank(0).isEmpty()&&p.getMainHandItem().is(Items.WATER_BUCKET),
                "An empty bucket drains the crucible without heat");
        tank.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE);
        CompoundTag legacy=m.saveWithoutMetadata();
        legacy.remove("Tank");
        var old=new AlchemyMachineEntity(m.getBlockPos(),m.getBlockState());
        old.setLevel(h.getLevel()); old.load(legacy);
        h.assertTrue(old.fluidStorage().isEmpty(),"Saves without a Tank tag load an empty tank");
        int[] capacity={2000};
        var storage=new MachineFluidStorage(() -> capacity[0],() -> {});
        storage.fill(new FluidStack(Fluids.WATER,2000),IFluidHandler.FluidAction.EXECUTE);
        capacity[0]=1000;
        storage.clampToCapacity();
        h.assertTrue(storage.amount()==1000&&storage.getTankCapacity(0)==1000,"Lowering the capacity clamps stored fluid");
        tank.drain(1000,IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(FluidAspectData.forFluid(Fluids.FLOWING_WATER).isPresent(),"Flowing water resolves to water aspects");
        tank.fill(new FluidStack(Fluids.FLOWING_WATER,1000),IFluidHandler.FluidAction.EXECUTE);
        h.setBlock(new BlockPos(2,1,2),Blocks.CAMPFIRE.defaultBlockState());
        tick(h,m,AlchemyConfig.CRUCIBLE_TIME.get());
        h.assertTrue(tank.getFluidInTank(0).isEmpty()&&m.aspects[0]==1&&m.aspects[5]==1,
                "Flowing water resolves to the water aspect entry and decomposes");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void vanillaFuelContainerAndBurnTime(GameTestHelper h) {
        var m=machine(h,MachineKind.DISTILLER);
        m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE));
        m.inventory.setStackInSlot(6,new ItemStack(Items.LAVA_BUCKET));
        tick(h,m,1);
        h.assertTrue(m.burn==net.minecraftforge.common.ForgeHooks.getBurnTime(new ItemStack(Items.LAVA_BUCKET),net.minecraft.world.item.crafting.RecipeType.SMELTING),"Uses vanilla burn time");
        h.assertTrue(m.inventory.getStackInSlot(6).is(Items.BUCKET),"Empty bucket remains in fuel slot like furnace");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void bottledRemainderConserved(GameTestHelper h) {
        var slots=new ArrayList<>(Collections.nCopies(12,ItemStack.EMPTY));
        slots.set(0,Essences.bottle(3,16));int[] cost=new int[7];cost[3]=4;
        var payment=BottledIngredients.plan(slots,new int[12],cost);
        h.assertTrue(payment!=null&&payment.use()[0]==1,"One input bottle is reserved");
        h.assertTrue(payment.returns().size()==1&&Essences.amount(payment.returns().get(0))==12,"Unused essence returned in same container");
        cost[3]=16;payment=BottledIngredients.plan(slots,new int[12],cost);
        h.assertTrue(payment.returns().size()==1&&payment.returns().get(0).is(Items.GLASS_BOTTLE),"Exactly emptied bottle is returned");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void hiddenInputsRejectedAndBucketExtracted(GameTestHelper h) {
        var m=machine(h,MachineKind.DISTILLER);
        for(int slot:new int[]{1,12,13,14,15,16,17})
            h.assertTrue(!m.inventory.insertItem(slot,Essences.bottle(0,16),false).isEmpty(),"Hidden slots reject insertion");
        m.inventory.setStackInSlot(12,Essences.bottle(2,11));
        tick(h,m,1);
        h.assertTrue(m.inventory.getStackInSlot(12).isEmpty() && Essences.amount(m.inventory.getStackInSlot(8))==11,"Legacy hidden item becomes visible in outputs without loss");
        m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE));
        m.inventory.setStackInSlot(6,new ItemStack(Items.LAVA_BUCKET)); tick(h,m,1);
        var bottom=m.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        h.assertTrue(bottom.extractItem(bottom.getSlots()-1,1,false).is(Items.BUCKET),"Hopper can recover fuel container");
        h.succeed();
    }
    @GameTest(template="alchemy_test") public static void residueNeedsAndReturnsContainer(GameTestHelper h) {
        var p=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        p.getAbilities().instabuild=false;
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,Essences.residue(2,7));
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,ItemStack.EMPTY);
        p.getMainHandItem().getItem().use(h.getLevel(),p,hand);
        h.assertTrue(p.getMainHandItem().getCount()==1,"Cannot conjure a glass container");
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.GLASS_BOTTLE));
        p.getMainHandItem().getItem().use(h.getLevel(),p,hand);
        h.assertTrue(p.getMainHandItem().isEmpty() && Essences.amount(p.getOffhandItem())==7 && p.getOffhandItem().is(AlchemyContent.ESSENCE_BOTTLE.get()),"Rebottling preserves seven units and consumes one container");
        h.succeed();
    }
    @GameTest(template="alchemy_test",timeoutTicks=300) public static void virulentWasteIsToxicButSurvivable(GameTestHelper h) {
        var p=net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"virulent_food_test"));
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(0);
        p.getFoodData().setSaturation(0.0F);
        ItemStack waste=new ItemStack(AlchemyContent.VIRULENT_WASTE.get());
        var food=waste.getFoodProperties(p);
        h.assertTrue(food!=null&&food.getNutrition()==20&&food.getSaturationModifier()==0.5F,
                "Virulent waste stores 20 nutrition and the modifier for 20 saturation (0.5)");
        waste.getItem().finishUsingItem(waste,h.getLevel(),p);
        h.assertTrue(p.getFoodData().getFoodLevel()==20&&p.getFoodData().getSaturationLevel()==20.0F,
                "Eating restores twenty hunger and twenty saturation");
        assertEffect(h,p,MobEffects.CONFUSION,VirulentWasteItem.NAUSEA_TICKS,VirulentWasteItem.NAUSEA_AMPLIFIER);
        assertEffect(h,p,MobEffects.POISON,VirulentWasteItem.POISON_TICKS,VirulentWasteItem.POISON_AMPLIFIER);
        assertEffect(h,p,MobEffects.WITHER,VirulentWasteItem.SUPPRESS_WITHER_TICKS,VirulentWasteItem.SUPPRESS_WITHER_AMPLIFIER);
        assertEffect(h,p,MobEffects.BLINDNESS,VirulentWasteItem.BLINDNESS_TICKS,0);
        assertEffect(h,p,MobEffects.MOVEMENT_SLOWDOWN,VirulentWasteItem.SLOWNESS_TICKS,VirulentWasteItem.SLOWNESS_AMPLIFIER);
        assertEffect(h,p,MobEffects.DIG_SLOWDOWN,VirulentWasteItem.MINING_FATIGUE_TICKS,VirulentWasteItem.MINING_FATIGUE_AMPLIFIER);
        h.assertTrue(VirulentWasteEvents.isVirulentDamage(p,p.damageSources().magic())
                &&VirulentWasteEvents.isVirulentDamage(p,p.damageSources().wither()),
                "Both poison and wither damage sources are recognized while the slag toxin is active");
        List<net.minecraft.network.chat.Component> tooltip=new ArrayList<>();
        ItemStack sample=new ItemStack(AlchemyContent.VIRULENT_WASTE.get());
        sample.getItem().appendHoverText(sample,h.getLevel(),tooltip,TooltipFlag.NORMAL);
        h.assertTrue(tooltip.size()==1&&tooltip.get(0).getStyle().getColor()!=null
                &&tooltip.get(0).getStyle().getColor().getValue()==0xAAAAAA,"Virulent waste tooltip is gray");

        var advancement=h.getLevel().getServer().getAdvancements().getAdvancement(
                ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID,"alchemy/virulent_waste"));
        h.assertTrue(advancement!=null,"Virulent waste advancement is loaded");
        h.assertTrue(advancement!=null&&advancement.getCriteria().containsKey("ate_virulent_waste"),
                "Virulent waste advancement has its consume_item criterion");
        h.assertTrue(advancement!=null&&advancement.getDisplay()!=null&&advancement.getDisplay().shouldAnnounceChat(),
                "Virulent waste advancement announces to chat");
        var fooled=h.getLevel().getServer().getAdvancements().getAdvancement(
                ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID,"alchemy/being_fooled"));
        h.assertTrue(fooled!=null&&fooled.getCriteria().containsKey("fooled"),
                "Being fooled advancement is loaded with its manual criterion");
        h.assertTrue(fooled!=null&&fooled.getDisplay()!=null&&fooled.getDisplay().shouldAnnounceChat(),
                "Being fooled advancement announces to chat");

        // Keep damage-test subjects above the shared test-template layer so neighboring test structures cannot
        // suffocate them while the tests run in the same batch.
        var target=h.spawn(EntityType.VILLAGER,new BlockPos(2,20,2));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setHealth(target.getMaxHealth());
        VirulentWasteItem.applyEffects(target);
        var wounded=h.spawn(EntityType.VILLAGER,new BlockPos(4,20,2));
        wounded.setNoAi(true);
        wounded.setNoGravity(true);
        wounded.setHealth(14.0F);
        VirulentWasteItem.applyEffects(wounded);
        for(long delay:new long[]{2,12,22,32,42,52}) h.runAfterDelay(delay,() -> {
            if(wounded.isAlive()) wounded.heal(1.0F);
        });
        var doomed=h.spawn(EntityType.VILLAGER,new BlockPos(1,20,2));
        doomed.setNoAi(true);
        doomed.setNoGravity(true);
        doomed.setHealth(13.0F);
        VirulentWasteItem.applyEffects(doomed);
        for(long delay:new long[]{2,12,22}) h.runAfterDelay(delay,() -> {
            if(doomed.isAlive()) doomed.heal(1.0F);
        });
        h.runAfterDelay(55,() -> {
            h.assertTrue(wounded.isAlive(),"Seven hearts is above two thirds of max health, so it is not executed");
            h.assertTrue(wounded.getHealth()>0.0F&&wounded.getHealth()<=2.0F,
                    "The non-execute branch suppresses health near the floor despite natural regeneration; health="+wounded.getHealth());
        });
        h.runAfterDelay(160,() -> {
            h.assertTrue(target.isAlive(),"A full-health twenty-health target survives the toxin");
            h.assertTrue(target.getHealth()>0.0F&&target.getHealth()<=2.0F,
                    "The toxin is strong but nonlethal above two thirds; remaining health="+target.getHealth());
            h.assertTrue(wounded.isAlive(),"Seven hearts is not in the execute range and survives at low health");
            h.assertTrue(!doomed.isAlive(),"Below two thirds of max health, natural regeneration cannot save the target from execution");
            h.succeed();
        });
    }
    @GameTest(template="alchemy_test",timeoutTicks=80) public static void virulentWasteBypassesProtections(GameTestHelper h) {
        var resistant=h.spawn(EntityType.VILLAGER,new BlockPos(1,20,1));
        resistant.setNoAi(true);
        resistant.setNoGravity(true);
        resistant.setHealth(2.0F);
        resistant.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,200,4));
        VirulentWasteItem.applyEffects(resistant);

        var totem=h.spawn(EntityType.VILLAGER,new BlockPos(3,20,1));
        totem.setNoAi(true);
        totem.setNoGravity(true);
        totem.setHealth(2.0F);
        totem.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.TOTEM_OF_UNDYING));
        VirulentWasteItem.applyEffects(totem);

        h.runAfterDelay(30,() -> {
            h.assertTrue(!resistant.isAlive(),"Resistance V does not save a low-health target from virulent waste");
            h.assertTrue(!totem.isAlive(),"A Totem of Undying does not save a low-health target from virulent waste");
            h.succeed();
        });
    }
    @GameTest(template="alchemy_test",timeoutTicks=80) public static void virulentWasteQualifiesForBeingFooled(GameTestHelper h) {
        var player=net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"virulent_award_test"));
        player.setHealth(13.0F);
        player.getInventory().setItem(1,new ItemStack(Items.TOTEM_OF_UNDYING));
        VirulentWasteItem.applyEffects(player);
        var source=player.damageSources().wither();
        var damage=new net.minecraftforge.event.entity.living.LivingDamageEvent(player,source,0.75F);
        VirulentWasteEvents.onLivingDamage(damage);
        h.assertTrue(damage.getAmount()==1.0F,"Fatal virulent damage ignores protection");
        h.assertTrue(VirulentWasteEvents.qualifiesForBeingFooled(player,source),
                "Being fooled qualification counts a Totem of Undying carried anywhere in the player's inventory");
        h.assertTrue(!VirulentWasteEvents.qualifiesForBeingFooled(player,player.damageSources().generic()),
                "Being fooled is limited to the slag's poison/wither damage");
        h.succeed();
    }
}
