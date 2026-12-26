package com.farmingrunguide;

import net.runelite.api.coords.WorldPoint;
import static com.farmingrunguide.FarmData.*;

/** Travel is driven by observed player location, not clicks, animation guesses, or game input. */
final class GuideTravel
{
    enum Mode { TELEPORT, HOUSE, WALK, QUETZAL, FAIRY }
    static final class Stage
    {
        final Mode mode; final WorldPoint target; final String instruction;
        final Need item; final GuideTravelCatalog.Spell spell;
        Stage(Mode mode,WorldPoint target,String instruction,Need item,GuideTravelCatalog.Spell spell)
        {this.mode=mode;this.target=target;this.instruction=instruction;this.item=item;this.spell=spell;}
        /** A walk to a transport the player must then use, rather than to the farm itself. */
        boolean transport(){return mode==Mode.QUETZAL||mode==Mode.FAIRY;}
    }
    private TravelCatalog.Leg leg;
    private boolean landed,houseEntered,quetzalDone,ringDone;

    Stage update(GuideProgress.Task task,WorldPoint position,boolean inHouse)
    {
        if(task.leg!=leg){leg=task.leg;landed=false;houseEntered=false;quetzalDone=false;ringDone=false;}
        WorldPoint farm=GuideTravelCatalog.farm(task);
        boolean atFarm=near(position,farm,22);
        if(atFarm){landed=true;quetzalDone=true;ringDone=true;}
        boolean fairy=leg.family==Family.CLOAK_FAIRY;
        if(fairy&&near(position,GuideTravelCatalog.ring(GuideTravelCatalog.ringCode(leg)),12)){landed=true;ringDone=true;}
        if(fairy&&near(position,GuideTravelCatalog.MONASTERY_RING,12))landed=true;
        if(leg.family==null)landed=true;
        if(GuideTravelCatalog.house(leg))
        {
            if(inHouse&&!landed){houseEntered=true;return new Stage(Mode.HOUSE,farm,"Use "+leg.title.replace("House → ",""),null,null);}
            if(houseEntered&&!inHouse)landed=true;
        }
        if(GuideTravelCatalog.fortis(leg)&&near(position,GuideTravelCatalog.HUNTER_QUETZAL,24))
        {landed=true;quetzalDone=true;}
        if(!landed)
            for(WorldPoint arrival:GuideTravelCatalog.arrivals(leg))
                if(near(position,arrival,GuideTravelCatalog.fortis(leg)?24:12)){landed=true;break;}
        if(!landed)
            return new Stage(Mode.TELEPORT,null,"Teleport: "+leg.title,GuideTravelCatalog.teleportItem(leg),
                leg.family==Family.SPELLS?GuideTravelCatalog.spell(leg):null);
        if(GuideTravelCatalog.fortis(leg)&&!quetzalDone)
            return new Stage(Mode.QUETZAL,GuideTravelCatalog.FORTIS_QUETZAL,"Travel with Renu → Hunter Guild",null,null);
        if(fairy&&!ringDone)
            return new Stage(Mode.FAIRY,GuideTravelCatalog.MONASTERY_RING,"Fairy ring DJP → "+GuideTravelCatalog.ringCode(leg),null,null);
        return new Stage(Mode.WALK,farm,"Walk to "+task.site.label,null,null);
    }

    static boolean near(WorldPoint a,WorldPoint b,int radius)
    {return a!=null&&b!=null&&a.getPlane()==b.getPlane()&&a.distanceTo2D(b)<=radius;}
    void walkFromHere(GuideProgress.Task task)
    {
        leg=task.leg;landed=true;houseEntered=false;quetzalDone=true;ringDone=true;
    }
    void clear(){leg=null;landed=false;houseEntered=false;quetzalDone=false;ringDone=false;}
}
