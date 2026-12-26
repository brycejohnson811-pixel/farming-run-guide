package com.farmingrunguide;

import java.util.LinkedHashMap;
import java.util.Map;
import static com.farmingrunguide.FarmData.*;

/** Outstanding withdrawals, independent of RuneLite widget state. */
final class BankNeeds
{
    final Map<Need,Integer> remaining;
    final RunePouchContents.Kind pouch;
    private BankNeeds(Map<Need,Integer> remaining,RunePouchContents.Kind pouch)
    {
        this.remaining=Map.copyOf(remaining);
        this.pouch=pouch;
    }

    static BankNeeds of(Map<Need,Integer> packing,Snapshot live)
    {
        Map<Need,Integer> missing=new LinkedHashMap<>();
        RunePouchContents.Kind wanted=RunePouchContents.Kind.NONE;
        if(live.loggedIn)
        {
            RuneCover cover=RuneCover.of(packing,live);
            for(Map.Entry<Need,Integer> entry:packing.entrySet())
            {
                Need need=entry.getKey();
                int required=need.unit==Unit.VERIFY?1:entry.getValue();
                if(cover.staffCovers(need))continue;
                int deficit=Math.max(0,required-live.packedCount(need)-cover.combinationRunes(need));
                int fromPouch=Math.min(deficit,live.bankPouchCount(need)+cover.bankPouchCombinationRunes(need));
                if(fromPouch>0)
                {
                    wanted=live.bankPouch.kind;
                    deficit-=fromPouch;
                }
                if(SeedStock.isCropSeed(need)&&live.vaultSeen)
                {
                    // The sidebar lists the split: bank first, then vault. Avoid showing vault-only amounts in the bank.
                    deficit=SeedStock.withdrawal(live,need,required).bank;
                }
                if(deficit>0)missing.put(need,deficit);
            }
        }
        return new BankNeeds(missing,wanted);
    }

    /** Label describes the outstanding requirement, not the size of this bank stack. */
    String label(int id,String normalizedName)
    {
        if(pouch!=RunePouchContents.Kind.NONE&&RunePouchContents.kindForItem(id)==pouch)return "1";
        for(Map.Entry<Need,Integer> entry:remaining.entrySet())
        {
            Need need=entry.getKey();
            if(need.matcher.test(normalizedName))
                return entry.getValue()+(need.unit==Unit.CHARGES?" ch":"");
        }
        return null;
    }
}
