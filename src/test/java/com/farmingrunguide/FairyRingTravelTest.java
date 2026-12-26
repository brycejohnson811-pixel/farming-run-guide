package com.farmingrunguide;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class FairyRingTravelTest
{
    private static Snapshot max(Map<String,Integer> bag,boolean lumbyElite)
    {return new Snapshot(99,99,99,99,Book.ARCEUUS,EnumSet.allOf(Quest.class),true,true,lumbyElite,true,true,true,bag,Map.of());}

    private static TravelCatalog.Leg fastest(Options o)
    {
        return TravelCatalog.available(max(Map.of(),true),o).get(Site.MORYTANIA).stream().min(Comparator.comparingInt(leg->leg.seconds)).orElseThrow();
    }

    @Test public void fairyRingIsTheNextChoiceWithoutAnEctophial()
    {
        Options o=new Options();for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        assertEquals(Family.ECTOPHIAL,fastest(o).family);
        o.access.put(Family.ECTOPHIAL,Access.OFF);
        assertEquals(Family.POH_FAIRY,fastest(o).family);assertTrue(fastest(o).title.endsWith("ALQ"));
        o.access.put(Family.POH_FAIRY,Access.OFF);
        assertTrue(TravelCatalog.available(max(Map.of(),true),o).get(Site.MORYTANIA).stream().anyMatch(leg->leg.title.equals("Ardougne cloak → fairy ring ALQ")));
        assertTrue(fastest(o).title.startsWith("Fenkenstrain's Castle"));
    }

    private static TravelCatalog.Leg cloak(Map<String,Integer> bag,boolean lumbyElite)
    {
        return TravelCatalog.available(max(bag,lumbyElite),new Options()).get(Site.MORYTANIA).stream()
            .filter(leg->leg.family==Family.CLOAK_FAIRY).findFirst().orElse(null);
    }

    @Test public void anyOwnedArdougneCloakUnlocksTheRingAndAddsAStaffWhenNeeded()
    {
        assertNull(cloak(Map.of(),true));
        for(int tier=1;tier<=4;tier++)assertEquals(needs(ARDY_CLOAK,1),cloak(Map.of("ardougne cloak "+tier,1),true).supplies);
        assertEquals(needs(ARDY_CLOAK,1,FAIRY_STAFF,1),cloak(Map.of("ardougne cloak 1",1),false).supplies);
    }

    @Test public void oneCloakCoversTheFarmAndMonasteryTeleports()
    {
        Options o=new Options();TravelCatalog.Leg ring=cloak(Map.of("ardougne cloak 3",1),true);
        TravelCatalog.Leg farm=new TravelCatalog.Leg(Site.ARDOUGNE,"Ardougne cloak → Farm","",8,Family.ARDOUGNE,needs(ARDY,1));
        RunPlanner.Step a=step(ring,o),b=step(farm,o);
        assertEquals(Integer.valueOf(1),RunPlanner.pack(List.of(a,a),o).get(ARDY_CLOAK));
        Map<Need,Integer> both=RunPlanner.pack(List.of(a,b),o);
        assertEquals(Integer.valueOf(1),both.get(ARDY));assertFalse(both.containsKey(ARDY_CLOAK));
    }

    @Test public void guideGoesFromCloakToRingToFarm()
    {
        TravelCatalog.Leg leg=cloak(Map.of("ardougne cloak 1",1),false);Options o=new Options();
        GuideProgress.Task task=new GuideProgress.Task(step(leg,o),0,GuideProgress.Kind.HERB,0,1,o.herb,o.compost,false);
        GuideTravel travel=new GuideTravel();
        GuideTravel.Stage stage=travel.update(task,new WorldPoint(3095,3244,0),false);
        assertEquals(GuideTravel.Mode.TELEPORT,stage.mode);assertSame(ARDY_CLOAK,stage.item);
        stage=travel.update(task,GuideTravelCatalog.MONASTERY,false);
        assertEquals(GuideTravel.Mode.FAIRY,stage.mode);assertEquals(GuideTravelCatalog.MONASTERY_RING,stage.target);
        assertEquals("Fairy ring DJP → ALQ",stage.instruction);
        assertEquals(GuideTravel.Mode.FAIRY,travel.update(task,GuideTravelCatalog.MONASTERY_RING,false).mode);
        stage=travel.update(task,GuideTravelCatalog.ring("ALQ"),false);
        assertEquals(GuideTravel.Mode.WALK,stage.mode);assertEquals(GuideTravelCatalog.farm(task),stage.target);
    }

    @Test public void civitasAndQuetzalBeatFairyRingsToOrtusFarm()
    {
        Options o=new Options();for(Family f:List.of(Family.SPELLS,Family.POH_FAIRY,Family.CLOAK_FAIRY))o.access.put(f,Access.CONFIRMED);
        Snapshot s=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,true,true,true,true,true,Map.of(),Map.of());
        List<TravelCatalog.Leg> legs=TravelCatalog.available(s,o).get(Site.ORTUS);
        assertEquals(3,legs.size());
        assertEquals("Civitas illa Fortis spell",legs.stream().min(Comparator.comparingInt(leg->leg.seconds)).orElseThrow().title);
    }

    @Test public void everyRingRouteHasAKnownDestination()
    {
        int routes=0;Options o=new Options();o.access.put(Family.CLOAK_FAIRY,Access.CONFIRMED);
        for(List<TravelCatalog.Leg> legs:TravelCatalog.available(max(Map.of(),true),o).values())for(TravelCatalog.Leg leg:legs)
            if(leg.family==Family.CLOAK_FAIRY){assertNotNull(GuideTravelCatalog.ring(GuideTravelCatalog.ringCode(leg)));routes++;}
        assertEquals(6,routes);
    }

    private static RunPlanner.Step step(TravelCatalog.Leg leg,Options o)
    {return new RunPlanner.Step(new RunPlanner.Candidate(leg.site,max(Map.of(),true),o),leg,o.herb);}
}
