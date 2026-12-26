package com.farmingrunguide;

import java.awt.Point;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import javax.inject.Singleton;
import net.runelite.api.Quest;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID.MagicSpellbook;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class GuideTravelTest
{
    private static final WorldPoint BANK=new WorldPoint(3095,3244,0);

    private static Options options()
    {
        Options o=new Options();o.herb=Crop.RANARR;o.allotment=Crop.SNAPE_GRASS;
        o.weissFire=true;o.varlamoreVisited=true;o.fairyUnlocked=true;
        for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        return o;
    }
    private static Snapshot max(Book book)
    {return new Snapshot(99,99,99,99,book,EnumSet.allOf(Quest.class),true,true,true,true,true,true,Map.of(),Map.of());}

    private static GuideProgress.Task task(TravelCatalog.Leg leg,int ordinal)
    {
        Options o=options();
        RunPlanner.Candidate patch=new RunPlanner.Candidate(leg.site,max(Book.STANDARD),o);
        RunPlanner.Step step=new RunPlanner.Step(patch,leg,Crop.RANARR);
        return new GuideProgress.Task(step,0,GuideProgress.Kind.ALLOTMENT,ordinal,2,Crop.SNAPE_GRASS,Compost.ULTRA,false);
    }

    private static TravelCatalog.Leg leg(Site site,String title)
    {
        for(Book book:Book.values())
            for(TravelCatalog.Leg leg:TravelCatalog.available(max(book),options()).get(site))
                if(leg.title.equals(title))return leg;
        throw new AssertionError("Missing route "+title);
    }

    @Test public void fortisSpellThenQuetzalThenWalkThenNextPatch()
    {
        TravelCatalog.Leg leg=leg(Site.ORTUS,"Civitas illa Fortis spell");
        GuideProgress.Task first=task(leg,0);
        GuideTravel travel=new GuideTravel();
        GuideTravel.Stage stage=travel.update(first,BANK,false);
        assertEquals(GuideTravel.Mode.TELEPORT,stage.mode);
        assertEquals(MagicSpellbook.FORTIS_TELEPORT,stage.spell.widget);assertNull(stage.item);
        stage=travel.update(first,new WorldPoint(1681,3133,0),false);
        assertEquals(GuideTravel.Mode.QUETZAL,stage.mode);
        assertEquals(GuideTravelCatalog.FORTIS_QUETZAL,stage.target);
        assertEquals(GuideTravel.Mode.QUETZAL,travel.update(first,GuideTravelCatalog.FORTIS_QUETZAL,false).mode);
        stage=travel.update(first,GuideTravelCatalog.HUNTER_QUETZAL,false);
        assertEquals(GuideTravel.Mode.WALK,stage.mode);assertEquals(GuideTravelCatalog.farm(first),stage.target);
        assertEquals(GuideTravel.Mode.WALK,travel.update(task(leg,1),GuideTravelCatalog.farm(first),false).mode);
        GuideProgress.Task next=task(leg(Site.MORYTANIA,"Ectophial"),0);
        assertEquals(GuideTravel.Mode.TELEPORT,travel.update(next,GuideTravelCatalog.farm(first),false).mode);
        assertEquals(ECTOPHIAL,travel.update(next,GuideTravelCatalog.farm(first),false).item);
    }

    @Test public void chargedItemAndHouseTravelSelectOnlyActualTeleportItem()
    {
        GuideTravel travel=new GuideTravel();
        GuideProgress.Task item=task(leg(Site.HOSIDIUS,"Skills necklace → Woodcutting Guild"),0);
        GuideTravel.Stage stage=travel.update(item,BANK,false);
        assertEquals(SKILLS,stage.item);assertNull(stage.spell);
        assertTrue(stage.item.matcher.test("skills necklace(3)"));
        assertFalse(stage.item.matcher.test("skills necklace"));
        assertEquals(GuideTravel.Mode.WALK,travel.update(item,new WorldPoint(1662,3505,0),false).mode);
        GuideProgress.Task house=task(leg(Site.GUILD,"House → Farming Guild spirit tree"),0);
        assertSame(HOUSE_TAB,travel.update(house,BANK,false).item);
        assertEquals(GuideTravel.Mode.HOUSE,travel.update(house,new WorldPoint(1800,5700,0),true).mode);
        assertEquals(GuideTravel.Mode.WALK,travel.update(house,new WorldPoint(1251,3750,0),false).mode);
    }

    @Test public void everyCatalogLegHasAnActionOrTransportStage()
    {
        int checked=0;
        for(Book book:Book.values())
        {
            for(List<TravelCatalog.Leg> legs:TravelCatalog.available(max(book),options()).values())
                for(TravelCatalog.Leg leg:legs)
                {
                    assertNotNull(GuideTravelCatalog.farm(task(leg,0)));
                    if(leg.family==Family.SPELLS)
                    {assertNotNull(leg.title,GuideTravelCatalog.spell(leg));assertEquals(book,GuideTravelCatalog.spell(leg).book);}
                    else if(leg.family!=Family.TITHE&&leg.family!=Family.TROUBLE)
                        assertNotNull(leg.title,GuideTravelCatalog.teleportItem(leg));
                    if(!GuideTravelCatalog.house(leg))
                        assertFalse(leg.title,GuideTravelCatalog.arrivals(leg).isEmpty());
                    checked++;
                }
        }
        assertTrue(checked>40);
    }

    @Test public void startsAlreadyAtFarmWithoutRedundantTeleport()
    {
        GuideProgress.Task task=task(leg(Site.FALADOR,"Falador spell"),0);
        GuideTravel travel=new GuideTravel();
        assertEquals(GuideTravel.Mode.WALK,travel.update(task,GuideTravelCatalog.farm(task),false).mode);
    }

    @Test public void localFallbackRespectsBlockedTilesAndApproachesDistantGoal()
    {
        List<Point> route=GuidePath.toward(8,8,0,0,(x,y,dx,dy)->(dx==0||dy==0)&&!(x+dx==2&&y+dy<4),
            (x,y)->false,p->Math.max(Math.abs(p.x-15),Math.abs(p.y-3)));
        assertFalse(route.isEmpty());
        assertTrue(route.stream().noneMatch(p->p.x==2&&p.y<4));
        assertEquals(7,route.get(route.size()-1).x);
    }

    @Test public void globalWalkingKeepsItineraryTeleportsDisabledAndSceneIsShared()
    {
        Map<String,Object> config=GuideGlobalPath.settings(false);
        assertEquals(false,config.get("useTeleportationSpells"));
        assertEquals(false,config.get("teleportationItemsEnabled"));
        assertEquals(false,config.get("useTeleportationTablets"));
        assertEquals(true,config.get("drawTiles"));
        assertEquals("None",config.get("useTeleportationItems"));
        assertTrue(GuideScene.class.isAnnotationPresent(Singleton.class));
        assertTrue(GuideGlobalPath.class.isAnnotationPresent(Singleton.class));
    }
}
