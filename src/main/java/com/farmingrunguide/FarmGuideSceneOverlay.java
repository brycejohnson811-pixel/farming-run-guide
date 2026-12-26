package com.farmingrunguide;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.NPC;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** A translucent blue tile trail and amber outline of the selected crop. */
final class FarmGuideSceneOverlay extends Overlay
{
    private static final Color TRAIL=new Color(117,218,219,128), TARGET=new Color(0xFFCC77);
    private final Client client;
    private final FarmingRunGuidePlugin plugin;
    private final GuideScene scene;

    @Inject FarmGuideSceneOverlay(Client client,FarmingRunGuidePlugin plugin,GuideScene scene)
    {
        super(plugin);this.client=client;this.plugin=plugin;this.scene=scene;
        setPosition(OverlayPosition.DYNAMIC);setLayer(OverlayLayer.ABOVE_SCENE);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        GuideProgress.View view=plugin.guideView();
        GuideScene.State local=scene.current(view);
        if(local==null)return null;
        WorldView world=client.getTopLevelWorldView();
        Graphics2D g=(Graphics2D)graphics.create();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            // Same filled-tile look that Shortest Path is asked to use, so the hand-over near a farm is seamless.
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,11));
            g.setColor(TRAIL);
            for(java.awt.Point tile:local.route)
            {
                Polygon poly=Perspective.getCanvasTilePoly(client,LocalPoint.fromScene(tile.x,tile.y,world));
                if(poly!=null)g.fill(poly);
            }
            if(local.travel.mode==GuideTravel.Mode.QUETZAL)
            {
                for(NPC npc:world.npcs())
                {
                    if(npc==null||!GuideTravel.near(npc.getWorldLocation(),GuideTravelCatalog.FORTIS_QUETZAL,8))continue;
                    if(npc.getId()!=NpcID.QUETZAL_CHILD_GREEN&&!"Renu".equalsIgnoreCase(npc.getName()))continue;
                    java.awt.Shape hull=npc.getConvexHull();
                    if(hull!=null){g.setColor(TARGET);g.setStroke(new BasicStroke(2.5f));g.draw(hull);}
                }
            }
            if(local.travel.transport())
            {
                LocalPoint lp=LocalPoint.fromWorld(world,local.travel.target);
                if(lp!=null)
                {
                    Polygon poly=Perspective.getCanvasTilePoly(client,lp);
                    if(poly!=null){g.setColor(TARGET);g.setStroke(new BasicStroke(2));g.draw(poly);}
                }
            }
            if(local.patch==null)return null;
            // Union the projected footprint to avoid outlining every internal tile.
            Area footprint=new Area();
            GuidePatchLocator.Patch patch=local.patch;
            for(java.awt.Point tile:patch.tiles)
            {
                Polygon poly=Perspective.getCanvasTilePoly(client,LocalPoint.fromScene(tile.x,tile.y,world));
                if(poly!=null)footprint.add(new Area(poly));
            }
            if(!footprint.isEmpty())
            {
                g.setColor(new Color(255,204,119,55));g.fill(footprint);
                g.setStroke(new BasicStroke(2.5f));g.setColor(TARGET);g.draw(footprint);
                java.awt.Rectangle b=footprint.getBounds();
                String label=view.task.name();
                int width=g.getFontMetrics().stringWidth(label)+12;
                int x=b.x+b.width/2-width/2,y=b.y-23;
                g.setColor(new Color(22,28,31,225));g.fillRoundRect(x,y,width,18,8,8);
                g.setColor(TARGET);g.drawString(label,x+6,y+13);
            }
        }
        finally {g.dispose();}
        return null;
    }
}
