package com.farmingrunguide;

import java.util.HashMap;
import java.util.Map;
import static com.farmingrunguide.FarmData.*;

/** Outstanding crop seeds available in the vault, regardless of whether the bank can also supply them. */
final class VaultNeeds
{
    private VaultNeeds(){}

    static Map<String,Integer> of(Map<Need,Integer> packing,Snapshot live)
    {
        if(!live.loggedIn||!live.vaultSeen)return Map.of();
        Map<String,Integer> needs=new HashMap<>();
        for(Map.Entry<Need,Integer> entry:packing.entrySet())
        {
            Need need=entry.getKey();
            if(!SeedStock.isCropSeed(need))continue;
            int missing=Math.max(0,entry.getValue()-live.packedCount(need));
            int here=Math.min(missing,SeedStock.vaultCount(live,need));
            if(here>0)needs.put(need.key,here);
        }
        return Map.copyOf(needs);
    }
}
