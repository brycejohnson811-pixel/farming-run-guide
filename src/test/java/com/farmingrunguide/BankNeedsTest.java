package com.farmingrunguide;

import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;
import static com.farmingrunguide.RunePouchContents.Kind;

public class BankNeedsTest
{
    private static Snapshot state(Map<String,Integer> bag,RunePouchContents carried,RunePouchContents bank)
    {
        return new Snapshot(70,70,70,70,Book.STANDARD,Set.of(),true,false,false,false,true,true,
            bag,Map.of("law rune",100),carried,bank);
    }
    private static Snapshot state(Map<String,Integer> bag)
    {return state(bag,RunePouchContents.EMPTY,RunePouchContents.EMPTY);}
    private static RunePouchContents pouch(Kind kind)
    {return RunePouchContents.decode(kind,new int[]{1,2,3,4},new int[]{3,5,9,11},
        id->new String[]{"","Law rune","Air rune","Water rune","Astral rune"}[id]);}

    @Test public void filterUsesOnlyOutstandingExactSeedNames()
    {
        Map<Need,Integer> plan=Map.of(item("Ranarr seed"),8,item("Snape grass seed"),42,reusable("Rake"),1);
        BankNeeds needs=BankNeeds.of(plan,state(Map.of("ranarr seed",3,"rake",1)));
        assertEquals("5",needs.label(-1,"ranarr seed"));
        assertEquals("42",needs.label(-1,"snape grass seed"));
        assertNull(needs.label(-1,"rake"));
        assertNull(needs.label(-1,"ranarr weed"));
        assertNull(needs.label(-1,"toadflax seed"));
        assertTrue(BankNeeds.of(plan,state(Map.of("ranarr seed",8,"snape grass seed",42,"rake",1))).remaining.isEmpty());
    }

    @Test public void chargedVariantsAndReusableVerificationAreCountedCorrectly()
    {
        BankNeeds needs=BankNeeds.of(Map.of(SKILLS,4,BUCKET,17,ECTOPHIAL,1),
            state(Map.of("skills necklace(2)",1,"ectophial",1)));
        assertEquals("2 ch",needs.label(-1,"skills necklace(6)"));
        assertEquals("2 ch",needs.label(-1,"skills necklace(1)"));
        assertNull(needs.label(-1,"skills necklace"));
        assertEquals("1",needs.label(-1,"bottomless compost bucket"));
        assertNull(needs.label(-1,"ectophial"));
        assertNull(BankNeeds.of(Map.of(BUCKET,17),state(Map.of("bottomless compost bucket",1))).label(-1,"bottomless compost bucket"));
    }

    @Test public void bankedDivinePouchCoversRunesAndLeavesOnlyLooseDeficit()
    {
        Snapshot live=state(Map.of("law rune",1),RunePouchContents.EMPTY,pouch(Kind.DIVINE));
        BankNeeds needs=BankNeeds.of(Map.of(item("Law rune"),6,item("Astral rune"),10),live);
        assertEquals("1",needs.label(ItemID.DIVINE_RUNE_POUCH,"divine rune pouch"));
        assertEquals("1",needs.label(ItemID.DIVINE_RUNE_POUCH_TROUVER,"divine rune pouch"));
        assertNull(needs.label(ItemID.BH_RUNE_POUCH,"rune pouch"));
        assertEquals("2",needs.label(-1,"law rune"));
        assertNull(needs.label(-1,"astral rune"));
        assertEquals(1,live.packedCount(item("Law rune")));
        assertEquals(104,live.count(item("Law rune")));
    }

    @Test public void standardBankPouchDoesNotCoverFourthSlot()
    {
        BankNeeds needs=BankNeeds.of(Map.of(item("Law rune"),3,item("Astral rune"),5),
            state(Map.of(),RunePouchContents.EMPTY,pouch(Kind.STANDARD)));
        assertEquals("1",needs.label(ItemID.BH_RUNE_POUCH,"rune pouch"));
        assertEquals("1",needs.label(ItemID.BH_RUNE_POUCH_TROUVER,"rune pouch"));
        assertNull(needs.label(-1,"law rune"));
        assertEquals("5",needs.label(-1,"astral rune"));
    }

    @Test public void carriedPouchDoesNotDoubleCountBankedContents()
    {
        Snapshot live=state(Map.of("law rune",1),pouch(Kind.STANDARD),pouch(Kind.DIVINE));
        BankNeeds needs=BankNeeds.of(Map.of(item("Law rune"),6,item("Astral rune"),5),live);
        assertEquals("2",needs.label(-1,"law rune"));
        assertEquals("5",needs.label(-1,"astral rune"));
        assertNull(needs.label(ItemID.DIVINE_RUNE_POUCH,"divine rune pouch"));
        assertEquals(104,live.count(item("Law rune")));
    }

    @Test public void noUsefulBankedPouchAndNoOfflineMatches()
    {
        BankNeeds noRunes=BankNeeds.of(Map.of(item("Ranarr seed"),1),
            state(Map.of(),RunePouchContents.EMPTY,pouch(Kind.DIVINE)));
        assertNull(noRunes.label(ItemID.DIVINE_RUNE_POUCH,"divine rune pouch"));
        assertTrue(BankNeeds.of(Map.of(item("Ranarr seed"),1),Snapshot.offline()).remaining.isEmpty());
    }
}
