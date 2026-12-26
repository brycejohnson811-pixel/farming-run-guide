package com.farmingrunguide;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class TravelOnlyHerbTest
{
    private static Options routeOnly()
    {
        Options o=new Options();o.runType=RunType.HERB_TRAVEL;o.autoHerb=true;
        o.herb=null;o.allotment=null;o.compost=Compost.BOTTOMLESS;o.waterAllotments=true;
        o.weissFire=true;o.varlamoreVisited=true;
        for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        return o;
    }
    private static Snapshot state(int farming,Map<String,Integer> bank,boolean elite)
    {
        return new Snapshot(farming,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),
            true,elite,true,true,true,true,Map.of(),bank);
    }

    @Test public void routesAllEligibleHerbsWithNoSeedsAndPacksOnlyTravelItems()
    {
        Options o=routeOnly();
        RunPlanner.Plan plan=RunPlanner.plan(state(99,Map.of(),true),o);
        assertEquals(10,plan.herbs);assertEquals(0,plan.allotments);
        assertEquals(10,plan.steps.size());
        Map<Need,Integer> expected=new LinkedHashMap<>();
        for(RunPlanner.Step step:plan.steps)
        {
            assertNull(step.herbCrop);
            step.leg.supplies.forEach((need,quantity)->expected.merge(need,quantity,need.unit==Unit.REUSABLE?Math::max:Integer::sum));
        }
        assertEquals(expected,plan.packing);
        assertFalse(plan.packing.isEmpty());
        assertFalse(plan.packing.containsKey(BUCKET));
        assertFalse(plan.packing.containsKey(reusable("Spade")));
        assertFalse(plan.packing.keySet().stream().anyMatch(SeedStock::isCropSeed));
        assertTrue(VaultNeeds.of(plan.packing,state(99,Map.of(),true)).isEmpty());
        RunPlanner.Plan withSeeds=RunPlanner.plan(state(99,Map.of("torstol seed",100),true),o);
        assertEquals(plan.packing,withSeeds.packing);assertEquals(plan.seconds,withSeeds.seconds);
    }

    @Test public void cropChoiceDoesNotLimitTravelModeButFarmingUnlocksStillDo()
    {
        Options o=routeOnly();o.autoHerb=false;o.herb=Crop.TORSTOL;
        RunPlanner.Plan low=RunPlanner.plan(state(9,Map.of(),false),o);
        assertTrue(low.herbs>0);
        assertTrue(low.steps.stream().noneMatch(step->step.patch.site==Site.GUILD||step.patch.site==Site.HARMONY));
        assertEquals(0,RunPlanner.plan(state(8,Map.of(),true),o).herbs);
    }

    @Test public void guideRetainsHerbTasksWithoutSeedOrCompostInstructions()
    {
        Options o=routeOnly();RunPlanner.Plan plan=RunPlanner.plan(state(99,Map.of(),true),o);
        GuideProgress progress=new GuideProgress(plan,o);
        int count=0;
        while(!progress.view().complete())
        {
            GuideProgress.Task task=progress.view().task;
            assertEquals(GuideProgress.Kind.HERB,task.kind);
            assertTrue(task.selfManaged());assertTrue(task.planting().isEmpty());assertTrue(task.care().isEmpty());
            assertEquals("Farm this patch using your own supplies.",task.instructions());
            assertNotNull(GuideTravelCatalog.farm(task));progress.next();count++;
        }
        assertEquals(10,count);assertEquals(10,progress.view().doneStops);
    }

    @Test public void normalHerbModeRemainsSeedDependent()
    {
        Options o=routeOnly();o.runType=RunType.HERBS;
        Snapshot scanned=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,true,true,true,true,true,
            Map.of(),Map.of(),RunePouchContents.EMPTY,RunePouchContents.EMPTY,Map.of(),true);
        assertEquals(0,RunPlanner.plan(scanned,o).herbs);
        RunPlanner.Plan plan=RunPlanner.plan(state(99,Map.of("torstol seed",2),true),o);
        assertEquals(2,plan.herbs);assertEquals(Integer.valueOf(2),plan.packing.get(item("Torstol seed")));
        assertTrue(plan.packing.containsKey(BUCKET));
    }

    @Test public void globalTrailHidesNumbers()
    {
        Map<String,Object> config=GuideGlobalPath.settings(false);
        assertEquals("Disabled",config.get("showTileCounter"));assertTrue((Boolean)config.get("drawTiles"));
    }
}
