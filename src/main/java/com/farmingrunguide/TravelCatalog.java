package com.farmingrunguide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.runelite.api.Quest;
import static com.farmingrunguide.FarmData.*;

final class TravelCatalog
{
    private TravelCatalog() {}

    static final class Leg
    {
        final Site site;
        final String title, directions;
        final int seconds;
        final Family family;
        final Map<Need,Integer> supplies;
        Leg(Site site,String title,String directions,int seconds,Family family,Map<Need,Integer> supplies)
        { this.site=site; this.title=title; this.directions=directions; this.seconds=seconds; this.family=family; this.supplies=Map.copyOf(supplies); }
        int necklaceUses() { return family == Family.SKILLS ? 1 : 0; }
        int minigameUses() { return family == Family.TITHE || family == Family.TROUBLE ? 1 : 0; }
    }
    private static final Need AIR=item("Air rune"), WATER=item("Water rune"), EARTH=item("Earth rune"),
        FIRE=item("Fire rune"), LAW=item("Law rune"), ASTRAL=item("Astral rune"), BLOOD=item("Blood rune"),
        NATURE=item("Nature rune"), SOUL=item("Soul rune");
    static final Predicate<Snapshot> ANY=s -> true;

    static Map<Site,List<Leg>> available(Snapshot s,Options o)
    {
        Builder b=new Builder(s,o);
        // Falador
        b.portable(Site.FALADOR,Family.EXPLORER,EXPLORER,9,"Cabbage-port","Use cabbage-port; head north to the plots.",ANY);
        b.portable(Site.FALADOR,Family.GLORY,GLORY,45,"Glory → Draynor Village","From Draynor, follow the route north-west to the farm.",ANY);
        b.portable(Site.FALADOR,Family.SKILLS,SKILLS,54,"Skills necklace → Mining Guild","Exit toward southern Falador and follow the road to the farm.",ANY);
        b.portable(Site.FALADOR,Family.WEALTH,WEALTH,68,"Ring of wealth → Falador Park","Head south out of Falador, then to the allotments.",ANY);
        b.spellOrTab(Site.FALADOR,"Draynor Manor",Book.ARCEUUS,17,42,"Leave the manor grounds and head toward the farm to the west.",ANY,needs(EARTH,1,WATER,1,LAW,1));
        b.spellOrTab(Site.FALADOR,"Falador",Book.STANDARD,37,75,"Exit Falador through the southern gate and run to the plots.",ANY,needs(AIR,3,WATER,1,LAW,1));
        // Catherby
        b.spellOrTab(Site.CATHERBY,"Catherby",Book.LUNAR,87,14,"From Catherby bank, head to the fields immediately north.",q(Quest.LUNAR_DIPLOMACY),needs(WATER,10,ASTRAL,3,LAW,3));
        b.spellOrTab(Site.CATHERBY,"Camelot",Book.STANDARD,45,35,"Choose Camelot (not Seers' bank), then head east to Catherby farm.",ANY,needs(AIR,5,LAW,1));
        // Ardougne
        b.portable(Site.ARDOUGNE,Family.ARDOUGNE,ARDY,8,"Ardougne cloak → Farm","Choose the farm teleport. Check today's remaining uses.",ANY);
        b.portable(Site.ARDOUGNE,Family.SKILLS,SKILLS,37,"Skills necklace → Fishing Guild","Travel east/south-east from the guild to the farm.",ANY);
        b.spellOrTab(Site.ARDOUGNE,"Fishing Guild",Book.LUNAR,85,39,"From outside the Fishing Guild, travel toward the farm.",q(Quest.LUNAR_DIPLOMACY),needs(WATER,10,ASTRAL,3,LAW,3));
        b.fairy(Site.ARDOUGNE,"BLR",53,"From the Legends' Guild ring, head west toward the farm.",ANY);
        b.spellOrTab(Site.ARDOUGNE,"Ardougne",Book.STANDARD,51,63,"Head north-east from the market to the farm.",q(Quest.PLAGUE_CITY),needs(WATER,2,LAW,2));
        // Port Phasmatys
        b.portable(Site.MORYTANIA,Family.ECTOPHIAL,ECTOPHIAL,25,"Ectophial","Use and refill your ectophial, then go west to the farm.",q(Quest.GHOSTS_AHOY));
        b.spellOrTab(Site.MORYTANIA,"Fenkenstrain's Castle",Book.ARCEUUS,48,45,"Leave the castle area and head east to the farm.",q(Quest.PRIEST_IN_PERIL),needs(EARTH,1,LAW,1,SOUL,1));
        b.fairy(Site.MORYTANIA,"ALQ",44,"From the Haunted Woods ring, head north to the farm.",ANY);
        b.spellOrTab(Site.MORYTANIA,"Kharyrll",Book.ANCIENT,66,85,"From Canifis, travel east through Morytania to the farm.",q(Quest.DESERT_TREASURE_I),needs(BLOOD,1,LAW,2));
        // Hosidius
        b.portable(Site.HOSIDIUS,Family.XERIC,XERIC,16,"Xeric's Glade","Use the Glade destination and head to the nearby patches.",ANY);
        b.poh(Site.HOSIDIUS,Family.POH_HOSIDIUS,29,"House → Hosidius","Break a house tab, exit your Hosidius house and proceed to the farm.",ANY);
        b.portable(Site.HOSIDIUS,Family.MEMOIRS,MEMOIRS,40,"Lunch by the Lancalliums","Use the Hosidius entry; walk south-east to the farm.",q(Quest.THE_DEPTHS_OF_DESPAIR));
        b.manual(Site.HOSIDIUS,Family.TITHE,47,"Tithe Farm grouping teleport","Confirm you have visited and the shared cooldown is ready. Leave Tithe Farm and head to the plots.",s.farming>=34,Map.of());
        b.portable(Site.HOSIDIUS,Family.SKILLS,SKILLS,s.agility>=45?50:83,"Skills necklace → Woodcutting Guild",
            s.agility>=45?"Head east; use the river jump shortcut if available.":"Use the roads around the river to the farm.",ANY);
        b.fairy(Site.HOSIDIUS,"AKR",65,"From Hosidius vinery, head west to the farm.",ANY);
        b.spellOrTab(Site.HOSIDIUS,"Kourend Castle",Book.STANDARD,48,135,"Follow the roads south-east out of the castle to Hosidius.",q(Quest.CLIENT_OF_KOUREND),needs(FIRE,1,WATER,1,LAW,2));
        // Farming Guild
        b.portable(Site.GUILD,Family.FARM_CAPE,FARM_CAPE,9,"Farming cape","Teleport into the guild; go to the appropriate wing.",snap->snap.farming>=99);
        b.portable(Site.GUILD,Family.SKILLS,SKILLS,14,"Skills necklace → Farming Guild","Teleport into the guild; go to the appropriate wing.",ANY);
        b.poh(Site.GUILD,Family.POH_GUILD_TREE,26,"House → Farming Guild spirit tree","Use your house tab and spirit-tree network to the guild.",ANY);
        b.fairy(Site.GUILD,"CIR",55,"Head south-west from the Mount Karuulm ring to the guild.",ANY);
        b.spellOrTab(Site.GUILD,"Battlefront",Book.ARCEUUS,23,69,"Follow the road west toward the Farming Guild.",ANY,needs(EARTH,1,FIRE,1,LAW,1));
        // Troll Stronghold
        int stonySeconds=s.agility>=73?(s.fremHard?6:20):55;
        String stonyPath=s.agility>=73?(s.fremHard?"Use rooftop arrival; the patch is on the roof.":"Use the level-73 climbing-rock shortcut to reach the roof.")
            :"Use the Stronghold entrance and climb the ladder to the roof.";
        b.portable(Site.TROLL,Family.BASALT,item("Stony basalt"),stonySeconds,"Stony basalt",stonyPath,q(Quest.MAKING_FRIENDS_WITH_MY_ARM));
        b.poh(Site.TROLL,Family.POH_TROLL,stonySeconds+17,"House → Troll Stronghold portal",stonyPath,q(Quest.MAKING_FRIENDS_WITH_MY_ARM));
        b.spellOrTab(Site.TROLL,"Trollheim",Book.STANDARD,61,s.agility>=73?70:105,
            "Descend west toward the Stronghold; use the shortcut or interior ladder. Bring food if needed.",q(Quest.EADGARS_RUSE),needs(FIRE,2,LAW,2));
        // Weiss
        b.portable(Site.WEISS,Family.BASALT,item("Icy basalt"),9,"Icy basalt","Teleport to Weiss and walk to the herb patch.",q(Quest.MAKING_FRIENDS_WITH_MY_ARM));
        b.poh(Site.WEISS,Family.POH_WEISS,25,"House → Weiss portal","Use the Weiss portal and go to the herb patch.",q(Quest.MAKING_FRIENDS_WITH_MY_ARM));
        b.fairy(Site.WEISS,"DKS",105,"Head to Larry's boat on the coast, travel to Weiss and follow the path to its west-side farm.",q(Quest.MAKING_FRIENDS_WITH_MY_ARM));
        // Harmony
        b.spellOrTab(Site.HARMONY,"Harmony island",Book.ARCEUUS,65,12,"From the island arrival, head to the nearby patches.",q(Quest.THE_GREAT_BRAIN_ROBBERY),needs(LAW,1,NATURE,1,SOUL,1));
        b.poh(Site.HARMONY,Family.POH_HARMONY,28,"House → Harmony portal","Use the Harmony portal and head to the patches.",q(Quest.THE_GREAT_BRAIN_ROBBERY));
        b.portable(Site.HARMONY,Family.MOS_SCROLL,item("Mos le'harmless teleport"),65,"Mos le'Harmless scroll","Find Brother Tranquility and take his transport to Harmony Island.",q(Quest.THE_GREAT_BRAIN_ROBBERY));
        b.portable(Site.HARMONY,Family.ECTOPHIAL,ECTOPHIAL,125,"Ectophial → ship → Harmony","Refill the ectophial. Go to Port Phasmatys docks, travel with Bill Teach to Mos Le'Harmless, then use Brother Tranquility.",q(Quest.GHOSTS_AHOY));
        b.manual(Site.HARMONY,Family.TROUBLE,88,"Trouble Brewing grouping teleport","Confirm the shared cooldown is ready; leave the minigame and find Brother Tranquility in Mos Le'Harmless.",s.cooking>=40&&s.done(Quest.CABIN_FEVER),Map.of());
        // Prifddinas
        b.portable(Site.PRIF,Family.CRYSTAL,CRYSTAL,26,"Teleport crystal → Prifddinas","Select Prifddinas and head to the north-west allotments.",q(Quest.SONG_OF_THE_ELVES));
        b.poh(Site.PRIF,Family.POH_PRIF,32,"House → Prifddinas","Exit your Prifddinas house, then head to the allotments.",q(Quest.SONG_OF_THE_ELVES));
        // Ortus Farm
        b.portable(Site.ORTUS,Family.WHISTLE,WHISTLE,33,"Quetzal whistle → Hunter Guild","From the Hunter Guild arrival, run north to Ortus Farm.",q(Quest.TWILIGHTS_PROMISE));
        b.portable(Site.ORTUS,Family.HUNTER_CAPE,HUNTER_CAPE,33,"Hunter cape → Hunter Guild","Go north from the guild to Ortus Farm.",ANY);
        b.fairy(Site.ORTUS,"AJP",52,"From the Avium Savannah ring, head north-west to Ortus Farm.",q(Quest.CHILDREN_OF_THE_SUN));
        b.spellOrTab(Site.ORTUS,"Civitas illa Fortis",Book.STANDARD,54,45,"Take the city quetzal to Hunter Guild, then run north.",q(Quest.TWILIGHTS_PROMISE),needs(EARTH,1,FIRE,1,LAW,2));
        return b.legs;
    }

    static Leg connection(Site from,Site to,Snapshot s)
    {
        if ((from==Site.CATHERBY&&to==Site.ARDOUGNE)||(from==Site.ARDOUGNE&&to==Site.CATHERBY))
            return new Leg(to,"Run via Seers' Village",
                to==Site.ARDOUGNE?"Follow roads west through Seers' Village and south-west toward the Ardougne farm.":"Follow roads north-east toward Seers' Village, then east to Catherby.",
                110,null,Map.of());
        if (from==Site.MORYTANIA&&to==Site.HARMONY&&s.done(Quest.THE_GREAT_BRAIN_ROBBERY))
            return new Leg(to,"Ship from Port Phasmatys","Walk to Port Phasmatys docks, sail with Bill Teach, then use Brother Tranquility in Mos Le'Harmless.",110,null,Map.of());
        return null;
    }

    private static Predicate<Snapshot> q(Quest q) { return s->s.done(q); }

    private static final class Builder
    {
        final Snapshot s; final Options o;
        final Map<Site,List<Leg>> legs=new EnumMap<>(Site.class);
        Builder(Snapshot s,Options o) { this.s=s; this.o=o; for(Site site:Site.values()) legs.put(site,new ArrayList<>()); }

        void add(Site site,String title,String directions,int sec,Family f,Map<Need,Integer> supplies)
        { legs.get(site).add(new Leg(site,title,directions,sec,f,supplies)); }

        void portable(Site site,Family f,Need n,int sec,String label,String directions,Predicate<Snapshot> gate)
        {
            Access a=o.access(f);
            if (a!=Access.OFF && gate.test(s) && (a==Access.CONFIRMED||s.count(n)>0))
                add(site,label,directions,sec,f,needs(n,1));
        }
        void spellOrTab(Site site,String name,Book book,int magic,int sec,String directions,Predicate<Snapshot> gate,Map<Need,Integer> runes)
        {
            if (!gate.test(s)) return;
            if (o.access(Family.SPELLS)!=Access.OFF && s.book==book && s.magic>=magic)
                add(site,name+" spell",directions,sec+3,Family.SPELLS,runes);
            Need tablet=item(name+" teleport");
            portable(site,Family.TABLETS,tablet,sec,name+" tablet",directions,gate);
        }
        void manual(Site site,Family f,int sec,String name,String directions,boolean gate,Map<Need,Integer> supplies)
        { if(gate&&o.access(f)==Access.CONFIRMED) add(site,name,directions,sec,f,supplies); }
        void poh(Site site,Family f,int sec,String name,String directions,Predicate<Snapshot> gate)
        { manual(site,f,sec,name,directions,gate.test(s),needs(HOUSE_TAB,1)); }
        void fairy(Site site,String code,int sec,String directions,Predicate<Snapshot> gate)
        {
            boolean unlocked=s.done(Quest.FAIRYTALE_II__CURE_A_QUEEN)||o.fairyUnlocked;
            Map<Need,Integer> supplies=s.lumbyElite?needs(HOUSE_TAB,1):needs(HOUSE_TAB,1,FAIRY_STAFF,1);
            manual(site,Family.POH_FAIRY,sec,"House fairy ring → "+code,directions,unlocked&&gate.test(s),supplies);
            // The run from the monastery to ring DJP takes longer than reaching a ring inside the house.
            Access cloak=o.access(Family.CLOAK_FAIRY);
            if(unlocked&&gate.test(s)&&cloak!=Access.OFF&&(cloak==Access.CONFIRMED||s.count(ARDY_CLOAK)>0))
                add(site,"Ardougne cloak → fairy ring "+code,"Use the cloak's monastery teleport, run east to fairy ring DJP and choose "+code+". "+directions,
                    sec+8,Family.CLOAK_FAIRY,s.lumbyElite?needs(ARDY_CLOAK,1):needs(ARDY_CLOAK,1,FAIRY_STAFF,1));
        }
    }
}
