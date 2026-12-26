package com.farmingrunguide;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static com.farmingrunguide.FarmData.*;

/** Elemental runes supplied by one carried staff or by carried combination runes.
 * Only one staff can be wielded per cast, so only the most useful one is credited.
 * Each combination rune is credited for a single elemental rune, even though one cast can use it for both.
 */
final class RuneCover
{
    private static final List<String> ELEMENTS=List.of("air rune","water rune","earth rune","fire rune");
    private static final Map<String,Set<String>> COMBOS=Map.of(
        "dust rune",Set.of("air rune","earth rune"),"mist rune",Set.of("air rune","water rune"),
        "mud rune",Set.of("water rune","earth rune"),"lava rune",Set.of("earth rune","fire rune"),
        "steam rune",Set.of("water rune","fire rune"),"smoke rune",Set.of("air rune","fire rune"));
    private static final Map<String,Set<String>> STAVES=staves();

    final String staff;
    private final Set<String> staffRunes;
    private final Map<String,Integer> carried,banked;

    private RuneCover(String staff,Set<String> staffRunes,Map<String,Integer> carried,Map<String,Integer> banked)
    {this.staff=staff;this.staffRunes=staffRunes;this.carried=carried;this.banked=banked;}

    private static Map<String,Set<String>> staves()
    {
        Map<String,Set<String>> result=new HashMap<>();
        for(String rune:ELEMENTS)
        {
            String name=rune.replace(" rune","");
            for(String staff:List.of("staff of "+name,name+" battlestaff","mystic "+name+" staff"))result.put(staff,Set.of(rune));
        }
        COMBOS.forEach((rune,elements)->{
            String name=rune.replace(" rune","");
            for(String staff:List.of(name+" battlestaff","mystic "+name+" staff"))
            {result.put(staff,elements);result.put(staff+" (or)",elements);}
        });
        result.put("kodai wand",Set.of("water rune"));
        return Map.copyOf(result);
    }

    static RuneCover of(Map<Need,Integer> packing,Snapshot live)
    {
        Map<String,Integer> deficits=new LinkedHashMap<>();
        Map<String,Need> needs=new HashMap<>();
        for(Map.Entry<Need,Integer> entry:packing.entrySet())
        {
            Need need=entry.getKey();
            if(!ELEMENTS.contains(need.key))continue;
            needs.put(need.key,need);
            deficits.put(need.key,Math.max(0,entry.getValue()-live.packedCount(need)));
        }
        String staff=null;int best=0;
        for(Map.Entry<String,Integer> item:live.bag.entrySet())
        {
            Set<String> runes=STAVES.get(item.getKey());
            if(runes==null||item.getValue()<=0)continue;
            int saved=runes.stream().mapToInt(rune->deficits.getOrDefault(rune,0)).sum();
            if(saved>best||saved==best&&saved>0&&item.getKey().compareTo(staff)<0){best=saved;staff=item.getKey();}
        }
        Set<String> staffRunes=new HashSet<>();
        if(staff!=null)for(String rune:STAVES.get(staff))
            if(deficits.getOrDefault(rune,0)>0){staffRunes.add(rune);deficits.put(rune,0);}

        Map<String,Integer> held=new HashMap<>();
        for(String combo:COMBOS.keySet())
            held.put(combo,live.bag.getOrDefault(combo,0)+live.pouch.runes.getOrDefault(combo,0));
        Map<String,Integer> carried=assign(deficits,held);
        deficits.replaceAll((rune,missing)->Math.max(0,missing-carried.getOrDefault(rune,0)-live.bankPouchCount(needs.get(rune))));
        Map<String,Integer> banked=live.pouch.kind==RunePouchContents.Kind.NONE?assign(deficits,live.bankPouch.runes):Map.of();
        return new RuneCover(staff,Set.copyOf(staffRunes),carried,banked);
    }

    boolean staffCovers(Need need){return staffRunes.contains(need.key);}
    int combinationRunes(Need need){return carried.getOrDefault(need.key,0);}
    int bankPouchCombinationRunes(Need need){return banked.getOrDefault(need.key,0);}

    /** Covers as many missing runes as possible, moving earlier choices when a different split covers more. */
    private static Map<String,Integer> assign(Map<String,Integer> deficits,Map<String,Integer> stock)
    {
        Map<String,Integer> left=new HashMap<>(), result=new HashMap<>();
        Map<String,Map<String,Integer>> used=new HashMap<>();
        for(String combo:COMBOS.keySet()){left.put(combo,stock.getOrDefault(combo,0));used.put(combo,new HashMap<>());}
        for(Map.Entry<String,Integer> entry:deficits.entrySet())
            for(int i=0;i<entry.getValue();i++)
            {
                if(!take(entry.getKey(),left,used,new HashSet<>()))break;
                result.merge(entry.getKey(),1,Integer::sum);
            }
        return Map.copyOf(result);
    }

    private static boolean take(String rune,Map<String,Integer> left,Map<String,Map<String,Integer>> used,Set<String> visited)
    {
        if(!visited.add(rune))return false;
        for(Map.Entry<String,Set<String>> combo:COMBOS.entrySet())
            if(combo.getValue().contains(rune)&&left.get(combo.getKey())>0)
            {
                left.merge(combo.getKey(),-1,Integer::sum);used.get(combo.getKey()).merge(rune,1,Integer::sum);
                return true;
            }
        for(Map.Entry<String,Set<String>> combo:COMBOS.entrySet())
        {
            if(!combo.getValue().contains(rune))continue;
            Map<String,Integer> split=used.get(combo.getKey());
            for(String other:combo.getValue())
                if(!other.equals(rune)&&split.getOrDefault(other,0)>0&&take(other,left,used,visited))
                {
                    split.merge(other,-1,Integer::sum);split.merge(rune,1,Integer::sum);
                    return true;
                }
        }
        return false;
    }
}
