package com.farmingrunguide;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class RunPlannerTest
{
    private static Snapshot state(int farming,int magic,Book book,Set<Quest> quests,boolean elite,
                                  Map<String,Integer> bag,Map<String,Integer> bank)
    {
        return new Snapshot(farming,magic,99,99,book,quests,true,elite,true,true,true,true,bag,bank);
    }
    private static Snapshot maxed()
    {
        return state(99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,Map.of(),Map.of());
    }
    private static Options all()
    {
        Options o=new Options();o.herb=Crop.TORSTOL;o.allotment=Crop.SNAPE_GRASS;o.weissFire=true;o.varlamoreVisited=true;
        for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        return o;
    }

    @Test public void everyHerbAndAllotmentCanBeRoutedAndPacked()
    {
        Options o=all();o.compost=Compost.BOTTOMLESS;
        RunPlanner.Plan plan=RunPlanner.plan(maxed(),o);
        assertEquals(11,plan.steps.size());assertEquals(10,plan.herbs);assertEquals(17,plan.allotments);
        assertEquals(Integer.valueOf(10),plan.packing.get(item("Torstol seed")));
        assertEquals(Integer.valueOf(51),plan.packing.get(item("Snape grass seed")));
        assertEquals(Integer.valueOf(27),plan.packing.get(BUCKET));
        assertEquals(11,plan.steps.stream().map(x->x.patch.site).distinct().count());
        assertTrue(plan.seconds>0);
        assertEquals(Site.GUILD,plan.steps.get(plan.steps.size()-1).patch.site);
    }

    @Test public void guildChecksEachTierIndependently()
    {
        Options o=new Options();
        Snapshot l44=state(44,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        Snapshot l45=state(45,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        Snapshot l65=state(65,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        assertEquals("Farming level 45",Site.GUILD.allotmentLock(l44,o));
        assertNull(Site.GUILD.allotmentLock(l45,o));
        assertEquals("Farming level 65",Site.GUILD.herbLock(l45,o));
        assertNull(Site.GUILD.herbLock(l65,o));
    }

    @Test public void questDiaryAndManualUnlocksAreSeparate()
    {
        Options o=new Options();
        Snapshot empty=state(99,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        assertNotNull(Site.MORYTANIA.herbLock(empty,o));
        assertNotNull(Site.PRIF.allotmentLock(empty,o));
        assertNotNull(Site.TROLL.herbLock(empty,o));
        Snapshot harmony=state(99,99,Book.STANDARD,Set.of(Quest.THE_GREAT_BRAIN_ROBBERY),false,Map.of(),Map.of());
        assertEquals("Elite Morytania diary",Site.HARMONY.herbLock(harmony,o));
        assertNull(Site.HARMONY.allotmentLock(harmony,o));
        Snapshot weiss=state(99,99,Book.STANDARD,Set.of(Quest.MAKING_FRIENDS_WITH_MY_ARM),false,Map.of(),Map.of());
        assertTrue(Site.WEISS.herbLock(weiss,o).contains("Fire of Nourishment"));
        o.weissFire=true; assertNull(Site.WEISS.herbLock(weiss,o));
        assertNotNull(Site.WEISS.herbLock(empty,o));
        Snapshot ortus=state(99,99,Book.STANDARD,Set.of(Quest.CHILDREN_OF_THE_SUN),false,Map.of(),Map.of());
        assertNotNull(Site.ORTUS.herbLock(ortus,o));
        o.varlamoreVisited=true; assertNull(Site.ORTUS.herbLock(ortus,o));
    }

    @Test public void cropEligibilityIncludesNewerHuascaAndAllotmentLevels()
    {
        assertEquals(0,Crop.eligible(8,true).length);
        assertEquals(Crop.GUAM,Crop.eligible(9,true)[0]);
        assertEquals(Crop.HUASCA,Crop.eligible(65,true)[10]);
        assertEquals(Crop.SNAPE_GRASS,Crop.eligible(61,false)[7]);
        assertEquals(15,Crop.eligible(99,true).length);
        assertEquals(8,Crop.eligible(99,false).length);
    }

    @Test public void spellsRequireLiveBookAndMagicButTabletsDoNotRequireSpellLevel()
    {
        Options o=new Options();
        Snapshot standard=state(99,36,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        assertFalse(TravelCatalog.available(standard,o).get(Site.FALADOR).stream().anyMatch(l->l.family==Family.SPELLS));
        Snapshot tablet=state(99,1,Book.LUNAR,Set.of(),false,Map.of(),Map.of("falador teleport",1));
        assertTrue(TravelCatalog.available(tablet,o).get(Site.FALADOR).stream().anyMatch(l->l.family==Family.TABLETS));
        Snapshot spell=state(99,37,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        TravelCatalog.Leg leg=TravelCatalog.available(spell,o).get(Site.FALADOR).stream().filter(l->l.family==Family.SPELLS).findFirst().orElseThrow();
        assertEquals(Integer.valueOf(3),leg.supplies.get(item("Air rune")));
        assertEquals(Integer.valueOf(1),leg.supplies.get(item("Water rune")));
        assertEquals(Integer.valueOf(1),leg.supplies.get(item("Law rune")));
    }

    @Test public void detectionUsesBankAndInventoryButOffAlwaysExcludes()
    {
        Options o=new Options();Snapshot s=state(99,1,Book.UNKNOWN,Set.of(Quest.GHOSTS_AHOY),false,
            Map.of("skills necklace(1)",1),Map.of("ectophial",1,"skills necklace(3)",1));
        assertEquals(4,s.count(SKILLS));
        assertTrue(TravelCatalog.available(s,o).get(Site.MORYTANIA).stream().anyMatch(l->l.family==Family.ECTOPHIAL));
        o.access.put(Family.ECTOPHIAL,Access.OFF);
        assertFalse(TravelCatalog.available(s,o).get(Site.MORYTANIA).stream().anyMatch(l->l.family==Family.ECTOPHIAL));
    }

    @Test public void manualConfirmCannotBypassQuestOrSpellbook()
    {
        Options o=all();Snapshot s=state(99,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        assertFalse(TravelCatalog.available(s,o).get(Site.TROLL).stream().anyMatch(l->l.family==Family.BASALT));
        assertFalse(TravelCatalog.available(s,o).get(Site.PRIF).stream().anyMatch(l->l.family==Family.CRYSTAL));
        assertFalse(TravelCatalog.available(s,o).get(Site.HARMONY).stream().anyMatch(l->l.family==Family.SPELLS));
        assertFalse(TravelCatalog.available(s,o).get(Site.CATHERBY).stream().anyMatch(l->l.title.startsWith("Catherby spell")));
    }

    @Test public void oneNecklaceChargeGoesToLargestTimeSaving()
    {
        Snapshot s=maxed();Options o=all();
        List<RunPlanner.Candidate> sites=List.of(new RunPlanner.Candidate(Site.FALADOR,s,o),new RunPlanner.Candidate(Site.GUILD,s,o));
        Map<Site,List<TravelCatalog.Leg>> routes=new EnumMap<>(Site.class);
        routes.put(Site.FALADOR,List.of(leg(Site.FALADOR,Family.SKILLS,10),leg(Site.FALADOR,Family.TABLETS,25)));
        routes.put(Site.GUILD,List.of(leg(Site.GUILD,Family.SKILLS,10),leg(Site.GUILD,Family.TABLETS,80)));
        List<RunPlanner.Step> steps=RunPlanner.solve(sites,routes,s,null,1);
        assertEquals(2,steps.size());
        assertEquals(35,steps.stream().mapToInt(step->step.leg.seconds).sum());
        assertEquals(Site.GUILD,steps.stream().filter(step->step.leg.family==Family.SKILLS).findFirst().orElseThrow().patch.site);
    }

    @Test public void onlyOneMinigameTeleportCanBeUsed()
    {
        Snapshot s=maxed();Options o=all();
        List<RunPlanner.Candidate> sites=List.of(new RunPlanner.Candidate(Site.HOSIDIUS,s,o),new RunPlanner.Candidate(Site.HARMONY,s,o));
        Map<Site,List<TravelCatalog.Leg>> routes=new EnumMap<>(Site.class);
        routes.put(Site.HOSIDIUS,List.of(leg(Site.HOSIDIUS,Family.TITHE,10),leg(Site.HOSIDIUS,Family.TABLETS,40)));
        routes.put(Site.HARMONY,List.of(leg(Site.HARMONY,Family.TROUBLE,10),leg(Site.HARMONY,Family.TABLETS,70)));
        List<RunPlanner.Step> steps=RunPlanner.solve(sites,routes,s,null,0);
        assertEquals(50,steps.stream().mapToInt(step->step.leg.seconds).sum());
        assertEquals(1,steps.stream().mapToInt(step->step.leg.minigameUses()).sum());
    }

    @Test public void startsAtSelectedPatchAndIncludesValidWalkingConnections()
    {
        Snapshot s=maxed();Options o=all();
        for(Family f:Family.values())o.access.put(f,Access.OFF);
        o.startAt=Site.CATHERBY;
        RunPlanner.Plan p=RunPlanner.plan(s,o);
        assertEquals(2,p.steps.size());assertEquals(Site.CATHERBY,p.steps.get(0).patch.site);
        assertEquals(0,p.steps.get(0).leg.seconds);assertEquals(Site.ARDOUGNE,p.steps.get(1).patch.site);
        assertEquals(110,p.seconds);
    }

    @Test public void packingAggregatesRunesAndDoesNotDuplicateReusableTools()
    {
        Options o=all();o.toolsStored=true;o.compostStored=true;o.compost=Compost.ULTRA;
        o.runType=RunType.HERBS;Snapshot s=maxed();
        List<RunPlanner.Step> route=List.of(
            new RunPlanner.Step(new RunPlanner.Candidate(Site.FALADOR,s,o),
                new TravelCatalog.Leg(Site.FALADOR,"spell","",20,Family.SPELLS,needs(item("Law rune"),2,FAIRY_STAFF,1))),
            new RunPlanner.Step(new RunPlanner.Candidate(Site.CATHERBY,s,o),
                new TravelCatalog.Leg(Site.CATHERBY,"spell","",20,Family.SPELLS,needs(item("Law rune"),3,FAIRY_STAFF,1))));
        Map<Need,Integer> packing=RunPlanner.pack(route,o);
        assertEquals(Integer.valueOf(5),packing.get(item("Law rune")));
        assertEquals(Integer.valueOf(1),packing.get(FAIRY_STAFF));
        assertEquals(Integer.valueOf(2),packing.get(item("Torstol seed")));
        assertFalse(packing.containsKey(reusable("Spade")));
        assertFalse(packing.containsKey(item("Ultracompost")));
    }

    @Test public void noRouteWhenOfflineOrBelowCropLevel()
    {
        assertFalse(RunPlanner.plan(Snapshot.offline(),new Options()).ready);
        Options o=new Options();o.runType=RunType.HERBS;o.herb=Crop.GUAM;
        Snapshot s=state(8,99,Book.STANDARD,Set.of(),false,Map.of(),Map.of());
        assertTrue(RunPlanner.plan(s,o).steps.isEmpty());
    }

    private static TravelCatalog.Leg leg(Site site,Family family,int seconds)
    {return new TravelCatalog.Leg(site,"test","test",seconds,family,Map.of());}
}
