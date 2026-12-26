package com.farmingrunguide;

import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import static com.farmingrunguide.FarmData.*;

/** Shares the same supply-matching rules used by the planner. */
final class GuideTravelTarget
{
    static boolean matches(Client client,Need need,int itemId)
    {
        if(need==null||itemId<=0)return false;
        ItemComposition def=client.getItemDefinition(itemId);
        if(def==null)return false;
        String name=normalize(def.getMembersName());
        if(name.isEmpty())name=normalize(def.getName());
        return need.matcher.test(name);
    }

    static boolean held(Client client,Need need,InventoryID where)
    {
        if(need==null)return false;
        ItemContainer container=client.getItemContainer(where);
        if(container==null)return false;
        for(Item item:container.getItems())
            if(item!=null&&item.getQuantity()>0&&matches(client,need,item.getId()))return true;
        return false;
    }
    private GuideTravelTarget(){}
}
