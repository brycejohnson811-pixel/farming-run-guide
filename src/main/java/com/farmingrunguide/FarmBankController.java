package com.farmingrunguide;

import java.awt.Rectangle;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.SpriteID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.bank.BankSearch;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import static com.farmingrunguide.FarmData.*;

/** Client-thread-only bank filter. Uses a transient registered tag, not persistent bank tags. */
@Singleton
final class FarmBankController
{
    private static final String TAG="farming-run-guide:needed";
    private static final String NAME="Farming Run Guide";
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private BankTagsService bankTags;
    @Inject private TagManager tags;
    @Inject private BankSearch search;
    @Inject private ConfigManager config;

    private boolean running,planReady;
    private Widget button;
    private Map<Integer,String> matches=Map.of();

    void start()
    {
        if(running)return;
        running=true;
        tags.registerTag(TAG,id->matches.containsKey(id));
        cleanupRememberedTag();
    }

    boolean isActive()
    {
        return running&&TAG.equals(bankTags.getActiveTag())&&bankOpen();
    }

    private boolean bankOpen()
    {
        Widget items=client.getWidget(InterfaceID.Bankmain.ITEMS);
        return items!=null&&!items.isHidden();
    }

    String label(int itemId) { return isActive()?matches.get(itemId):null; }

    void tick(Map<Need,Integer> packing,Snapshot live,boolean showButton)
    {
        if(!running)return;
        if(!bankOpen())
        {
            cleanupRememberedTag();
            matches=Map.of();planReady=false;button=null;
            return;
        }
        planReady=live.loggedIn&&!packing.isEmpty();
        BankNeeds needs=BankNeeds.of(packing,live);
        Map<Integer,String> next=new HashMap<>();
        ItemContainer bank=client.getItemContainer(InventoryID.BANK);
        if(bank!=null)
        {
            for(Item item:bank.getItems())
            {
                if(item==null||item.getQuantity()<=0||item.getId()<=0)continue;
                ItemComposition def=client.getItemDefinition(item.getId());
                if(def==null||def.getPlaceholderTemplateId()!=-1)continue;
                String name=normalize(def.getMembersName());
                if(name.isEmpty())name=normalize(def.getName());
                String label=needs.label(item.getId(),name);
                if(label!=null)next.put(item.getId(),label);
            }
        }
        boolean filterChanged=!matches.keySet().equals(next.keySet());
        matches=Map.copyOf(next);
        // An open farming view always keeps its button, so there is a way back to the normal bank.
        if(showButton||isActive())ensureButton();
        else hideButton();
        if(isActive()&&filterChanged)
            clientThread.invokeLater(()->{if(isActive())search.layoutBank();});
        updateButton();
    }

    private static Widget existingButton(Widget frame)
    {
        Widget[] children=frame.getChildren();
        if(children!=null)
            for(Widget child:children)
                if(child!=null&&NAME.equals(child.getName()))return child;
        return null;
    }

    private void hideButton()
    {
        Widget frame=client.getWidget(InterfaceID.Bankmain.FRAME);
        Widget existing=frame==null?null:existingButton(frame);
        if(existing!=null&&!existing.isSelfHidden())existing.setHidden(true);
        button=null;
    }

    private void ensureButton()
    {
        Widget frame=client.getWidget(InterfaceID.Bankmain.FRAME);
        if(frame==null||frame.isHidden())return;
        Widget existing=existingButton(frame);
        boolean found=existing!=null;
        if(found)button=existing;
        else
        {
            button=frame.createChild(-1,WidgetType.GRAPHIC);
            button.setName(NAME);
            button.setSpriteId(SpriteID.SKILL_FARMING);
            button.setOriginalWidth(22);
            button.setOriginalHeight(22);
            button.setXPositionMode(WidgetPositionMode.ABSOLUTE_RIGHT);
            button.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
            button.setOriginalY(3);
        }
        int offset=headerOffset(frame);
        if(button.getOriginalX()!=offset || button.isHidden() || !found)
        {
            button.setOriginalX(offset);
            button.setHidden(false);
            button.revalidate();
        }
        button.setHasListener(true);
        // Scripted, client-only widget operation. Never sends any withdrawal or game input.
        button.setOnOpListener((JavaScriptCallback)event->clientThread.invokeLater(this::toggle));
        button.setClickMask(1<<1);
    }

    /** Reserve the close/menu area and shift left if another small header control occupies the slot. */
    private int headerOffset(Widget frame)
    {
        Rectangle bounds=frame.getBounds();
        for(int offset=72;offset<=168;offset+=24)
        {
            Rectangle candidate=new Rectangle(bounds.x+bounds.width-offset-22,bounds.y+3,22,22);
            if(!intersectsControl(candidate,frame.getChildren())&&!intersectsControl(candidate,frame.getStaticChildren())
                &&!intersectsControl(candidate,new Widget[]{client.getWidget(InterfaceID.Bankmain.MENU_BUTTON),
                    client.getWidget(InterfaceID.Bankmain.WORNITEMS_BUTTON)}))return offset;
        }
        return 72;
    }

    private boolean intersectsControl(Rectangle candidate,Widget[] widgets)
    {
        if(widgets==null)return false;
        for(Widget other:widgets)
        {
            if(other==null||other==button||other.isHidden())continue;
            Rectangle b=other.getBounds();
            if(b.width>0&&b.width<=90&&b.height>0&&b.height<=40&&b.intersects(candidate))return true;
        }
        return false;
    }

    private void updateButton()
    {
        if(button==null)return;
        boolean on=isActive();
        button.setOpacity(on?0:planReady?65:150);
        button.setAction(0,on?(matches.isEmpty()?"No matching supplies - show entire bank":"Show entire bank"):planReady?"Show farming supplies":"No farming run planned");
    }

    private void toggle()
    {
        if(!running||!bankOpen())return;
        if(isActive())bankTags.closeBankTag();
        else if(planReady)
        {
            bankTags.openBankTag(TAG,BankTagsService.OPTION_HIDE_TAG_NAME|BankTagsService.OPTION_NO_LAYOUT);
        }
        updateButton();
    }

    // Bank Tags can remember its last active tab. Use its own public close operation
    // rather than modifying another plugin's configuration. Check its saved selection
    // read-only because the active tag can already be null after a bank unload.
    private void cleanupRememberedTag()
    {
        if(shouldCloseRememberedTag(bankTags.getActiveTag(),config.getConfiguration("banktags","tab")))
            bankTags.closeBankTag();
    }

    static boolean shouldCloseRememberedTag(String active,String remembered)
    {
        return TAG.equals(active)||(active==null&&TAG.equals(remembered));
    }

    void onBankClosed()
    {
        if(!running)return;
        cleanupRememberedTag();
        matches=Map.of();planReady=false;button=null;
    }

    void stop()
    {
        if(!running)return;
        cleanupRememberedTag();
        tags.unregisterTag(TAG);
        running=false;planReady=false;matches=Map.of();
        if(button!=null)
        {
            button.setAction(0,null);
            button.setOnOpListener((Object[])null);
            button.setClickMask(0);button.setHasListener(false);button.setHidden(true);
            button=null;
        }
    }
}
