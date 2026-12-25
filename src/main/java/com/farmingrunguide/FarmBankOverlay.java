package com.farmingrunguide;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;

/** Sprite outline and outstanding amount in the active farming bank or vault view. */
final class FarmBankOverlay extends WidgetItemOverlay
{
    private static final Color GREEN=new Color(0x7DF5A0);
    private final FarmBankController bank;
    private final FarmVaultController vault;
    private final ItemManager items;
    @Inject FarmBankOverlay(FarmBankController bank,FarmVaultController vault,ItemManager items)
    {
        this.bank=bank;this.vault=vault;this.items=items;
        showOnBank();
        showOnInterfaces(InterfaceID.SEED_VAULT);
    }
    @Override public void renderItemOverlay(Graphics2D graphics,int itemId,WidgetItem widgetItem)
    {
        String label=(widgetItem.getWidget().getId()>>>16)==InterfaceID.SEED_VAULT?vault.label(itemId):bank.label(itemId);
        if(label==null||widgetItem.getQuantity()<=0)return;
        Rectangle b=widgetItem.getCanvasBounds();
        BufferedImage outline=items.getItemOutline(itemId,widgetItem.getQuantity(),GREEN);
        Graphics2D g=(Graphics2D)graphics.create();
        if(outline!=null)g.drawImage(outline,b.x,b.y,null);
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,10));
        int width=g.getFontMetrics().stringWidth(label);
        int x=Math.max(b.x,b.x+b.width-width-1), y=b.y+b.height-1;
        g.setColor(new Color(0,0,0,200));g.fillRoundRect(x-1,y-10,width+2,12,3,3);
        g.setColor(GREEN);g.drawString(label,x,y);
        g.dispose();
    }
}
