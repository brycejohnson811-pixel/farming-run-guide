package com.farmingrunguide;

import java.util.Map;
import java.util.Set;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;
import static com.farmingrunguide.RunePouchContents.Kind;

public class RunePouchContentsTest
{
    private static String name(int code)
    {
        switch(code)
        {
            case 1:return "Air rune";
            case 2:return "Water rune";
            case 3:return "Law rune";
            case 4:return "Astral rune";
            case 5:return "Dust rune";
            default:return null;
        }
    }
    private static RunePouchContents example(Kind kind)
    {return RunePouchContents.decode(kind,new int[]{1,2,3,4},new int[]{100,200,300,400},RunePouchContentsTest::name);}
    private static Snapshot snapshot(RunePouchContents pouch)
    {
        return new Snapshot(55,60,45,40,Book.STANDARD,Set.of(),true,false,false,false,true,true,
            Map.of("law rune",2,"air rune",5),Map.of("law rune",10),pouch);
    }

    @Test public void detectsBothStandardVariantsAndBothDivineVariants()
    {
        assertEquals(Kind.STANDARD,RunePouchContents.kindOf(new Item[]{new Item(ItemID.BH_RUNE_POUCH,1)}));
        assertEquals(Kind.STANDARD,RunePouchContents.kindOf(new Item[]{new Item(ItemID.BH_RUNE_POUCH_TROUVER,1)}));
        assertEquals(Kind.DIVINE,RunePouchContents.kindOf(new Item[]{new Item(ItemID.DIVINE_RUNE_POUCH,1)}));
        assertEquals(Kind.DIVINE,RunePouchContents.kindOf(new Item[]{new Item(ItemID.DIVINE_RUNE_POUCH_TROUVER,1)}));
    }

    @Test public void standardIgnoresTheFourthSlot()
    {
        RunePouchContents pouch=example(Kind.STANDARD);
        assertEquals(Map.of("air rune",100,"water rune",200,"law rune",300),pouch.runes);
        assertFalse(pouch.runes.containsKey("astral rune"));
    }

    @Test public void divineCountsAllFourSlots()
    {
        assertEquals(Map.of("air rune",100,"water rune",200,"law rune",300,"astral rune",400),example(Kind.DIVINE).runes);
    }

    @Test public void noCarriedPouchMeansNoUsablePouchRunes()
    {
        assertEquals(Kind.NONE,RunePouchContents.kindOf(null));
        assertEquals(Kind.NONE,RunePouchContents.kindOf(new Item[]{new Item(ItemID.PROMISSORY_NOTE_RUNEPOUCH,1),new Item(ItemID.BH_RUNE_POUCH,0)}));
        assertTrue(example(Kind.NONE).runes.isEmpty());
        assertEquals(2,snapshot(example(Kind.NONE)).packedCount(item("Law rune")));
    }

    @Test public void ignoresEmptyInvalidAndUnknownSlots()
    {
        RunePouchContents p=RunePouchContents.decode(Kind.DIVINE,new int[]{0,1,99,3},
            new int[]{100,0,5,6},RunePouchContentsTest::name);
        assertEquals(Map.of("law rune",6),p.runes);
    }

    @Test public void pouchAndLooseRunesAreCombinedButBankIsNotPacked()
    {
        Snapshot s=snapshot(example(Kind.DIVINE));
        assertEquals(300,s.pouchCount(item("Law rune")));
        assertEquals(302,s.packedCount(item("Law rune")));
        assertEquals(312,s.count(item("Law rune")));
        assertEquals(400,s.packedCount(item("Astral rune")));
        assertEquals(105,s.packedCount(item("Air rune")));
        assertEquals(0,s.packedCount(item("Ranarr seed")));
    }

    @Test public void changingOnlyPouchRunesInvalidatesTheSnapshot()
    {
        Snapshot first=snapshot(example(Kind.DIVINE));
        RunePouchContents changed=RunePouchContents.decode(Kind.DIVINE,new int[]{1,2,3,4},
            new int[]{100,200,299,400},RunePouchContentsTest::name);
        assertNotEquals(first,snapshot(changed));
        assertEquals(first,snapshot(example(Kind.DIVINE)));
        assertTrue(RunePouchContents.isPouchVarbit(VarbitID.RUNE_POUCH_TYPE_4));
        assertTrue(RunePouchContents.isPouchVarbit(VarbitID.RUNE_POUCH_QUANTITY_4));
        assertFalse(RunePouchContents.isPouchVarbit(VarbitID.SPELLBOOK));
    }

    @Test public void combinationRuneIsRecordedButNotMistakenForTwoBaseRuneTypes()
    {
        RunePouchContents p=RunePouchContents.decode(Kind.STANDARD,new int[]{5},new int[]{100},RunePouchContentsTest::name);
        Snapshot s=snapshot(p);
        assertEquals(100,s.packedCount(item("Dust rune")));
        assertEquals(5,s.packedCount(item("Air rune")));
        assertEquals(0,s.packedCount(item("Earth rune")));
    }
}
