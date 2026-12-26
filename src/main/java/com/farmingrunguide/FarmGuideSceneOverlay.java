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
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** A muted blue breadcrumb trail and amber outline of the selected crop. */
final class FarmGuideSceneOverlay extends Overlay
{
    private static final Color PATH=new Color(0x75DADB), TARGET=new Color(0xFFCC77);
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
            // Unnumbered dots mark the route; slightly larger waypoints help track its direction.
            g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,11));
            for(int i=0;i<local.route.size();i++)
            {
                java.awt.Point tile=local.route.get(i);
                LocalPoint lp=LocalPoint.fromScene(tile.x,tile.y,world);
                Point p=Perspective.localToCanvas(client,lp,world.getPlane());
                if(p==null)continue;
                int x=p.getX(),y=p.getY();
                if(i%3==0||i==local.route.size()-1)
                {
                    g.setColor(new Color(17,35,40,205));g.fillOval(x-5,y-5,10,10);
                    g.setColor(PATH);g.setStroke(new BasicStroke(1.5f));g.drawOval(x-5,y-5,10,10);
                }
                else
                {
                    g.setColor(new Color(117,218,219,185));g.fillOval(x-3,y-3,6,6);
                }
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
                LocalPoint lp=LocalPoint.fromWorld(world,GuideTravelCatalog.FORTIS_QUETZAL);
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
            for(int x=patch.minX;x<=patch.maxX;x++)for(int y=patch.minY;y<=patch.maxY;y++)
            {
                Polygon poly=Perspective.getCanvasTilePoly(client,LocalPoint.fromScene(x,y,world));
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
