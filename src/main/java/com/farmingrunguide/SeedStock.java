package com.farmingrunguide;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import static com.farmingrunguide.FarmData.*;

/** Real observed stock only; no assuming a seed exists just because its level is unlocked. */
final class SeedStock
{
    private SeedStock(){}

    static boolean isCropSeed(Need need)
    {
        if(need.unit!=Unit.ITEMS)return false;
        for(Crop crop:Crop.values())if(need.key.equals(normalize(crop.seed)))return true;
        return false;
    }

    static int vaultCount(Snapshot s,Need need)
    {
        return s.vaultSeen&&isCropSeed(need)?need.count(s.vault):0;
    }

    static final class Withdrawal
    {
        final int bank,vault,missing;
        Withdrawal(int bank,int vault,int missing){this.bank=bank;this.vault=vault;this.missing=missing;}
    }

    /** Prefer the usual bank; the remaining needed seeds can come from the seed vault. */
    static Withdrawal withdrawal(Snapshot s,Need need,int required)
    {
        int deficit=Math.max(0,required-s.packedCount(need));
        int bank=Math.min(deficit,need.count(s.bank));
        int vault=Math.min(deficit-bank,vaultCount(s,need));
        return new Withdrawal(bank,vault,deficit-bank-vault);
    }

    private static final Need SEED_BOX=Need.regex("seedbox","Seed box",Unit.REUSABLE,"(open )?seed box");

    /**
     * Seeds may exist that we cannot see: the bank or vault has not been opened and no seed was seen elsewhere,
     * or a seed box is carried. Patches are then still routed, with the choice of herb seed left to the player.
     */
    static boolean mayHaveUnseenHerbs(Snapshot s)
    {
        return s.packedCount(SEED_BOX)>0||(!s.bankSeen||!s.vaultSeen)&&bestHerbs(s,1).isEmpty();
    }

    /** Descending required Farming level, one actual eligible seed per herb patch. */
    static List<Crop> bestHerbs(Snapshot s,int maxPatches)
    {
        List<Crop> eligible=new ArrayList<>(List.of(Crop.eligible(s.farming,true)));
        eligible.sort(Comparator.comparingInt((Crop c)->c.level).reversed());
        List<Crop> result=new ArrayList<>();
        for(Crop crop:eligible)
        {
            Need need=item(crop.seed);
            long count=(long)s.packedCount(need)+need.count(s.bank)+vaultCount(s,need);
            int take=(int)Math.min(count,Math.max(0,maxPatches-result.size()));
            for(int i=0;i<take;i++)result.add(crop);
            if(result.size()==maxPatches)break;
        }
        return List.copyOf(result);
    }
}
