package com.farmingrunguide;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import static com.farmingrunguide.FarmData.normalize;

/** A snapshot of usable runes in an actually carried standard/divine rune pouch. */
final class RunePouchContents
{
    enum Kind
    {
        NONE(0,"No rune pouch"), STANDARD(3,"Rune pouch"), DIVINE(4,"Divine rune pouch");
        final int slots;
        final String label;
        Kind(int slots,String label){this.slots=slots;this.label=label;}
    }

    private static final int[] TYPE = {VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2,
        VarbitID.RUNE_POUCH_TYPE_3, VarbitID.RUNE_POUCH_TYPE_4};
    private static final int[] QUANTITY = {VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2,
        VarbitID.RUNE_POUCH_QUANTITY_3, VarbitID.RUNE_POUCH_QUANTITY_4};

    static final RunePouchContents EMPTY=new RunePouchContents(Kind.NONE,Map.of());
    final Kind kind;
    final Map<String,Integer> runes;
    private RunePouchContents(Kind kind,Map<String,Integer> runes)
    {this.kind=kind;this.runes=Map.copyOf(runes);}

    static Kind kindForItem(int id)
    {
        if(id==ItemID.DIVINE_RUNE_POUCH||id==ItemID.DIVINE_RUNE_POUCH_TROUVER)return Kind.DIVINE;
        if(id==ItemID.BH_RUNE_POUCH||id==ItemID.BH_RUNE_POUCH_TROUVER)return Kind.STANDARD;
        return Kind.NONE;
    }

    static Kind kindOf(Item[] inventory)
    {
        if(inventory==null)return Kind.NONE;
        Kind result=Kind.NONE;
        for(Item item:inventory)
        {
            if(item==null||item.getQuantity()<=0)continue;
            Kind kind=kindForItem(item.getId());
            if(kind==Kind.DIVINE)return kind;
            if(kind==Kind.STANDARD)result=kind;
        }
        return result;
    }

    /** Must run on the client thread. The game enum translates pouch rune codes into real item IDs. */
    static RunePouchContents read(Client client,ItemContainer inventory)
    {
        Kind kind=kindOf(inventory==null?null:inventory.getItems());
        if(kind==Kind.NONE)return EMPTY;
        EnumComposition runeEnum=client.getEnum(EnumID.RUNEPOUCH_RUNE);
        if(runeEnum==null)return new RunePouchContents(kind,Map.of());
        int[] types=new int[kind.slots], quantities=new int[kind.slots];
        for(int i=0;i<kind.slots;i++)
        {
            types[i]=client.getVarbitValue(TYPE[i]);
            quantities[i]=client.getVarbitValue(QUANTITY[i]);
        }
        return decode(kind,types,quantities,code->{
            // Unknown codes must never fall through to the enum's default item.
            int[] keys=runeEnum.getKeys();
            if(keys==null)return null;
            boolean known=false;
            for(int key:keys)if(key==code){known=true;break;}
            if(!known)return null;
            int id=runeEnum.getIntValue(code);
            if(id<=0)return null;
            ItemComposition rune=client.getItemDefinition(id);
            if(rune==null)return null;
            String name=rune.getMembersName();
            return name==null||name.isEmpty()?rune.getName():name;
        });
    }

    static RunePouchContents decode(Kind kind,int[] types,int[] quantities,IntFunction<String> itemName)
    {
        if(kind==Kind.NONE)return EMPTY;
        Map<String,Integer> runes=new HashMap<>();
        int count=Math.min(kind.slots,Math.min(types.length,quantities.length));
        for(int i=0;i<count;i++)
        {
            int type=types[i],quantity=quantities[i];
            if(type<=0||quantity<=0)continue;
            String name=normalize(itemName.apply(type));
            if(!name.endsWith(" rune"))continue;
            runes.merge(name,quantity,Integer::sum);
        }
        return new RunePouchContents(kind,runes);
    }

    static boolean isPouchVarbit(int varbit)
    {
        for(int id:TYPE)if(id==varbit)return true;
        for(int id:QUANTITY)if(id==varbit)return true;
        return false;
    }

    @Override public boolean equals(Object other)
    {
        if(!(other instanceof RunePouchContents))return false;
        RunePouchContents p=(RunePouchContents)other;
        return kind==p.kind&&runes.equals(p.runes);
    }
    @Override public int hashCode(){return Objects.hash(kind,runes);}
}
