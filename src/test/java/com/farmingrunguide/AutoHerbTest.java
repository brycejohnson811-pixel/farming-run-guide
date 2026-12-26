package com.farmingrunguide;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class AutoHerbTest
{
    private static Snapshot stock(int level,Map<String,Integer> bag,Map<String,Integer> bank,Map<String,Integer> vault,boolean seen)
    {
        return new Snapshot(level,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),
            true,true,true,true,true,true,bag,bank,RunePouchContents.EMPTY,RunePouchContents.EMPTY,vault,seen);
    }
    private static Options options(RunType type)
    {
        Options o=new Options();o.autoHerb=true;o.runType=type;o.weissFire=true;o.varlamoreVisited=true;
        for(Family family:Family.values())o.access.put(family,Access.CONFIRMED);
        return o;
    }

    @Test public void combinesThreeSourcesInDescendingLevelOrder()
    {
        Snapshot s=stock(99,Map.of("torstol seed",1),
            Map.of("torstol seed",1,"dwarf weed seed",3),
            Map.of("torstol seed",2,"lantadyme seed",20),true);
        assertEquals(List.of(Crop.TORSTOL,Crop.TORSTOL,Crop.TORSTOL,Crop.TORSTOL,
            Crop.DWARF_WEED,Crop.DWARF_WEED,Crop.DWARF_WEED,Crop.LANTADYME,Crop.LANTADYME,Crop.LANTADYME),
            SeedStock.bestHerbs(s,10));
        RunPlanner.Plan plan=RunPlanner.plan(s,options(RunType.HERBS));
        assertEquals(10,plan.herbs);
        assertEquals(Integer.valueOf(4),plan.packing.get(item("Torstol seed")));
        assertEquals(Integer.valueOf(3),plan.packing.get(item("Dwarf weed seed")));
        assertEquals(Integer.valueOf(3),plan.packing.get(item("Lantadyme seed")));
        assertEquals(10,plan.steps.stream().filter(step->step.herbCrop!=null).count());
        int previous=100;
        for(RunPlanner.Step step:plan.steps)if(step.herbCrop!=null)
        {assertTrue(previous>=step.herbCrop.level);previous=step.herbCrop.level;}
    }

    @Test public void ignoresLockedCropsEvenWhenPlentiful()
    {
        Snapshot s=stock(64,Map.of("torstol seed",100),Map.of("huasca seed",100,"snapdragon seed",2),
            Map.of("kwuarm seed",20),true);
        assertEquals(List.of(Crop.SNAPDRAGON,Crop.SNAPDRAGON,Crop.KWUARM,Crop.KWUARM,Crop.KWUARM),
            SeedStock.bestHerbs(s,5));
    }

    @Test public void doesNotAllocateUnscannedVaultOrNonSeedItems()
    {
        Snapshot s=stock(99,Map.of("torstol",500),Map.of("grimy torstol",200),Map.of("torstol seed",10),false);
        assertTrue(SeedStock.bestHerbs(s,10).isEmpty());
        RunPlanner.Plan plan=RunPlanner.plan(s,options(RunType.HERBS));
        assertTrue(plan.steps.stream().allMatch(step->step.herbCrop==null));
        assertTrue(plan.packing.keySet().stream().noneMatch(SeedStock::isCropSeed));
        assertEquals(0,SeedStock.vaultCount(s,item("Torstol seed")));
    }

    @Test public void unscannedStorageStillRoutesEveryHerbPatch()
    {
        Snapshot s=stock(99,Map.of(),Map.of(),Map.of(),false);
        assertEquals(10,RunPlanner.plan(s,options(RunType.HERBS)).herbs);
        RunPlanner.Plan both=RunPlanner.plan(s,options(RunType.BOTH));
        assertEquals(10,both.herbs);assertEquals(17,both.allotments);
        assertEquals(Integer.valueOf(27),both.packing.get(item("Ultracompost")));
    }

    @Test public void fullyScannedEmptyStockStillPlansNoHerbs()
    {
        assertTrue(RunPlanner.plan(stock(99,Map.of(),Map.of(),Map.of(),true),options(RunType.HERBS)).steps.isEmpty());
    }

    @Test public void carriedSeedsLimitTheRunWithoutAnyScan()
    {
        RunPlanner.Plan plan=RunPlanner.plan(stock(99,Map.of("ranarr seed",4),Map.of(),Map.of(),false),options(RunType.HERBS));
        assertEquals(4,plan.herbs);assertEquals(Integer.valueOf(4),plan.packing.get(item("Ranarr seed")));
    }

    @Test public void seedBoxFillsPatchesBeyondKnownSeeds()
    {
        for(String box:List.of("seed box","open seed box"))
        {
            RunPlanner.Plan plan=RunPlanner.plan(stock(99,Map.of(box,1,"ranarr seed",4),Map.of(),Map.of(),true),options(RunType.HERBS));
            assertEquals(10,plan.herbs);assertEquals(Integer.valueOf(4),plan.packing.get(item("Ranarr seed")));
            assertEquals(6,plan.steps.stream().filter(step->step.herbCrop==null).mapToInt(step->step.patch.herbs).sum());
        }
    }

    @Test public void onlyRoutesPlantableHerbsWhenStockIsLimited()
    {
        Snapshot s=stock(99,Map.of(),Map.of("ranarr seed",2),Map.of("tarromin seed",1),true);
        RunPlanner.Plan plan=RunPlanner.plan(s,options(RunType.HERBS));
        assertEquals(3,plan.herbs);
        assertEquals(Integer.valueOf(2),plan.packing.get(item("Ranarr seed")));
        assertEquals(Integer.valueOf(1),plan.packing.get(item("Tarromin seed")));
        assertEquals(Integer.valueOf(3),plan.packing.get(item("Ultracompost")));
        assertTrue(plan.steps.stream().filter(step->step.patch.herbs>0).allMatch(step->step.herbCrop!=null));
        assertTrue(plan.steps.size()<=10);
    }

    @Test public void shortageDoesNotRemoveAvailableAllotments()
    {
        Snapshot s=stock(99,Map.of("torstol seed",1),Map.of(),Map.of(),true);
        RunPlanner.Plan plan=RunPlanner.plan(s,options(RunType.BOTH));
        assertEquals(1,plan.herbs);
        assertEquals(17,plan.allotments);
        assertEquals(Integer.valueOf(51),plan.packing.get(item("Potato seed")));
        assertEquals(Integer.valueOf(18),plan.packing.get(item("Ultracompost")));
    }

    @Test public void manualCropRemainsUnrestrictedByObservedStock()
    {
        Options o=options(RunType.HERBS);o.autoHerb=false;o.herb=Crop.RANARR;
        RunPlanner.Plan plan=RunPlanner.plan(stock(99,Map.of(),Map.of("torstol seed",100),Map.of(),true),o);
        assertEquals(10,plan.herbs);
        assertEquals(Integer.valueOf(10),plan.packing.get(item("Ranarr seed")));
        assertFalse(plan.packing.containsKey(item("Torstol seed")));
    }

    @Test public void withdrawalSplitAvoidsDoubleCountingAndBankFilterMatchesBankPortion()
    {
        Need seed=item("Torstol seed");
        Snapshot s=stock(99,Map.of("torstol seed",2),Map.of("torstol seed",3),Map.of("torstol seed",10),true);
        SeedStock.Withdrawal w=SeedStock.withdrawal(s,seed,10);
        assertEquals(3,w.bank);assertEquals(5,w.vault);assertEquals(0,w.missing);
        BankNeeds bank=BankNeeds.of(Map.of(seed,10),s);
        assertEquals("3",bank.label(-1,"torstol seed"));
        Snapshot withdrawn=stock(99,Map.of("torstol seed",5),Map.of(),Map.of("torstol seed",10),true);
        assertNull(BankNeeds.of(Map.of(seed,10),withdrawn).label(-1,"torstol seed"));
        assertEquals(5,SeedStock.withdrawal(withdrawn,seed,10).vault);
        assertEquals(SeedStock.bestHerbs(s,10),SeedStock.bestHerbs(withdrawn,10));
    }

    @Test public void vaultOnlyChangesAndSeenFlagInvalidateSnapshot()
    {
        Snapshot s=stock(99,Map.of(),Map.of(),Map.of("torstol seed",5),true);
        assertNotEquals(s,stock(99,Map.of(),Map.of(),Map.of("torstol seed",4),true));
        assertNotEquals(s,stock(99,Map.of(),Map.of(),Map.of("torstol seed",5),false));
        assertEquals(s,stock(99,Map.of(),Map.of(),Map.of("torstol seed",5),true));
        assertNull(BankNeeds.of(Map.of(item("Torstol seed"),5),s).label(-1,"torstol seed"));
    }

    @Test public void fewerSeedsPrioritizeFastestSinglePatch()
    {
        Snapshot s=stock(99,Map.of("torstol seed",1),Map.of(),Map.of(),true);
        Options o=options(RunType.HERBS);
        for(Family f:Family.values())o.access.put(f,Access.OFF);
        o.startAt=Site.CATHERBY;
        RunPlanner.Plan plan=RunPlanner.plan(s,o);
        assertEquals(1,plan.herbs);assertEquals(1,plan.steps.size());
        assertEquals(Site.CATHERBY,plan.steps.get(0).patch.site);
        assertEquals(0,plan.seconds);
    }
}
