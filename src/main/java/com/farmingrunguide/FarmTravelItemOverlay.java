package com.farmingrunguide;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Highlights the actual selected teleport item, including equipped charged variants. */
final class FarmTravelItemOverlay extends WidgetItemOverlay
{
    private static final Color GOLD=new Color(0xFFCC77);
    private final Client client;
    private final FarmingRunGuidePlugin plugin;
    private final GuideScene scene;
    private final ItemManager items;

    @Inject FarmTravelItemOverlay(Client client,FarmingRunGuidePlugin plugin,GuideScene scene,ItemManager items)
    {
        this.client=client;this.plugin=plugin;this.scene=scene;this.items=items;
        showOnInventory();showOnEquipment();
    }

    @Override public void renderItemOverlay(Graphics2D graphics,int itemId,WidgetItem widgetItem)
    {
        GuideScene.State state=scene.current(plugin.guideView());
        if(state==null||state.travel.mode!=GuideTravel.Mode.TELEPORT||widgetItem.getQuantity()<=0
            ||!GuideTravelTarget.matches(client,state.travel.item,itemId))return;
        Rectangle b=widgetItem.getCanvasBounds();
        BufferedImage outline=items.getItemOutline(itemId,widgetItem.getQuantity(),GOLD);
        if(outline!=null)graphics.drawImage(outline,b.x,b.y,null);
        else
        {
            Graphics2D g=(Graphics2D)graphics.create();
            g.setColor(GOLD);g.setStroke(new BasicStroke(2));g.drawRoundRect(b.x,b.y,b.width,b.height,4,4);g.dispose();
        }
    }
}
