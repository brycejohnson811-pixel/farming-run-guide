package com.farmingrunguide;

import java.awt.Point;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class GuideProgressTest
{
    private static Options options()
    {
        Options o=new Options();o.autoHerb=true;o.herb=Crop.RANARR;o.allotment=Crop.SNAPE_GRASS;
        o.compost=Compost.BOTTOMLESS;o.waterAllotments=true;o.weissFire=true;o.varlamoreVisited=true;
        for(Family f:Family.values())o.access.put(f,Access.CONFIRMED);
        return o;
    }
    private static Snapshot stock()
    {
        return new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),true,true,true,true,true,true,
            Map.of("torstol seed",1,"kwuarm seed",9),Map.of());
    }

    @Test public void followsFrozenRouteAndMixedSeeds()
    {
        Options o=options();RunPlanner.Plan plan=RunPlanner.plan(stock(),o);
        GuideProgress progress=new GuideProgress(plan,o);
        int herbs=0,allotments=0,torstol=0,kwuarm=0,previousStop=0;
        while(!progress.view().complete())
        {
            GuideProgress.Task task=progress.view().task;
            assertEquals(plan.steps.get(task.stop).patch.site,task.site);
            assertTrue(task.stop>=previousStop);previousStop=task.stop;
            if(task.kind==GuideProgress.Kind.HERB)
            {
                herbs++;assertEquals(plan.steps.get(task.stop).herbCrop,task.crop);
                if(task.crop==Crop.TORSTOL)torstol++;if(task.crop==Crop.KWUARM)kwuarm++;
                assertFalse(task.water);
            }
            else if(task.kind==GuideProgress.Kind.ALLOTMENT)
            {
                allotments++;assertEquals(Crop.SNAPE_GRASS,task.crop);assertTrue(task.water);
                assertEquals("Plant 3 × Snape grass seed",task.planting());
            }
            assertEquals(Compost.BOTTOMLESS,task.compost);
            progress.next();
        }
        assertEquals(plan.herbs,herbs);assertEquals(plan.allotments,allotments);
        assertEquals(1,torstol);assertEquals(9,kwuarm);
        assertEquals(plan.steps.size(),progress.view().doneStops);
        progress.back();assertFalse(progress.view().complete());progress.next();assertTrue(progress.view().complete());
    }

    @Test public void checklistAndBackStaySynchronized()
    {
        Options o=options();GuideProgress p=new GuideProgress(RunPlanner.plan(stock(),o),o);
        Site first=p.view().task.site;
        p.next();p.back();assertEquals(0,p.view().doneTasks);
        p.setStopDone(first,true);assertTrue(p.isStopDone(first));assertEquals(1,p.view().doneStops);
        assertNotEquals(first,p.view().task.site);
        p.setStopDone(first,false);assertEquals(first,p.view().task.site);assertEquals(0,p.view().doneStops);
    }

    @Test public void connectionOnlyStillHasManualTask()
    {
        Options o=options();RunPlanner.Plan plan=RunPlanner.plan(stock(),o);
        RunPlanner.Step original=plan.steps.get(0);
        RunPlanner.Candidate connection=new RunPlanner.Candidate(original.patch,0);
        // Use a herb-only stop as a zero-crop travel waypoint.
        for(RunPlanner.Step step:plan.steps)if(step.patch.allotments==0)
        {original=step;connection=new RunPlanner.Candidate(step.patch,0);break;}
        assertEquals(0,connection.count());
        RunPlanner.Step step=new RunPlanner.Step(connection,original.leg);
        GuideProgress p=new GuideProgress(new RunPlanner.Plan(List.of(connection),List.of(step),Map.of(),0,true),o);
        assertEquals(GuideProgress.Kind.CONNECTION,p.view().task.kind);
        p.next();assertTrue(p.view().complete());
    }

    @Test public void locatorPrefersExpectedTransmitAndDoesNotGuessPartialScene()
    {
        Options o=options();RunPlanner.Step step=RunPlanner.plan(stock(),o).steps.stream()
            .filter(s->s.patch.site==Site.GUILD).findFirst().get();
        GuideProgress.Task first=new GuideProgress.Task(step,0,GuideProgress.Kind.ALLOTMENT,0,2,o.allotment,o.compost,true);
        GuideProgress.Task second=new GuideProgress.Task(step,0,GuideProgress.Kind.ALLOTMENT,1,2,o.allotment,o.compost,true);
        GuidePatchLocator.Patch a=new GuidePatchLocator.Patch(10,10,11,15,VarbitID.FARMING_TRANSMIT_C);
        GuidePatchLocator.Patch b=new GuidePatchLocator.Patch(20,20,21,25,VarbitID.FARMING_TRANSMIT_D);
        assertSame(a,GuidePatchLocator.choose(List.of(b,a),first));
        assertSame(b,GuidePatchLocator.choose(List.of(a,b),second));
        assertNull(GuidePatchLocator.choose(List.of(a),second));
        assertNull(GuidePatchLocator.choose(List.of(a,new GuidePatchLocator.Patch(30,30,31,35,a.bit)),first));
        assertEquals(4922,GuidePatchLocator.region(Site.GUILD));
        assertTrue(GuidePatchLocator.matchesName(GuideProgress.Kind.HERB,"Herbs"));
        assertFalse(GuidePatchLocator.matchesName(GuideProgress.Kind.ALLOTMENT,"Flower patch"));
        assertTrue(a.adjacent(9,12));assertFalse(a.adjacent(10,11));assertFalse(a.adjacent(9,9));
    }

    @Test public void adjacentTileAcrossWallIsNotAnApproach()
    {
        int[][] flags=new int[6][6];
        GuidePatchLocator.Patch patch=new GuidePatchLocator.Patch(2,2,3,3,-1);
        assertTrue(GuideScene.canApproach(patch,flags,1,2));
        flags[1][2]=net.runelite.api.CollisionDataFlag.BLOCK_MOVEMENT_EAST;
        assertFalse(GuideScene.canApproach(patch,flags,1,2));
        assertTrue(GuideScene.canApproach(patch,flags,2,1));
        assertFalse(GuideScene.canApproach(patch,flags,2,2));
    }

    @Test public void pathRoutesAroundBlockedTilesAndStopsAtGoal()
    {
        GuidePath.Move move=(x,y,dx,dy)->(dx==0||dy==0)&&!(x+dx==2&&y+dy<4);
        List<Point> path=GuidePath.find(6,6,0,0,move,(x,y)->x==4&&y==0);
        assertEquals(new Point(4,0),path.get(path.size()-1));
        assertEquals(12,path.size());
        assertTrue(path.stream().noneMatch(p->p.x==2&&p.y<4));
        assertTrue(GuidePath.find(6,6,0,0,(x,y,dx,dy)->false,(x,y)->x==4&&y==0).isEmpty());
        assertTrue(GuidePath.find(6,6,1,1,move,(x,y)->x==1&&y==1).isEmpty());
    }
}
