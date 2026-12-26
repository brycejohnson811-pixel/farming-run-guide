package com.farmingrunguide;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Quest;

final class FarmData
{
    private FarmData() {}

    enum RunType
    {
        BOTH("Herbs + allotments", true, true),
        HERBS("Herbs only", true, false),
        ALLOTMENTS("Allotments only", false, true),
        HERB_TRAVEL("Herbs - travel only", true, false, true);
        final String label;
        final boolean herbs, allotments, travelOnly;
        RunType(String label, boolean herbs, boolean allotments)
        { this(label,herbs,allotments,false); }
        RunType(String label, boolean herbs, boolean allotments, boolean travelOnly)
        { this.label = label; this.herbs = herbs; this.allotments = allotments; this.travelOnly=travelOnly; }
        @Override public String toString() { return label; }
    }

    enum Crop
    {
        GUAM("Guam", "Guam seed", 9, true), MARRENTILL("Marrentill", "Marrentill seed", 14, true),
        TARROMIN("Tarromin", "Tarromin seed", 19, true), HARRALANDER("Harralander", "Harralander seed", 26, true),
        RANARR("Ranarr", "Ranarr seed", 32, true), TOADFLAX("Toadflax", "Toadflax seed", 38, true),
        IRIT("Irit", "Irit seed", 44, true), AVANTOE("Avantoe", "Avantoe seed", 50, true),
        KWUARM("Kwuarm", "Kwuarm seed", 56, true), SNAPDRAGON("Snapdragon", "Snapdragon seed", 62, true),
        HUASCA("Huasca", "Huasca seed", 65, true), CADANTINE("Cadantine", "Cadantine seed", 67, true),
        LANTADYME("Lantadyme", "Lantadyme seed", 73, true), DWARF_WEED("Dwarf weed", "Dwarf weed seed", 79, true),
        TORSTOL("Torstol", "Torstol seed", 85, true),
        POTATO("Potato", "Potato seed", 1, false), ONION("Onion", "Onion seed", 5, false),
        CABBAGE("Cabbage", "Cabbage seed", 7, false), TOMATO("Tomato", "Tomato seed", 12, false),
        SWEETCORN("Sweetcorn", "Sweetcorn seed", 20, false), STRAWBERRY("Strawberry", "Strawberry seed", 31, false),
        WATERMELON("Watermelon", "Watermelon seed", 47, false), SNAPE_GRASS("Snape grass", "Snape grass seed", 61, false);
        final String label, seed;
        final int level;
        final boolean herb;
        Crop(String label, String seed, int level, boolean herb)
        { this.label = label; this.seed = seed; this.level = level; this.herb = herb; }
        @Override public String toString() { return label + " (Lv " + level + ")"; }
        static Crop[] eligible(int level, boolean herb)
        { return Arrays.stream(values()).filter(c -> c.herb == herb && c.level <= level).toArray(Crop[]::new); }
    }

    enum Site
    {
        FALADOR("South Falador", 1, 2), CATHERBY("Catherby", 1, 2), ARDOUGNE("North Ardougne", 1, 2),
        MORYTANIA("Port Phasmatys", 1, 2), HOSIDIUS("Hosidius", 1, 2),
        ORTUS("Ortus Farm", 1, 2), TROLL("Troll Stronghold", 1, 0), WEISS("Weiss", 1, 0),
        HARMONY("Harmony Island", 1, 1), PRIF("Prifddinas", 0, 2), GUILD("Farming Guild", 1, 2);
        final String label;
        final int herbs, allotments;
        Site(String label, int herbs, int allotments)
        { this.label = label; this.herbs = herbs; this.allotments = allotments; }
        @Override public String toString() { return label; }

        String regionLock(Snapshot s, Options o)
        {
            switch (this)
            {
                case MORYTANIA: return s.done(Quest.PRIEST_IN_PERIL) ? null : "Priest in Peril";
                case ORTUS:
                    if (!s.done(Quest.CHILDREN_OF_THE_SUN)) return "Children of the Sun";
                    return s.done(Quest.TWILIGHTS_PROMISE) || o.varlamoreVisited ? null : "First Varlamore visit (confirm in Travel)";
                case TROLL: return s.done(Quest.MY_ARMS_BIG_ADVENTURE) ? null : "My Arm's Big Adventure";
                case WEISS:
                    if (!s.done(Quest.MAKING_FRIENDS_WITH_MY_ARM)) return "Making Friends with My Arm";
                    return o.weissFire ? null : "Build Fire of Nourishment; confirm in Travel";
                case HARMONY: return s.done(Quest.THE_GREAT_BRAIN_ROBBERY) ? null : "The Great Brain Robbery";
                case PRIF: return s.done(Quest.SONG_OF_THE_ELVES) ? null : "Song of the Elves";
                default: return null;
            }
        }

        String herbLock(Snapshot s, Options o)
        {
            if (herbs == 0) return "No herb patch";
            if (s.farming < 9) return "Farming level 9";
            String region = regionLock(s, o);
            if (region != null) return region;
            if (this == GUILD && s.farming < 65) return "Farming level 65";
            if (this == HARMONY && !s.moryElite) return "Elite Morytania diary";
            return null;
        }

        String allotmentLock(Snapshot s, Options o)
        {
            if (allotments == 0) return "No allotment patch";
            if (s.farming < 1) return "Farming level 1";
            String region = regionLock(s, o);
            if (region != null) return region;
            if (this == GUILD && s.farming < 45) return "Farming level 45";
            return null;
        }
    }

    enum Access { AUTO, CONFIRMED, OFF;
        @Override public String toString() {
            return this == AUTO ? "Auto" : this == CONFIRMED ? "Confirmed" : "Off";
        }
    }
    enum Family
    {
        SPELLS("Current spellbook"), TABLETS("Teleport tablets"), EXPLORER("Explorer's ring 2–4"),
        ARDOUGNE("Ardougne cloak 2–4"), ECTOPHIAL("Ectophial"), GLORY("Amulet of glory"),
        SKILLS("Skills necklace"), WEALTH("Ring of wealth"), XERIC("Xeric's talisman"),
        BASALT("Stony / icy basalt"), WHISTLE("Quetzal whistle"), HUNTER_CAPE("Hunter cape"),
        FARM_CAPE("Farming cape"), CRYSTAL("Teleport crystal"), MEMOIRS("Memoirs / book of the dead"),
        MOS_SCROLL("Mos le'harmless scroll"), POH_FAIRY("POH fairy ring (unlocked)"), CLOAK_FAIRY("Ardougne cloak → fairy ring DJP"),
        POH_HOSIDIUS("POH in Hosidius"), POH_TROLL("POH Troll Stronghold portal"),
        POH_WEISS("POH Weiss portal"), POH_HARMONY("POH Harmony portal"),
        POH_PRIF("POH in Prifddinas"), POH_GUILD_TREE("POH spirit tree to Farming Guild"),
        TITHE("Tithe Farm minigame teleport"), TROUBLE("Trouble Brewing minigame teleport");
        final String label;
        Family(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    enum Compost { ULTRA("Ultracompost"), SUPER("Supercompost"), BASIC("Compost"), BOTTOMLESS("Bottomless bucket"), NONE("None");
        final String label;
        Compost(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }
    enum Book { STANDARD, ANCIENT, LUNAR, ARCEUUS, UNKNOWN;
        static Book of(int v) { return v >= 0 && v < 4 ? values()[v] : UNKNOWN; }
    }

    static final class Snapshot
    {
        final int farming, magic, agility, cooking;
        final Book book;
        final Set<Quest> quests;
        final boolean loggedIn, moryElite, lumbyElite, fremHard, bankSeen, members;
        final Map<String,Integer> bag, bank, vault;
        final boolean vaultSeen;
        final RunePouchContents pouch, bankPouch;
        Snapshot(int farming, int magic, int agility, int cooking, Book book, Set<Quest> quests,
                 boolean loggedIn, boolean moryElite, boolean lumbyElite, boolean fremHard, boolean bankSeen, boolean members,
                 Map<String,Integer> bag, Map<String,Integer> bank)
        {
            this(farming,magic,agility,cooking,book,quests,loggedIn,moryElite,lumbyElite,fremHard,bankSeen,members,bag,bank,RunePouchContents.EMPTY);
        }
        Snapshot(int farming, int magic, int agility, int cooking, Book book, Set<Quest> quests,
                 boolean loggedIn, boolean moryElite, boolean lumbyElite, boolean fremHard, boolean bankSeen, boolean members,
                 Map<String,Integer> bag, Map<String,Integer> bank, RunePouchContents pouch)
        {
            this(farming,magic,agility,cooking,book,quests,loggedIn,moryElite,lumbyElite,fremHard,bankSeen,members,bag,bank,pouch,RunePouchContents.EMPTY);
        }
        Snapshot(int farming, int magic, int agility, int cooking, Book book, Set<Quest> quests,
                 boolean loggedIn, boolean moryElite, boolean lumbyElite, boolean fremHard, boolean bankSeen, boolean members,
                 Map<String,Integer> bag, Map<String,Integer> bank, RunePouchContents pouch, RunePouchContents bankPouch)
        {
            this(farming,magic,agility,cooking,book,quests,loggedIn,moryElite,lumbyElite,fremHard,bankSeen,members,
                 bag,bank,pouch,bankPouch,Map.of(),false);
        }
        Snapshot(int farming, int magic, int agility, int cooking, Book book, Set<Quest> quests,
                 boolean loggedIn, boolean moryElite, boolean lumbyElite, boolean fremHard, boolean bankSeen, boolean members,
                 Map<String,Integer> bag, Map<String,Integer> bank, RunePouchContents pouch, RunePouchContents bankPouch,
                 Map<String,Integer> vault,boolean vaultSeen)
        {
            this.pouch=Objects.requireNonNull(pouch);
            this.bankPouch=Objects.requireNonNull(bankPouch);
            this.vault=Map.copyOf(vault);this.vaultSeen=vaultSeen;
            this.farming=farming; this.magic=magic; this.agility=agility; this.cooking=cooking; this.book=book;
            this.quests=quests.isEmpty() ? EnumSet.noneOf(Quest.class) : EnumSet.copyOf(quests);
            this.loggedIn=loggedIn; this.moryElite=moryElite; this.lumbyElite=lumbyElite; this.fremHard=fremHard;
            this.bankSeen=bankSeen; this.members=members; this.bag=Map.copyOf(bag); this.bank=Map.copyOf(bank);
        }
        boolean done(Quest q) { return quests.contains(q); }
        int pouchCount(Need n) { return n.count(pouch.runes); }
        int packedCount(Need n) { return n.count(bag) + pouchCount(n); }
        int bankPouchCount(Need n) { return pouch.kind==RunePouchContents.Kind.NONE?n.count(bankPouch.runes):0; }
        int count(Need n) { return packedCount(n) + n.count(bank) + bankPouchCount(n); }
        static Snapshot offline() { return new Snapshot(0,0,0,0,Book.UNKNOWN,Collections.emptySet(),false,false,false,false,false,false,Map.of(),Map.of()); }
        @Override public boolean equals(Object other)
        {
            if (!(other instanceof Snapshot)) return false;
            Snapshot s=(Snapshot)other;
            return farming==s.farming && magic==s.magic && agility==s.agility && cooking==s.cooking && book==s.book
                && loggedIn==s.loggedIn && moryElite==s.moryElite && lumbyElite==s.lumbyElite && fremHard==s.fremHard && bankSeen==s.bankSeen
                && members==s.members && quests.equals(s.quests) && bag.equals(s.bag) && bank.equals(s.bank) && pouch.equals(s.pouch) && bankPouch.equals(s.bankPouch) && vaultSeen==s.vaultSeen && vault.equals(s.vault);
        }
        @Override public int hashCode() { return Objects.hash(farming,magic,agility,cooking,book,quests,loggedIn,moryElite,lumbyElite,fremHard,bankSeen,members,bag,bank,pouch,bankPouch,vault,vaultSeen); }
    }

    static final class Options
    {
        RunType runType=RunType.BOTH;
        Crop herb=Crop.RANARR, allotment=Crop.POTATO;
        boolean autoHerb;
        Compost compost=Compost.ULTRA;
        boolean weissFire, varlamoreVisited, toolsStored, waterAllotments, fairyUnlocked, compostStored;
        Site startAt;
        final EnumMap<Family,Access> access=new EnumMap<>(Family.class);
        Access access(Family f) { return access.getOrDefault(f, Access.AUTO); }
    }

    enum Unit { ITEMS, REUSABLE, CHARGES, VERIFY }
    static final class Need
    {
        final String key, label;
        final Unit unit;
        final Predicate<String> matcher;
        private static final Pattern CHARGE=Pattern.compile("\\([ti]?(\\d+)\\)$");
        Need(String key,String label,Unit unit,Predicate<String> matcher)
        { this.key=key; this.label=label; this.unit=unit; this.matcher=matcher; }
        static Need exact(String name,Unit unit)
        { String key=normalize(name); return new Need(key,name,unit,n -> n.equals(key)); }
        static Need regex(String key,String label,Unit unit,String regex)
        { Pattern p=Pattern.compile(regex); return new Need(key,label,unit,n -> p.matcher(n).matches()); }
        int count(Map<String,Integer> items)
        {
            long count=0;
            for (Map.Entry<String,Integer> entry:items.entrySet())
            {
                if (!matcher.test(entry.getKey())) continue;
                int factor=1;
                if (unit==Unit.CHARGES)
                {
                    Matcher m=CHARGE.matcher(entry.getKey());
                    if (m.find()) factor=Integer.parseInt(m.group(1));
                    else if (entry.getKey().contains("eternal") || entry.getKey().contains("infinite")) factor=1000;
                }
                count+=(long)factor*entry.getValue();
            }
            return (int)Math.min(Integer.MAX_VALUE/2,count);
        }
        @Override public boolean equals(Object o) { return o instanceof Need && key.equals(((Need)o).key); }
        @Override public int hashCode() { return key.hashCode(); }
    }
    static String normalize(String name)
    { return name == null ? "" : name.trim().toLowerCase(Locale.ROOT).replace('’','\''); }
    static final Need HOUSE_TAB=Need.exact("Teleport to house",Unit.ITEMS);
    static final Need SKILLS=Need.regex("skills","Skills necklace",Unit.CHARGES,"skills necklace\\s?\\([1-6]\\)");
    static final Need GLORY=Need.regex("glory","Amulet of glory",Unit.CHARGES,"amulet of glory(?: ?\\(t\\))? ?\\(t?[1-6]\\)|amulet of eternal glory");
    static final Need WEALTH=Need.regex("wealth","Ring of wealth",Unit.CHARGES,"ring of wealth(?: \\(i\\))?\\s?\\(i?[1-5]\\)");
    static final Need XERIC=Need.regex("xeric","Xeric's talisman (charged)",Unit.VERIFY,"xeric's talisman(?: \\(charged\\))?");
    static final Need ARDY=Need.regex("ardy","Ardougne cloak 2–4 (daily use)",Unit.VERIFY,"ardougne cloak [234]");
    /** The monastery teleport is unlimited on every tier, unlike the farm teleport. */
    static final Need ARDY_CLOAK=Need.regex("ardycloak","Ardougne cloak (any tier)",Unit.REUSABLE,"ardougne cloak [1-4]");
    static final Need EXPLORER=Need.regex("explorer","Explorer's ring 2–4",Unit.REUSABLE,"explorer's ring [234]");
    static final Need ECTOPHIAL=Need.exact("Ectophial",Unit.REUSABLE);
    static final Need CRYSTAL=Need.regex("crystal","Teleport crystal",Unit.CHARGES,"teleport crystal\\s?\\([1-5]\\)|eternal teleport crystal");
    static final Need WHISTLE=Need.regex("whistle","Quetzal whistle (charged)",Unit.VERIFY,"(?:basic|enhanced|perfected) quetzal whistle(?:\\(i\\))?");
    static final Need FARM_CAPE=Need.regex("farmcape","Farming cape",Unit.REUSABLE,"farming cape(?:\\(t\\))?");
    static final Need HUNTER_CAPE=Need.regex("huntercape","Hunter cape",Unit.REUSABLE,"hunter cape(?:\\(t\\))?");
    static final Need MEMOIRS=Need.regex("memoirs","Kharedst's memoirs / Book of the dead (charged)",Unit.VERIFY,"kharedst's memoirs|book of the dead");
    static final Need FAIRY_STAFF=Need.regex("fairystaff","Dramen or lunar staff",Unit.REUSABLE,"dramen staff|lunar staff");
    static final Need WATER_CAN=Need.regex("watering","Filled watering can / Gricoller's can",Unit.VERIFY,"watering can\\([1-8]\\)|gricoller's can");
    static final Need BUCKET=Need.regex("bottomless","Filled bottomless compost bucket",Unit.VERIFY,"bottomless compost bucket");

    static Map<Need,Integer> needs(Need n,int amount, Object... more)
    {
        Map<Need,Integer> result=new HashMap<>(); result.put(n,amount);
        for(int i=0;i<more.length;i+=2) result.put((Need)more[i],(Integer)more[i+1]);
        return Map.copyOf(result);
    }
    static Need item(String name) { return Need.exact(name,Unit.ITEMS); }
    static Need reusable(String name) { return Need.exact(name,Unit.REUSABLE); }
}
