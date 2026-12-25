package com.farmingrunguide;

import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class VaultNeedsTest
{
    private static Snapshot stock(Map<String,Integer> bag,Map<String,Integer> bank,Map<String,Integer> vault,boolean seen)
    {
        return new Snapshot(99,99,99,99,Book.STANDARD,Set.of(),true,false,false,false,true,true,
            bag,bank,RunePouchContents.EMPTY,RunePouchContents.EMPTY,vault,seen);
    }

    @Test public void onlyNeededCropSeedsAndActualVaultQuantities()
    {
        Snapshot live=stock(Map.of("ranarr seed",2),Map.of(),
            Map.of("ranarr seed",10,"snape grass seed",5,"torstol seed",100,"law rune",10),true);
        Map<Need,Integer> plan=Map.of(item("Ranarr seed"),7,item("Snape grass seed"),9,item("Law rune"),6,reusable("Spade"),1);
        assertEquals(Map.of("ranarr seed",5,"snape grass seed",5),VaultNeeds.of(plan,live));
    }

    @Test public void vaultAllowsAlternativeToBankStock()
    {
        Snapshot live=stock(Map.of(),Map.of("torstol seed",10),Map.of("torstol seed",3),true);
        assertEquals(Map.of("torstol seed",3),VaultNeeds.of(Map.of(item("Torstol seed"),7),live));
    }

    @Test public void withdrawalReducesAndRemovesHighlight()
    {
        Map<Need,Integer> plan=Map.of(item("Ranarr seed"),6);
        Snapshot some=stock(Map.of("ranarr seed",3),Map.of(),Map.of("ranarr seed",10),true);
        Snapshot all=stock(Map.of("ranarr seed",6),Map.of(),Map.of("ranarr seed",7),true);
        assertEquals(Map.of("ranarr seed",3),VaultNeeds.of(plan,some));
        assertTrue(VaultNeeds.of(plan,all).isEmpty());
    }

    @Test public void noUnscannedOfflineOrUnplannedMatches()
    {
        Map<Need,Integer> plan=Map.of(item("Ranarr seed"),6);
        assertTrue(VaultNeeds.of(plan,stock(Map.of(),Map.of(),Map.of("ranarr seed",10),false)).isEmpty());
        assertTrue(VaultNeeds.of(plan,Snapshot.offline()).isEmpty());
        assertTrue(VaultNeeds.of(Map.of(),stock(Map.of(),Map.of(),Map.of("ranarr seed",10),true)).isEmpty());
    }
}
