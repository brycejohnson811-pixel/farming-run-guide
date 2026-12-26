package com.farmingrunguide;

import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;
import static com.farmingrunguide.RunePouchContents.Kind;

public class RuneCoverTest
{
    private static final Need AIR=item("Air rune"),WATER=item("Water rune"),EARTH=item("Earth rune"),FIRE=item("Fire rune"),LAW=item("Law rune");
    private static Snapshot state(Map<String,Integer> bag,RunePouchContents carried,RunePouchContents bank)
    {return new Snapshot(70,70,70,70,Book.STANDARD,Set.of(),true,false,false,false,true,true,bag,Map.of(),carried,bank);}
    private static Map<Need,Integer> left(Map<Need,Integer> plan,Map<String,Integer> bag)
    {return BankNeeds.of(plan,state(bag,RunePouchContents.EMPTY,RunePouchContents.EMPTY)).remaining;}
    private static RunePouchContents pouch(String rune,int amount)
    {return RunePouchContents.decode(Kind.STANDARD,new int[]{1},new int[]{amount},id->rune);}

    @Test public void staffCoversOnlyItsOwnElements()
    {
        Map<Need,Integer> plan=Map.of(AIR,5,FIRE,2,LAW,3);
        assertEquals(Map.of(FIRE,2,LAW,3),left(plan,Map.of("staff of air",1)));
        assertEquals(Map.of(LAW,3),left(plan,Map.of("mystic smoke staff",1)));
        assertEquals(Map.of(AIR,5,LAW,3),left(plan,Map.of("lava battlestaff (or)",1)));
        assertEquals(plan,left(plan,Map.of("dramen staff",1,"battlestaff",1)));
    }

    @Test public void onlyOneStaffIsCreditedBecauseOnlyOneCanBeWielded()
    {
        assertEquals(Map.of(WATER,1),left(Map.of(AIR,3,WATER,1),Map.of("staff of air",1,"staff of water",1)));
        assertEquals(Map.of(),left(Map.of(AIR,3,WATER,1),Map.of("staff of air",1,"mist battlestaff",1)));
        // Already packed air runes make the water staff the useful one.
        assertEquals(Map.of(),left(Map.of(AIR,3,WATER,1),Map.of("staff of air",1,"staff of water",1,"air rune",3)));
    }

    @Test public void eachCombinationRuneCoversOneElementalRune()
    {
        assertEquals(Map.of(),left(Map.of(AIR,3,WATER,1),Map.of("mist rune",4)));
        assertEquals(1,left(Map.of(AIR,3,WATER,1),Map.of("mist rune",3)).values().stream().mapToInt(i->i).sum());
        assertEquals(Map.of(LAW,1),left(Map.of(LAW,1),Map.of("mist rune",50)));
    }

    @Test public void combinationRunesAreSplitToCoverTheMost()
    {
        // Every rune is needed: air and earth can each be reached only through a particular split.
        assertEquals(Map.of(),left(Map.of(AIR,2,WATER,2,EARTH,2),Map.of("mist rune",2,"dust rune",2,"mud rune",2)));
        assertEquals(Map.of(),left(Map.of(AIR,1,WATER,1,EARTH,1),Map.of("mist rune",1,"dust rune",1,"mud rune",1)));
        assertEquals(Map.of(),left(Map.of(AIR,1,FIRE,1),Map.of("smoke rune",1,"dust rune",1)));
        assertEquals(Map.of(),left(Map.of(AIR,1,FIRE,1),Map.of("smoke rune",1,"lava rune",1)));
    }

    @Test public void pouchCombinationRunesCountWhenCarriedOrBanked()
    {
        Map<Need,Integer> plan=Map.of(EARTH,4);
        assertTrue(BankNeeds.of(plan,state(Map.of(),pouch("Dust rune",4),RunePouchContents.EMPTY)).remaining.isEmpty());
        BankNeeds banked=BankNeeds.of(plan,state(Map.of(),RunePouchContents.EMPTY,pouch("Dust rune",3)));
        assertEquals(Map.of(EARTH,1),banked.remaining);
        assertEquals("1",banked.label(ItemID.BH_RUNE_POUCH,"rune pouch"));
    }
}
