package com.farmingrunguide;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

/** Real one-tile allotment layouts, as region-local tiles read from the game map. */
public class AllotmentShapeTest
{
    private static final String[] LAYOUTS={
        "ARDOUGNE A 38,49 38,50 38,51 39,49 39,50 39,51 40,50 40,51 41,50 41,51 42,50 42,51 43,50 43,51 44,50 44,51 45,50 45,51 46,50 46,51 47,50 47,51",
        "ARDOUGNE B 38,42 38,43 38,44 39,42 39,43 39,44 40,42 40,43 41,42 41,43 42,42 42,43 43,42 43,43 44,42 44,43 45,42 45,43 46,42 46,43 47,42 47,43",
        "CATHERBY A 53,10 53,11 53,12 54,10 54,11 54,12 55,11 55,12 56,11 56,12 57,11 57,12 58,11 58,12 59,11 59,12 60,11 60,12 61,11 61,12 62,11 62,12",
        "CATHERBY B 53,3 53,4 53,5 54,3 54,4 54,5 55,3 55,4 56,3 56,4 57,3 57,4 58,3 58,4 59,3 59,4 60,3 60,4 61,3 61,4 62,3 62,4",
        "FALADOR A 42,43 42,44 42,45 42,46 42,47 42,48 43,43 43,44 43,45 43,46 43,47 43,48 44,47 44,48 45,47 45,48 46,47 46,48",
        "FALADOR B 47,39 47,40 48,39 48,40 49,39 49,40 50,39 50,40 50,41 50,42 50,43 50,44 51,39 51,40 51,41 51,42 51,43 51,44",
        "GUILD C 51,20 51,21 51,22 51,23 51,24 52,20 52,21 52,22 52,23 52,24 53,20 53,21 54,20 54,21 55,20 55,21 56,20 56,21",
        "GUILD D 51,11 51,12 51,13 51,14 51,15 52,11 52,12 52,13 52,14 52,15 53,14 53,15 54,14 54,15 55,14 55,15 56,14 56,15",
        "HARMONY A 18,17 18,18 18,19 18,20 18,21 18,22",
        "HOSIDIUS A 5,38 5,39 6,38 6,39 7,38 7,39 8,38 8,39 9,38 9,39 10,34 10,35 10,36 10,37 10,38 10,39 11,34 11,35 11,36 11,37 11,38 11,39",
        "HOSIDIUS B 2,30 2,31 2,32 2,33 2,34 2,35 3,30 3,31 3,32 3,33 3,34 3,35 4,30 4,31 5,30 5,31 6,30 6,31 7,30 7,31",
        "MORYTANIA A 13,5 13,6 13,7 13,8 13,9 13,10 14,5 14,6 14,7 14,8 14,9 14,10 15,9 15,10 16,9 16,10 17,9 17,10",
        "MORYTANIA B 18,1 18,2 19,1 19,2 20,1 20,2 21,1 21,2 21,3 21,4 21,5 21,6 22,1 22,2 22,3 22,4 22,5 22,6",
        "ORTUS A 45,26 45,27 45,28 45,29 45,30 45,31 46,26 46,27 46,28 46,29 46,30 46,31 47,30 47,31 48,30 48,31 49,30 49,31",
        "ORTUS B 49,22 49,23 50,22 50,23 51,22 51,23 52,22 52,23 53,22 53,23 53,24 53,25 53,26 54,22 54,23 54,24 54,25 54,26",
        "PRIF A 24,21 24,22 24,23 24,24 25,21 25,22 25,23 25,24 26,23 26,24 27,23 27,24 28,23 28,24 29,23 29,24",
        "PRIF B 24,15 24,16 24,17 24,18 25,15 25,16 25,17 25,18 26,15 26,16 27,15 27,16 28,15 28,16 29,15 29,16",
    };

    private static List<GuidePatchLocator.Patch> pieces(String layout)
    {
        String[] parts=layout.split(" ");int bit=VarbitID.FARMING_TRANSMIT_A+parts[1].charAt(0)-'A';
        List<GuidePatchLocator.Patch> list=new ArrayList<>();
        for(int i=2;i<parts.length;i++)
        {
            String[] xy=parts[i].split(",");int x=Integer.parseInt(xy[0]),y=Integer.parseInt(xy[1]);
            list.add(new GuidePatchLocator.Patch(x,y,x,y,bit));
        }
        return list;
    }

    private static Set<Point> tiles(List<GuidePatchLocator.Patch> pieces)
    {Set<Point> all=new HashSet<>();for(GuidePatchLocator.Patch p:pieces)all.addAll(p.tiles);return all;}

    private static GuideProgress.Task task(Site site,int ordinal)
    {
        Options o=new Options();o.herb=Crop.RANARR;o.allotment=Crop.SNAPE_GRASS;o.weissFire=true;o.varlamoreVisited=true;
        for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        Snapshot stock=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,true,true,true,true,true,Map.of(),Map.of());
        RunPlanner.Step step=RunPlanner.plan(stock,o).steps.stream().filter(s->s.patch.site==site).findFirst().orElseThrow();
        return new GuideProgress.Task(step,0,GuideProgress.Kind.ALLOTMENT,ordinal,site.allotments,o.allotment,o.compost,false);
    }

    @Test public void everyAllotmentIsFoundWithItsExactShape()
    {
        assertEquals(17,LAYOUTS.length);
        for(Site site:Site.values())
        {
            List<GuidePatchLocator.Patch> all=new ArrayList<>();List<Set<Point>> shapes=new ArrayList<>();
            for(String layout:LAYOUTS)if(layout.startsWith(site.name()+" "))
            {all.addAll(pieces(layout));shapes.add(tiles(pieces(layout)));}
            assertEquals(site.name(),site.allotments,shapes.size());
            for(int seed=0;seed<20;seed++)
            {
                Collections.shuffle(all,new Random(seed));
                for(int i=0;i<shapes.size();i++)
                {
                    GuidePatchLocator.Patch patch=GuidePatchLocator.choose(all,task(site,i));
                    assertNotNull(site.name(),patch);assertEquals(site.name(),shapes.get(i),patch.tiles);
                    assertTrue(patch.tiles.contains(patch.middle()));
                }
            }
        }
    }

    @Test public void trailEndsBesideTheAllotmentAndNeverCrossesIt()
    {
        String layout=java.util.Arrays.stream(LAYOUTS).filter(s->s.startsWith("ORTUS B")).findFirst().orElseThrow();
        GuidePatchLocator.Patch patch=GuidePatchLocator.join(pieces(layout)).get(0);
        int[][] flags=new int[104][104];
        List<Point> path=GuidePath.find(104,104,60,18,(x,y,dx,dy)->!patch.contains(x+dx,y+dy),
            (x,y)->GuideScene.canApproach(patch,flags,x,y));
        assertFalse(path.isEmpty());Point end=path.get(path.size()-1);
        assertTrue(patch.adjacent(end.x,end.y));
        assertTrue(path.stream().noneMatch(p->patch.contains(p.x,p.y)));
    }

    @Test public void innerCornerCountsAsBesideButRespectsWalls()
    {
        String layout=java.util.Arrays.stream(LAYOUTS).filter(s->s.startsWith("ORTUS B")).findFirst().orElseThrow();
        GuidePatchLocator.Patch patch=GuidePatchLocator.join(pieces(layout)).get(0);
        int[][] flags=new int[104][104];
        // 52,24 is inside the bounding box but outside the L, touching soil to the east and south.
        assertFalse(patch.contains(52,24));assertTrue(GuideScene.canApproach(patch,flags,52,24));
        flags[52][24]=CollisionDataFlag.BLOCK_MOVEMENT_EAST;
        assertTrue(GuideScene.canApproach(patch,flags,52,24));
        flags[52][24]|=CollisionDataFlag.BLOCK_MOVEMENT_SOUTH;
        assertFalse(GuideScene.canApproach(patch,flags,52,24));
        // The flower patch in the middle of the farm is not part of the allotment.
        assertFalse(patch.contains(49,26));assertFalse(patch.adjacent(49,26));
    }
}
