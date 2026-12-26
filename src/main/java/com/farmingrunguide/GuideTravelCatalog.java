package com.farmingrunguide;

import java.util.List;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID.MagicSpellbook;
import static com.farmingrunguide.FarmData.*;

/** Route anchors, not guessed walkable tiles. The live patch locator supplies the final footprint.
 * Landing points checked against Shortest Path's public transport tables; farm anchors use OSRS Wiki map centers.
 */
final class GuideTravelCatalog
{
    static WorldPoint point(int x,int y){return new WorldPoint(x,y,0);}
    static final WorldPoint FORTIS_QUETZAL=point(1697,3140), HUNTER_QUETZAL=point(1585,3053),
        MONASTERY=point(2607,3221), MONASTERY_RING=point(2658,3230);
    static WorldPoint farm(GuideProgress.Task task)
    {
        switch(task.site)
        {
            case FALADOR:return point(3055,3308);
            case CATHERBY:return point(2810,3464);
            case ARDOUGNE:return point(2667,3375);
            case MORYTANIA:return point(3602,3526);
            case HOSIDIUS:return point(1735,3555);
            case ORTUS:return point(1586,3099);
            case TROLL:return point(2828,3696);
            case WEISS:return point(2847,3933);
            case HARMONY:return task.kind==GuideProgress.Kind.ALLOTMENT?point(3794,2836):point(3790,2838);
            case GUILD:return task.kind==GuideProgress.Kind.ALLOTMENT?point(1266,3730):point(1239,3727);
            case PRIF:return point(3291,6100);
            default:throw new IllegalArgumentException("Unknown farming site");
        }
    }

    static final class Spell
    {
        final int widget;final Book book;final List<WorldPoint> arrivals;
        Spell(int widget,Book book,WorldPoint... arrivals){this.widget=widget;this.book=book;this.arrivals=List.of(arrivals);}
    }
    static Spell spell(TravelCatalog.Leg leg)
    {
        String name=leg.title.replace(" spell","").replace(" tablet","");
        switch(name)
        {
            case "Falador":return new Spell(MagicSpellbook.FALADOR_TELEPORT,Book.STANDARD,point(2964,3378));
            case "Camelot":return new Spell(MagicSpellbook.CAMELOT_TELEPORT,Book.STANDARD,point(2757,3479),point(2726,3487));
            case "Ardougne":return new Spell(MagicSpellbook.ARDOUGNE_TELEPORT,Book.STANDARD,point(2662,3305));
            case "Catherby":return new Spell(MagicSpellbook.TELE_CATHER,Book.LUNAR,point(2801,3449));
            case "Fishing Guild":return new Spell(MagicSpellbook.TELE_FISH,Book.LUNAR,point(2613,3391));
            case "Draynor Manor":return new Spell(MagicSpellbook.TELEPORT_DRAYNOR_MANOR,Book.ARCEUUS,point(3109,3351));
            case "Fenkenstrain's Castle":return new Spell(MagicSpellbook.TELEPORT_FENKENSTRAIN_CASTLE,Book.ARCEUUS,point(3548,3529));
            case "Kharyrll":return new Spell(MagicSpellbook.ZAROSTELEPORT3,Book.ANCIENT,point(3494,3473));
            case "Kourend Castle":return new Spell(MagicSpellbook.KOUREND_TELEPORT,Book.STANDARD,point(1641,3673));
            case "Battlefront":return new Spell(MagicSpellbook.TELEPORT_BATTLEFRONT,Book.ARCEUUS,point(1347,3740));
            case "Trollheim":return new Spell(MagicSpellbook.TROLLHEIM_TELEPORT,Book.STANDARD,point(2890,3679));
            case "Harmony island":return new Spell(MagicSpellbook.TELEPORT_HARMONY_ISLAND,Book.ARCEUUS,point(3797,2866));
            case "Civitas illa Fortis":return new Spell(MagicSpellbook.FORTIS_TELEPORT,Book.STANDARD,point(1681,3133));
            default:return null;
        }
    }
    static boolean fortis(TravelCatalog.Leg leg){return leg.title.startsWith("Civitas illa Fortis");}
    static boolean house(TravelCatalog.Leg leg){return leg.family!=null&&leg.family.name().startsWith("POH_");}
    static String ringCode(TravelCatalog.Leg leg){return leg.title.substring(leg.title.lastIndexOf(' ')+1);}
    static WorldPoint ring(String code)
    {
        switch(code)
        {
            case "ALQ":return point(3597,3495);
            case "BLR":return point(2740,3351);
            case "AKR":return point(1826,3540);
            case "CIR":return point(1302,3762);
            case "AJP":return point(1651,3010);
            case "DKS":return point(2744,3719);
            default:throw new IllegalArgumentException("Unknown fairy ring "+code);
        }
    }
    static Need teleportItem(TravelCatalog.Leg leg)
    {
        if(leg.family==Family.CLOAK_FAIRY)return ARDY_CLOAK;
        if(house(leg))return HOUSE_TAB;
        if(leg.family==null||leg.family==Family.SPELLS||leg.family==Family.TITHE||leg.family==Family.TROUBLE)return null;
        return leg.supplies.size()==1?leg.supplies.keySet().iterator().next():null;
    }
    static List<WorldPoint> arrivals(TravelCatalog.Leg leg)
    {
        if(leg.family==null)return List.of();
        if(leg.family==Family.SPELLS||leg.family==Family.TABLETS)
        {Spell spell=spell(leg);return spell==null?List.of():spell.arrivals;}
        switch(leg.family)
        {
            case EXPLORER:return List.of(point(3052,3291));
            case ARDOUGNE:return List.of(point(2665,3374));
            case GLORY:return List.of(point(3105,3251));
            case WEALTH:return List.of(point(2995,3375));
            case SKILLS:
                switch(leg.site)
                {
                    case FALADOR:return List.of(point(3049,9763));
                    case ARDOUGNE:return List.of(point(2611,3390));
                    case HOSIDIUS:return List.of(point(1662,3505));
                    case GUILD:return List.of(point(1248,3719),point(1248,3725));
                    default:return List.of();
                }
            case CLOAK_FAIRY:return List.of(MONASTERY);
            case ECTOPHIAL:return List.of(point(3660,3522));
            case XERIC:return List.of(point(1752,3566));
            case MEMOIRS:return List.of(point(1714,3611));
            case FARM_CAPE:return List.of(point(1248,3725));
            case BASALT:return leg.site==Site.WEISS?List.of(point(2846,3938)):List.of(point(2845,3694),point(2837,3695));
            case WHISTLE:return List.of(HUNTER_QUETZAL);
            case HUNTER_CAPE:return List.of(point(1558,3046));
            case CRYSTAL:return List.of(point(3264,6066));
            case MOS_SCROLL:return List.of(point(3701,2996));
            case TITHE:return List.of(point(1792,3501));
            case TROUBLE:return List.of(point(3801,3015));
            default:return List.of();
        }
    }
    private GuideTravelCatalog(){}
}
