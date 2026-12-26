/*
 * Copyright (c) 2018, NotFoxtrot <https://github.com/NotFoxtrot>
 * Copyright (c) 2018 Abex
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *     list of conditions and the following disclaimer.
 *  2. Redistributions in binary form must reproduce the above copyright notice,
 *     this list of conditions and the following disclaimer in the documentation
 *     and/or other materials provided with the distribution.
 *
 *  THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 *  ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 *  WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 *  DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 *  ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 *  (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 *  LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 *  ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 *  (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 *  SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.farmingrunguide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import static com.farmingrunguide.FarmData.Site;
import static com.farmingrunguide.GuideProgress.Kind;

/** Finds the actual loaded farming objects, not estimated world coordinates.
 * Site region IDs and local farming transmit slot assignments follow RuneLite's
 * open-source Time Tracking FarmingWorld table. See README for provenance.
 */
final class GuidePatchLocator
{
    private static final Set<Integer> HERBS=Set.of(
        ObjectID.FARMING_HERB_PATCH_1,ObjectID.FARMING_HERB_PATCH_2,ObjectID.FARMING_HERB_PATCH_3,
        ObjectID.FARMING_HERB_PATCH_4,ObjectID.FARMING_HERB_PATCH_5,ObjectID.FARMING_HERB_PATCH_6,ObjectID.MYARM_HERBPATCH);
    private static final Set<Integer> ALLOTMENTS=Set.of(
        ObjectID.FARMING_VEG_PATCH_1,ObjectID.FARMING_VEG_PATCH_2,ObjectID.FARMING_VEG_PATCH_3,
        ObjectID.FARMING_VEG_PATCH_4,ObjectID.FARMING_VEG_PATCH_5,ObjectID.FARMING_VEG_PATCH_6,
        ObjectID.FARMING_VEG_PATCH_7,ObjectID.FARMING_VEG_PATCH_8,ObjectID.FARMING_VEG_PATCH_9,
        ObjectID.FARMING_VEG_PATCH_10,ObjectID.FARMING_VEG_PATCH_11);

    static int region(Site site)
    {
        switch(site)
        {
            case FALADOR:return 12083;
            case CATHERBY:return 11062;
            case ARDOUGNE:return 10548;
            case MORYTANIA:return 14391;
            case HOSIDIUS:return 6967;
            case ORTUS:return 6192;
            case TROLL:return 11321;
            case WEISS:return 11325;
            case HARMONY:return 15148;
            case PRIF:return 13151;
            case GUILD:return 4922;
            default:throw new IllegalArgumentException("Unknown site");
        }
    }

    static int expectedBit(GuideProgress.Task task)
    {
        if(task.kind==Kind.HERB)
        {
            switch(task.site)
            {
                case TROLL:case WEISS:return VarbitID.FARMING_TRANSMIT_A;
                case HARMONY:return VarbitID.FARMING_TRANSMIT_B;
                case GUILD:return VarbitID.FARMING_TRANSMIT_E;
                default:return VarbitID.FARMING_TRANSMIT_D;
            }
        }
        if(task.kind==Kind.ALLOTMENT)
            return task.site==Site.GUILD?(task.ordinal==0?VarbitID.FARMING_TRANSMIT_C:VarbitID.FARMING_TRANSMIT_D)
                :(task.ordinal==0?VarbitID.FARMING_TRANSMIT_A:VarbitID.FARMING_TRANSMIT_B);
        return -1;
    }

    static boolean matchesName(Kind kind,String name)
    {
        if(name==null)return false;
        String n=name.trim().toLowerCase(Locale.ROOT);
        if(kind==Kind.HERB)return n.equals("herb patch")||n.equals("herbs")||n.equals("herb");
        return kind==Kind.ALLOTMENT&&(n.equals("allotment")||n.equals("allotment patch"));
    }

    static final class Patch
    {
        final int minX,minY,maxX,maxY,bit;
        /** Occupied scene tiles. Allotments are L-shaped, so the bounds alone are not the footprint. */
        final Set<java.awt.Point> tiles;
        Patch(int minX,int minY,int maxX,int maxY,int bit){this(rectangle(minX,minY,maxX,maxY),bit);}
        private Patch(Set<java.awt.Point> tiles,int bit)
        {
            this.tiles=tiles;this.bit=bit;
            minX=tiles.stream().mapToInt(p->p.x).min().getAsInt();maxX=tiles.stream().mapToInt(p->p.x).max().getAsInt();
            minY=tiles.stream().mapToInt(p->p.y).min().getAsInt();maxY=tiles.stream().mapToInt(p->p.y).max().getAsInt();
        }
        private static Set<java.awt.Point> rectangle(int minX,int minY,int maxX,int maxY)
        {
            Set<java.awt.Point> result=new HashSet<>();
            for(int x=minX;x<=maxX;x++)for(int y=minY;y<=maxY;y++)result.add(new java.awt.Point(x,y));
            return result;
        }
        boolean adjacent(int x,int y)
        {return !contains(x,y)&&(contains(x-1,y)||contains(x+1,y)||contains(x,y-1)||contains(x,y+1));}
        boolean contains(int x,int y){return tiles.contains(new java.awt.Point(x,y));}
        /** The occupied tile nearest the middle of the bounds; the middle itself can lie outside an L shape. */
        java.awt.Point middle()
        {
            return tiles.stream().min(Comparator.<java.awt.Point>comparingInt(p->Math.abs(2*p.x-minX-maxX)+Math.abs(2*p.y-minY-maxY))
                .thenComparingInt(p->p.x).thenComparingInt(p->p.y)).get();
        }
        private boolean touches(Patch other)
        {return tiles.stream().anyMatch(p->other.contains(p.x,p.y)||other.adjacent(p.x,p.y));}
        private Patch with(Patch other)
        {Set<java.awt.Point> all=new HashSet<>(tiles);all.addAll(other.tiles);return new Patch(all,bit);}
        String key(){return minX+":"+minY+":"+maxX+":"+maxY;}
    }

    private GuidePatchLocator(){}

    /** The game builds each allotment from many one-tile objects that share a farming slot. */
    static List<Patch> join(List<Patch> pieces)
    {
        List<Patch> joined=new ArrayList<>();
        for(Patch piece:pieces)
        {
            Patch whole=piece;
            if(farmingSlot(piece.bit))for(int i=joined.size()-1;i>=0;i--)
                if(joined.get(i).bit==whole.bit&&whole.touches(joined.get(i)))whole=joined.remove(i).with(whole);
            joined.add(whole);
        }
        return joined;
    }

    private static boolean farmingSlot(int bit){return bit>=VarbitID.FARMING_TRANSMIT_A&&bit<=VarbitID.FARMING_TRANSMIT_E;}

    static Patch choose(List<Patch> pieces,GuideProgress.Task task)
    {
        List<Patch> candidates=join(pieces);
        // Prefer the live object whose farming transform slot identifies this exact patch.
        int bit=expectedBit(task);
        List<Patch> exact=new ArrayList<>();
        for(Patch p:candidates)if(p.bit==bit)exact.add(p);
        if(exact.size()==1)return exact.get(0);
        if(exact.size()>1)return null;
        // Without transmit information, a single herb or both distinct allotments must
        // be present; never guess an unknown second allotment from a partial scene.
        if(candidates.size()!=task.count)return null;
        if(task.kind==Kind.ALLOTMENT&&task.count==2)
        {
            int otherBit=task.site==Site.GUILD?(task.ordinal==0?VarbitID.FARMING_TRANSMIT_D:VarbitID.FARMING_TRANSMIT_C)
                :(task.ordinal==0?VarbitID.FARMING_TRANSMIT_B:VarbitID.FARMING_TRANSMIT_A);
            Patch other=null;
            for(Patch p:candidates)if(p.bit==otherBit){if(other!=null)return null;other=p;}
            if(other!=null)return candidates.get(0)==other?candidates.get(1):candidates.get(0);
        }
        List<Patch> ordered=new ArrayList<>(candidates);
        ordered.sort(Comparator.comparingInt((Patch p)->p.minY).reversed().thenComparingInt(p->p.minX));
        return ordered.get(task.ordinal);
    }

    static Patch find(Client client,WorldView world,GuideProgress.Task task)
    {
        if(task.kind==Kind.CONNECTION||world.getScene()==null)return null;
        int[] regions=world.getMapRegions();
        if(!world.isInstance()&&regions!=null&&java.util.Arrays.stream(regions).noneMatch(r->r==region(task.site)))return null;
        Tile[][][] planes=world.getScene().getTiles();
        int plane=world.getPlane();
        if(planes==null||plane<0||plane>=planes.length||planes[plane]==null)return null;
        List<Patch> candidates=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(Tile[] column:planes[plane])
        {
            if(column==null)continue;
            for(Tile tile:column)
            {
                if(tile==null)continue;
                WorldPoint loc=world.isInstance()?WorldPoint.fromLocalInstance(client,tile.getLocalLocation(),plane):tile.getWorldLocation();
                if(loc==null||loc.getRegionID()!=region(task.site))continue;
                GameObject[] objects=tile.getGameObjects();
                if(objects!=null)for(GameObject obj:objects)
                    add(client,task,obj,seen,candidates);
                add(client,task,tile.getGroundObject(),seen,candidates);
            }
        }
        return choose(candidates,task);
    }

    private static void add(Client client,GuideProgress.Task task,TileObject obj,Set<String> seen,List<Patch> candidates)
    {
        if(obj==null)return;
        LocalPoint local=obj.getLocalLocation();
        if(local==null)return;
        int minX=local.getSceneX(),minY=local.getSceneY(),maxX=minX,maxY=minY;
        if(obj instanceof GameObject)
        {
            Point min=((GameObject)obj).getSceneMinLocation(),max=((GameObject)obj).getSceneMaxLocation();
            if(min!=null&&max!=null){minX=min.getX();minY=min.getY();maxX=max.getX();maxY=max.getY();}
        }
        WorldView world=client.getTopLevelWorldView();
        if(minX<0||minY<0||maxX>=world.getSizeX()||maxY>=world.getSizeY()||maxX<minX||maxY<minY)return;
        if(!seen.add(obj.getId()+":"+minX+":"+minY+":"+maxX+":"+maxY))return;
        int id=obj.getId();
        boolean known=task.kind==Kind.HERB?HERBS.contains(id):ALLOTMENTS.contains(id);
        if(!known&&(HERBS.contains(id)||ALLOTMENTS.contains(id)))return;
        ObjectComposition def=client.getObjectDefinition(id);
        if(def==null)return;
        int bit=def.getVarbitId();
        // The slot identifies the patch within its farm region, whatever crop name is currently shown.
        boolean match=known||bit==expectedBit(task)||matchesName(task.kind,def.getName());
        if(!match&&farmingSlot(bit)&&def.getImpostorIds()!=null)
        {
            ObjectComposition actual=def.getImpostor();
            match=actual!=null&&matchesName(task.kind,actual.getName());
        }
        if(!match)return;
        Patch patch=new Patch(minX,minY,maxX,maxY,bit);
        for(int i=0;i<candidates.size();i++)
        {
            Patch existing=candidates.get(i);
            if(existing.key().equals(patch.key()))
            {
                if(patch.bit==expectedBit(task))candidates.set(i,patch);
                return;
            }
        }
        candidates.add(patch);
    }
}
