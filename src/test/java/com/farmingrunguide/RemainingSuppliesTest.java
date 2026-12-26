package com.farmingrunguide;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class RemainingSuppliesTest
{
    private static final Need LAW=item("Law rune");
    private static Options options(RunType type)
    {
        Options o=new Options();o.runType=type;o.herb=Crop.RANARR;o.allotment=Crop.SNAPE_GRASS;o.compost=Compost.ULTRA;
        o.waterAllotments=true;o.weissFire=true;o.varlamoreVisited=true;return o;
    }
    private static RunPlanner.Step step(Site site,Options o,Map<Need,Integer> supplies)
    {
        Snapshot s=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,true,true,true,true,true,Map.of(),Map.of());
        return new RunPlanner.Step(new RunPlanner.Candidate(site,s,o),
            new TravelCatalog.Leg(site,"Test","",1,Family.SPELLS,supplies),o.runType.travelOnly?null:o.herb);
    }
    private static GuideProgress progress(List<RunPlanner.Step> steps,Options o)
    {return new GuideProgress(new RunPlanner.Plan(List.of(),steps,RunPlanner.pack(steps,o),0,true),o);}

    @Test public void finishedPatchesAndTeleportsStopCounting()
    {
        Options o=options(RunType.BOTH);
        List<RunPlanner.Step> steps=List.of(step(Site.FALADOR,o,Map.of(LAW,1,SKILLS,1)),step(Site.CATHERBY,o,Map.of(LAW,1,SKILLS,1)));
        GuideProgress p=progress(steps,o);
        assertEquals(RunPlanner.pack(steps,o),RunPlanner.pack(p.remaining(),o));
        p.next();
        Map<Need,Integer> left=RunPlanner.pack(p.remaining(),o);
        assertEquals(Integer.valueOf(1),left.get(LAW));
        assertEquals(Integer.valueOf(1),left.get(SKILLS));
        assertEquals(Integer.valueOf(1),left.get(item("Ranarr seed")));
        assertEquals(Integer.valueOf(12),left.get(item("Snape grass seed")));
        assertEquals(Integer.valueOf(5),left.get(item("Ultracompost")));
        p.next();
        assertEquals(Integer.valueOf(9),RunPlanner.pack(p.remaining(),o).get(item("Snape grass seed")));
        p.back();p.back();
        assertEquals(RunPlanner.pack(steps,o),RunPlanner.pack(p.remaining(),o));
    }

    @Test public void lastHerbStopDropsAllotmentSuppliesAndCompletionDropsEverything()
    {
        Options o=options(RunType.BOTH);
        GuideProgress p=progress(List.of(step(Site.FALADOR,o,Map.of(LAW,1)),step(Site.TROLL,o,Map.of())),o);
        p.setStopDone(Site.FALADOR,true);
        Map<Need,Integer> left=RunPlanner.pack(p.remaining(),o);
        assertFalse(left.containsKey(item("Snape grass seed")));assertFalse(left.containsKey(WATER_CAN));
        assertFalse(left.containsKey(LAW));assertTrue(left.containsKey(reusable("Spade")));
        p.next();
        assertTrue(p.view().complete());assertTrue(RunPlanner.pack(p.remaining(),o).isEmpty());
    }

    @Test public void stopsCheckedOutOfOrderKeepEarlierSupplies()
    {
        Options o=options(RunType.HERB_TRAVEL);
        GuideProgress p=progress(List.of(step(Site.TROLL,o,Map.of(LAW,2)),step(Site.CATHERBY,o,Map.of(LAW,1,ECTOPHIAL,1)),
            step(Site.WEISS,o,Map.of(ECTOPHIAL,1))),o);
        p.setStopDone(Site.CATHERBY,true);
        assertEquals(Map.of(LAW,2,ECTOPHIAL,1),RunPlanner.pack(p.remaining(),o));
    }

    @Test public void connectionOnlyRemainderNeedsNoFarmingTools()
    {
        Options o=options(RunType.HERBS);
        RunPlanner.Step full=step(Site.CATHERBY,o,Map.of(LAW,1));
        RunPlanner.Step link=new RunPlanner.Step(new RunPlanner.Candidate(full.patch,0),full.leg);
        GuideProgress p=progress(List.of(step(Site.TROLL,o,Map.of()),link),o);
        p.next();
        assertEquals(Map.of(LAW,1),RunPlanner.pack(p.remaining(),o));
    }
}
