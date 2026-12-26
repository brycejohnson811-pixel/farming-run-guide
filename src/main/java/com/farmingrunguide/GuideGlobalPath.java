package com.farmingrunguide;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;

/** Optional, documented Shortest Path bridge. No cross-plugin classes or hidden API access. */
@Singleton
final class GuideGlobalPath
{
    private final EventBus bus;
    private final PluginManager plugins;
    private WorldPoint requested,owned;
    private boolean sending,houseRequest,responded,stillOwned;
    private Object ownershipProbe;

    @Inject GuideGlobalPath(EventBus bus,PluginManager plugins){this.bus=bus;this.plugins=plugins;}

    boolean available()
    {
        for(Plugin p:plugins.getPlugins())
            if("Shortest Path".equalsIgnoreCase(p.getName())&&plugins.isPluginEnabled(p))return true;
        return false;
    }

    boolean route(WorldPoint target,boolean house)
    {
        if(!available()){requested=null;owned=null;return false;}
        if(target==null){clear();return false;}
        if(target.equals(requested)&&houseRequest==house)return owned!=null;
        requested=target;owned=target;houseRequest=house;
        post("path",Map.of("target",target,"config",settings(house)));
        return true;
    }

    static Map<String,Object> settings(boolean house)
    {
        Map<String,Object> map=new HashMap<>();
        map.put("drawTiles",true);map.put("drawMinimap",true);map.put("drawMap",true);
        map.put("pathStyle","Tiles");map.put("showTileCounter","Disabled");
        map.put("colourPath",new Color(0x75DADB));map.put("showTransportInfo",true);
        map.put("highlightInventoryItems",true);map.put("highlightSpellbookSpells",true);
        // Our frozen itinerary specifies and packs the initial teleport. Do not replace it with an unplanned teleport.
        map.put("useTeleportationItems","None");map.put("teleportationItemsEnabled",false);
        map.put("useTeleportationSpells",false);map.put("useTeleportationSpellsHome",false);
        map.put("useTeleportationTablets",false);map.put("useTeleportationMinigames",false);
        map.put("includeBankPath",false);map.put("avoidWilderness",true);
        map.put("usePoh",house);
        map.put("usePohFairyRing",house);map.put("usePohSpiritTree",house);
        return Map.copyOf(map);
    }

    void clear()
    {
        if(owned!=null&&available())
        {
            // Current builds tell us whether a manual click or another plugin replaced our target.
            ownershipProbe="farming-run-guide:"+System.identityHashCode(this);
            responded=false;stillOwned=false;
            post("getTarget",Map.of("id",ownershipProbe));
            if(!responded||stillOwned)post("clear",Map.of());
        }
        requested=null;owned=null;ownershipProbe=null;
    }

    void message(PluginMessage message)
    {
        if(!"shortestpath".equals(message.getNamespace()))return;
        String name=message.getName();
        if("currentTarget".equals(name)&&ownershipProbe!=null&&ownershipProbe.equals(message.getData().get("id")))
        {
            responded=true;
            Object target=message.getData().get("target");
            stillOwned=Boolean.TRUE.equals(message.getData().get("set"))&&target instanceof List
                &&((List<?>)target).size()==1&&owned!=null&&owned.equals(((List<?>)target).get(0));
        }
        else if(!sending&&("path".equals(name)||"clear".equals(name)))owned=null;
    }

    private void post(String name,Map<String,Object> data)
    {
        sending=true;
        try{bus.post(new PluginMessage("shortestpath",name,new HashMap<>(data)));}
        finally{sending=false;}
    }
}
