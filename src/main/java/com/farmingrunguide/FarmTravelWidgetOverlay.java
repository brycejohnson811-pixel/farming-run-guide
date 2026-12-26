package com.farmingrunguide;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import static com.farmingrunguide.FarmData.Book;

/** Highlights the exact spell widget, or the tab that exposes the pending action. */
final class FarmTravelWidgetOverlay extends Overlay
{
    private static final Color GOLD=new Color(0xFFCC77);
    private final Client client;
    private final FarmingRunGuidePlugin plugin;
    private final GuideScene scene;

    @Inject FarmTravelWidgetOverlay(Client client,FarmingRunGuidePlugin plugin,GuideScene scene)
    {
        super(plugin);this.client=client;this.plugin=plugin;this.scene=scene;
        setPosition(OverlayPosition.DYNAMIC);setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        GuideScene.State state=scene.current(plugin.guideView());
        if(state==null||state.travel.mode!=GuideTravel.Mode.TELEPORT)return null;
        GuideTravelCatalog.Spell spell=state.travel.spell;
        if(spell!=null)
        {
            if(Book.of(client.getVarbitValue(VarbitID.SPELLBOOK))!=spell.book)return null;
            if(!draw(graphics,client.getWidget(spell.widget)))
                tab(graphics,InterfaceID.Toplevel.ICON6,InterfaceID.ToplevelOsrsStretch.ICON6,InterfaceID.ToplevelPreEoc.ICON6);
        }
        else if(state.travel.item!=null)
        {
            if(GuideTravelTarget.held(client,state.travel.item,InventoryID.INVENTORY))
                tab(graphics,InterfaceID.Toplevel.ICON3,InterfaceID.ToplevelOsrsStretch.ICON3,InterfaceID.ToplevelPreEoc.ICON3);
            else if(GuideTravelTarget.held(client,state.travel.item,InventoryID.EQUIPMENT))
                tab(graphics,InterfaceID.Toplevel.ICON4,InterfaceID.ToplevelOsrsStretch.ICON4,InterfaceID.ToplevelPreEoc.ICON4);
        }
        return null;
    }

    private void tab(Graphics2D g,int... componentIds)
    {for(int id:componentIds)if(draw(g,client.getWidget(id)))return;}

    private static boolean draw(Graphics2D graphics,Widget widget)
    {
        if(widget==null||widget.isHidden())return false;
        Rectangle b=widget.getBounds();
        if(b==null||b.width<=0||b.height<=0)return false;
        Graphics2D g=(Graphics2D)graphics.create();
        g.setColor(new Color(255,204,119,45));g.fillRoundRect(b.x,b.y,b.width,b.height,5,5);
        g.setStroke(new BasicStroke(2.5f));g.setColor(GOLD);g.drawRoundRect(b.x,b.y,b.width,b.height,5,5);g.dispose();
        return true;
    }
}
