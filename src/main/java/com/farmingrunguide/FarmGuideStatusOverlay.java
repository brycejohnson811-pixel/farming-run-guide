package com.farmingrunguide;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** Compact, draggable instructions for the current frozen itinerary task. */
final class FarmGuideStatusOverlay extends OverlayPanel
{
    private static final Color ACCENT=new Color(0x77DEDB), GOLD=new Color(0xF7D093);
    private final Client client;
    private final FarmingRunGuidePlugin plugin;
    private final GuideScene scene;

    @Inject FarmGuideStatusOverlay(Client client,FarmingRunGuidePlugin plugin,GuideScene scene)
    {
        super(plugin);this.client=client;this.plugin=plugin;this.scene=scene;
        setPosition(OverlayPosition.TOP_LEFT);setLayer(OverlayLayer.ABOVE_WIDGETS);
        panelComponent.setPreferredSize(new Dimension(215,0));
        addMenuEntry(MenuAction.RUNELITE_OVERLAY,"Done / next","Farm guide",e->plugin.advanceGuide(false));
        addMenuEntry(MenuAction.RUNELITE_OVERLAY,"Walk from here","Farm guide",e->plugin.walkFromHere());
        addMenuEntry(MenuAction.RUNELITE_OVERLAY,"Previous step","Farm guide",e->plugin.advanceGuide(true));
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        GuideProgress.View view=plugin.guideView();
        if(view==null||client.getGameState()!=GameState.LOGGED_IN)return null;
        panelComponent.getChildren().clear();
        if(view.complete())
        {
            panelComponent.getChildren().add(TitleComponent.builder().text("Farming run complete").color(ACCENT).build());
            line(view.doneStops+" / "+view.stopCount+" stops finished",Color.WHITE);
            return super.render(graphics);
        }
        GuideProgress.Task task=view.task;
        panelComponent.getChildren().add(TitleComponent.builder().text("FARM RUN  •  "+(task.stop+1)+"/"+view.stopCount).color(ACCENT).build());
        line(task.site.label,Color.WHITE);
        GuideScene.State local=scene.current(view);
        if(local==null)
        {
            line("Preparing navigation…",GOLD);
        }
        else if(local.travel.mode==GuideTravel.Mode.TELEPORT)
        {
            line(local.travel.instruction,GOLD);
            if(local.travel.spell!=null)
            {
                if(FarmData.Book.of(client.getVarbitValue(VarbitID.SPELLBOOK))!=local.travel.spell.book)
                    line("Switch to "+local.travel.spell.book.name()+" spellbook",GOLD);
                else line("Open Magic and cast highlighted spell",Color.WHITE);
            }
            else if(local.travel.item!=null)
            {
                boolean inventory=GuideTravelTarget.held(client,local.travel.item,InventoryID.INVENTORY),
                    equipped=GuideTravelTarget.held(client,local.travel.item,InventoryID.EQUIPMENT);
                if(inventory||equipped)line("Use highlighted "+(inventory?"inventory":"equipped")+" item",Color.WHITE);
                else line("Missing: "+local.travel.item.label+" — bank first",GOLD);
            }
            else line("Use Grouping / planned transport",Color.WHITE);
            line("Travel stage advances on arrival",ACCENT);
        }
        else if(local.travel.transport()||local.travel.mode==GuideTravel.Mode.HOUSE)
        {
            line(local.travel.instruction,GOLD);
            if(local.travel.mode==GuideTravel.Mode.FAIRY&&task.leg.supplies.containsKey(FarmData.FAIRY_STAFF))
                line("Equip your dramen or lunar staff",Color.WHITE);
            if(local.globalRoute)line("Follow the map / ground trail",ACCENT);
            else if(local.arrived&&local.travel.mode==GuideTravel.Mode.FAIRY)
                line("Choose code "+GuideTravelCatalog.ringCode(task.leg),ACCENT);
            else if(local.arrived)line("Choose Hunter Guild on Renu's menu",ACCENT);
            else if(!local.route.isEmpty())line("Follow local trail",ACCENT);
            else line("Use travel instructions in sidebar",Color.WHITE);
            if(local.localOnly&&!local.arrived)line("Full trail: enable Shortest Path",GOLD);
        }
        else
        {
            line(task.name(),ACCENT);
            if(local.globalRoute)line("Follow the map / ground trail",GOLD);
            else if(local.arrived)line("At destination",ACCENT);
            else if(!local.route.isEmpty())line("Follow trail",GOLD);
            else if(local.nearby&&local.patch==null)line("Patch not detected — check sidebar",GOLD);
            else line("No loaded walking route",GOLD);
            if(local.localOnly&&local.patch==null&&!local.arrived)line("Full trail: enable Shortest Path",GOLD);
            if(task.selfManaged())line("Farm patch with your own supplies",Color.WHITE);
            else if(task.kind!=GuideProgress.Kind.CONNECTION)
            {
                line("Harvest / clear if needed",Color.WHITE);
                line(task.planting(),Color.WHITE);
                if(!task.care().isEmpty())line(task.care(),Color.WHITE);
            }
        }
        line("Right-click → Done / next",new Color(0xB5BFC3));
        return super.render(graphics);
    }

    private void line(String text,Color color)
    {panelComponent.getChildren().add(LineComponent.builder().left(text).leftColor(color).build());}
}
