package com.farmingrunguide;

import java.awt.Point;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.Tile;
import net.runelite.api.GameState;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;

/** Client-thread snapshot of the current local walking route. */
@Singleton
final class GuideScene
{
    private final Client client;
    private State state;
    private final GuideTravel travel=new GuideTravel();
    private final GuideGlobalPath global;

    static final class State
    {
        final GuideProgress.Task task;
        final GuidePatchLocator.Patch patch;
        final List<Point> route;
        final int baseX,baseY,plane,viewId;
        final boolean nearby,arrived,globalRoute,localOnly;
        final GuideTravel.Stage travel;
        State(GuideProgress.Task task,GuidePatchLocator.Patch patch,List<Point> route,WorldView world,boolean nearby,boolean arrived,GuideTravel.Stage travel,boolean globalRoute,boolean localOnly)
        {
            this.task=task;this.patch=patch;this.route=route;this.nearby=nearby;this.arrived=arrived;this.travel=travel;this.globalRoute=globalRoute;this.localOnly=localOnly;
            baseX=world.getBaseX();baseY=world.getBaseY();plane=world.getPlane();viewId=world.getId();
        }
        boolean matches(WorldView world,GuideProgress.Task task)
        {return this.task==task&&world!=null&&baseX==world.getBaseX()&&baseY==world.getBaseY()&&plane==world.getPlane()&&viewId==world.getId();}
    }

    @Inject GuideScene(Client client,GuideGlobalPath global){this.client=client;this.global=global;}

    void update(GuideProgress.View view)
    {
        state=null;
        if(view==null||view.complete()||client.getGameState()!=GameState.LOGGED_IN||client.getLocalPlayer()==null)
        {clear();return;}
        WorldView world=client.getTopLevelWorldView();
        if(world==null||client.getLocalPlayer().getWorldView()==null||client.getLocalPlayer().getWorldView().getId()!=world.getId())return;
        LocalPoint start=client.getLocalPlayer().getLocalLocation();
        if(start==null)return;
        WorldPoint raw=client.getLocalPlayer().getWorldLocation();
        WorldPoint position=world.isInstance()?WorldPoint.fromLocalInstance(client,start,world.getPlane()):raw;
        GuideTravel.Stage stage=travel.update(view.task,position,world.isInstance()&&GuideTravelCatalog.house(view.task.leg));
        boolean nearby=position!=null&&position.getRegionID()==GuidePatchLocator.region(view.task.site);
        if(stage.mode==GuideTravel.Mode.TELEPORT)
        {
            global.clear();
            state=new State(view.task,null,List.of(),world,nearby,false,stage,false,false);
            return;
        }
        if(stage.mode==GuideTravel.Mode.HOUSE)
        {
            boolean routed=view.useGlobal&&global.route(stage.target,true);
            if(!view.useGlobal)global.clear();
            state=new State(view.task,null,List.of(),world,nearby,false,stage,routed,!routed);
            return;
        }
        GuidePatchLocator.Patch target=stage.mode==GuideTravel.Mode.WALK?GuidePatchLocator.find(client,world,view.task):null;
        CollisionData[] maps=world.getCollisionMaps();
        int plane=world.getPlane();
        List<Point> path=List.of();
        boolean arrived=false,routed=false,localOnly=false;
        // A world-map anchor is an area hint; only a live farming object gets a crop outline.
        if(maps!=null&&plane>=0&&plane<maps.length&&maps[plane]!=null&&maps[plane].getFlags()!=null
            &&world.getScene()!=null&&world.getScene().getTiles()!=null&&plane<world.getScene().getTiles().length)
        {
            int[][] flags=maps[plane].getFlags();
            Tile[][] tiles=world.getScene().getTiles()[plane];
            if(tiles!=null)
            {
                GuidePath.Move move=(x,y,dx,dy)->(target==null||!target.contains(x+dx,y+dy))
                    &&x+dx<tiles.length&&tiles[x+dx]!=null&&y+dy<tiles[x+dx].length&&tiles[x+dx][y+dy]!=null
                    &&new WorldArea(WorldPoint.fromScene(world,x,y,plane),1,1).canTravelInDirection(world,dx,dy);
                if(target!=null)
                {
                    GuidePath.Goal goal=(x,y)->canApproach(target,flags,x,y);
                    arrived=goal.reached(start.getSceneX(),start.getSceneY());
                    path=GuidePath.find(world.getSizeX(),world.getSizeY(),start.getSceneX(),start.getSceneY(),move,goal);
                }
                else if(stage.mode==GuideTravel.Mode.QUETZAL&&GuideTravel.near(position,stage.target,3))arrived=true;
                else if(view.task.kind==GuideProgress.Kind.CONNECTION&&GuideTravel.near(position,stage.target,12))arrived=true;

                if(!arrived&&path.isEmpty())
                {
                    WorldPoint destination=stage.target;
                    if(target!=null&&!world.isInstance())
                    {
                        Point middle=target.middle();
                        destination=WorldPoint.fromScene(world,middle.x,middle.y,plane);
                    }
                    if(view.useGlobal)routed=global.route(destination,false);
                    if(!routed&&destination!=null&&destination.getPlane()==plane&&!world.isInstance())
                    {
                        int tx=destination.getX()-world.getBaseX(),ty=destination.getY()-world.getBaseY();
                        // Don't imply an across-world shortcut, particularly on a different underground map.
                        if(raw!=null&&Math.abs(raw.getY()-destination.getY())<512&&Math.abs(raw.getX()-destination.getX())<512)
                        {
                            int radius=stage.mode==GuideTravel.Mode.QUETZAL?3:target==null?5:0;
                            GuidePath.Goal goal=(x,y)->Math.max(Math.abs(x-tx),Math.abs(y-ty))<=radius;
                            path=GuidePath.toward(world.getSizeX(),world.getSizeY(),start.getSceneX(),start.getSceneY(),move,goal,
                                p->Math.max(Math.abs(p.x-tx),Math.abs(p.y-ty)));
                        }
                        localOnly=true;
                    }
                }
            }
        }
        else if(view.useGlobal)routed=global.route(stage.target,false);
        if(!view.useGlobal||arrived||target!=null&&!path.isEmpty()&&!localOnly)global.clear();
        state=new State(view.task,target,path,world,nearby,arrived,stage,routed,localOnly);
    }

    /** Adjacent is not sufficient if a directional wall separates the player and crop. */
    static boolean canApproach(GuidePatchLocator.Patch patch,int[][] flags,int x,int y)
    {
        if(!patch.adjacent(x,y)||!inFlags(flags,x,y))return false;
        return reaches(patch,flags,x,y,x+1,y)||reaches(patch,flags,x,y,x-1,y)
            ||reaches(patch,flags,x,y,x,y+1)||reaches(patch,flags,x,y,x,y-1);
    }

    private static boolean reaches(GuidePatchLocator.Patch patch,int[][] flags,int x,int y,int tx,int ty)
    {
        if(!patch.contains(tx,ty)||!inFlags(flags,tx,ty))return false;
        int from,to;
        if(tx>x){from=CollisionDataFlag.BLOCK_MOVEMENT_EAST;to=CollisionDataFlag.BLOCK_MOVEMENT_WEST;}
        else if(tx<x){from=CollisionDataFlag.BLOCK_MOVEMENT_WEST;to=CollisionDataFlag.BLOCK_MOVEMENT_EAST;}
        else if(ty>y){from=CollisionDataFlag.BLOCK_MOVEMENT_NORTH;to=CollisionDataFlag.BLOCK_MOVEMENT_SOUTH;}
        else {from=CollisionDataFlag.BLOCK_MOVEMENT_SOUTH;to=CollisionDataFlag.BLOCK_MOVEMENT_NORTH;}
        return (flags[x][y]&from)==0&&(flags[tx][ty]&to)==0;
    }

    private static boolean inFlags(int[][] flags,int x,int y)
    {return x>=0&&y>=0&&x<flags.length&&flags[x]!=null&&y<flags[x].length;}

    State current(GuideProgress.View view)
    {
        if(client.getGameState()!=GameState.LOGGED_IN||view==null||view.complete())return null;
        return state!=null&&state.matches(client.getTopLevelWorldView(),view.task)?state:null;
    }

    void walkFromHere(GuideProgress.View view)
    {
        if(view==null||view.complete())return;
        travel.walkFromHere(view.task);update(view);
    }
    void clear(){state=null;travel.clear();global.clear();}
}
