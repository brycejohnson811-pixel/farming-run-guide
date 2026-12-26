package com.farmingrunguide;

import java.awt.Rectangle;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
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
import net.runelite.client.util.Text;
import static com.farmingrunguide.FarmData.*;

/** A client-side visibility filter on actual seed-vault item widgets, with no rearrangement or simulated input. */
@Singleton
final class FarmVaultController
{
    private static final String NAME="Farming Run Guide - Vault";
    // Explicit native item/list containers. Never touch the search, scroll, quantity, or deposit controls.
    private static final int[] LISTS={InterfaceID.SeedVault.LIST,InterfaceID.SeedVault.OBJ_LIST,InterfaceID.SeedVault.TEXT_LIST,
        InterfaceID.SeedVault.FAVES,InterfaceID.SeedVault.CONTRACT_SEEDS,InterfaceID.SeedVault.MAIN_VAULT};

    private final Client client;
    private final ClientThread thread;
    private final VaultVisibility visibility=new VaultVisibility();
    private Map<Integer,String> labels=Map.of();
    private Map<Integer,String> storedNames=Map.of();
    private Set<String> wantedNames=Set.of();
    private boolean running,enabled,planReady;
    private Widget button;

    @Inject FarmVaultController(Client client,ClientThread thread){this.client=client;this.thread=thread;}

    void start(){running=true;}
    boolean isActive(){return running&&enabled&&isOpen();}
    String label(int id){return isActive()?labels.get(id):null;}

    private boolean isOpen()
    {
        Widget frame=client.getWidget(InterfaceID.SeedVault.FRAME);
        return frame!=null&&!frame.isHidden();
    }

    void tick(Map<Need,Integer> plan,Snapshot live,boolean showButton)
    {
        if(!running)return;
        if(!isOpen()||!live.loggedIn)
        {
            closeView();
            return;
        }
        planReady=plan.keySet().stream().anyMatch(SeedStock::isCropSeed)&&live.vaultSeen;
        Map<String,Integer> needed=VaultNeeds.of(plan,live);
        Map<Integer,String> next=new HashMap<>(), names=new HashMap<>();
        ItemContainer container=client.getItemContainer(InventoryID.SEED_VAULT);
        if(container==null)planReady=false;
        else for(Item item:container.getItems())
        {
            if(item==null||item.getId()<=0)continue;
            ItemComposition def=client.getItemDefinition(item.getId());
            if(def==null)continue;
            String name=normalize(def.getMembersName());
            if(name.isEmpty())name=normalize(def.getName());
            if(!name.isEmpty())names.put(item.getId(),name);
            Integer qty=needed.get(name);
            if(qty!=null&&item.getQuantity()>0&&def.getPlaceholderTemplateId()==-1)
                next.put(item.getId(),Integer.toString(Math.min(qty,item.getQuantity())));
        }
        labels=Map.copyOf(next);
        storedNames=Map.copyOf(names);
        wantedNames=Set.copyOf(needed.keySet());
        // A route disappearing while the view is active must not leave the vault apparently empty.
        if(!planReady&&enabled){enabled=false;visibility.restore(this::stillAttached);}
        // An open farming view always keeps its button, so there is a way back to the normal vault.
        if(showButton||enabled)ensureButton();
        else hideButton();
        applyFilter();
        updateButton();
    }

    /** Called before the game's vault build script, so native search/rebuild never inherits our hidden flags. */
    void beforeBuild(){if(enabled)visibility.restore(this::stillAttached);}

    /** The native build script may replace children; examine the new children without altering its slots. */
    void afterBuild()
    {
        if(isActive())applyFilter();
    }

    void onClosed()
    {
        visibility.restore(this::stillAttached);
        visibility.discard();
        enabled=false;planReady=false;labels=Map.of();storedNames=Map.of();wantedNames=Set.of();
        button=null;
    }

    private void closeView()
    {
        visibility.restore(this::stillAttached);
        enabled=false;planReady=false;labels=Map.of();storedNames=Map.of();wantedNames=Set.of();
        if(button!=null&&stillAttached(button))updateButton();
        else button=null;
    }

    private boolean stillAttached(Widget w)
    {
        // Dynamic children share their owner's packed widget ID, and have a distinct child index.
        Widget owner=client.getWidget(w.getId());
        return owner!=null&&(owner==w||(w.getIndex()>=0&&owner.getChild(w.getIndex())==w));
    }

    private void applyFilter()
    {
        if(!isActive()){visibility.restore(this::stillAttached);return;}
        Set<Widget> children=Collections.newSetFromMap(new IdentityHashMap<>());
        for(int id:LISTS)
        {
            Widget parent=client.getWidget(id);
            if(parent!=null&&!parent.isHidden())collectChildren(parent,children,0);
        }
        Set<Widget> hide=Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Widget> icons=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Widget w:children)
        {
            // These are actual item sprites, not the category headings or quantity buttons.
            if(w.getType()==WidgetType.GRAPHIC&&w.getItemId()>0)
            {
                icons.add(w);
                if(w.getItemQuantity()<=0||!labels.containsKey(w.getItemId()))hide.add(w);
            }
        }
        // The game can draw names/quantities in TEXT_LIST rather than in the item widget.
        // Hide exact known item-name labels or text unambiguously within one item's own bounds.
        // Do not guess at a label's meaning or move a row.
        for(Widget w:children)
        {
            if(w.getType()!=WidgetType.TEXT)continue;
            String text=normalize(Text.removeTags(w.getText()==null?"":w.getText()));
            if(!text.isEmpty()&&storedNames.containsValue(text))
            {
                if(!wantedNames.contains(text))hide.add(w);
                continue;
            }
            Rectangle b=w.getBounds();
            if(b.width<=0||b.height<=0)continue;
            Widget associated=null;
            for(Widget icon:icons)
            {
                if(!icon.getBounds().contains(b))continue;
                if(associated!=null){associated=null;break;}
                associated=icon;
            }
            if(associated!=null&&hide.contains(associated))hide.add(w);
        }
        visibility.apply(hide,this::stillAttached);
    }

    private static void collectChildren(Widget parent,Set<Widget> result,int depth)
    {
        if(depth>2)return;
        Widget[] widgets=parent.getChildren();
        if(widgets==null)widgets=parent.getDynamicChildren();
        if(widgets==null)return;
        for(Widget w:widgets)
        {
            if(w==null||!result.add(w))continue;
            if(w.getType()==WidgetType.LAYER)collectChildren(w,result,depth+1);
        }
    }

    private static Widget existingButton(Widget frame)
    {
        Widget[] children=frame.getChildren();
        if(children!=null)
            for(Widget w:children)if(w!=null&&NAME.equals(w.getName()))return w;
        return null;
    }

    private void hideButton()
    {
        Widget frame=client.getWidget(InterfaceID.SeedVault.FRAME);
        Widget existing=frame==null?null:existingButton(frame);
        if(existing!=null&&!existing.isSelfHidden())existing.setHidden(true);
        button=null;
    }

    private void ensureButton()
    {
        Widget frame=client.getWidget(InterfaceID.SeedVault.FRAME);
        if(frame==null||frame.isHidden())return;
        Widget existing=existingButton(frame);
        boolean created=existing==null;
        button=created?frame.createChild(-1,WidgetType.GRAPHIC):existing;
        if(created)
        {
            button.setName(NAME);button.setSpriteId(SpriteID.SKILL_FARMING);
            button.setOriginalWidth(22);button.setOriginalHeight(22);
            button.setXPositionMode(WidgetPositionMode.ABSOLUTE_RIGHT);
            button.setYPositionMode(WidgetPositionMode.ABSOLUTE_TOP);
            button.setOriginalY(3);
        }
        int offset=headerOffset(frame);
        if(created||button.getOriginalX()!=offset||button.isSelfHidden())
        {
            button.setOriginalX(offset);button.setHidden(false);button.revalidate();
        }
        button.setHasListener(true);
        button.setOnOpListener((JavaScriptCallback)event->thread.invokeLater(this::toggle));
        button.setClickMask(1<<1); // only our own plugin button has a click action
    }

    private int headerOffset(Widget frame)
    {
        Rectangle bounds=frame.getBounds();
        for(int offset=32;offset<=104;offset+=24)
        {
            Rectangle candidate=new Rectangle(bounds.x+bounds.width-offset-22,bounds.y+3,22,22);
            if(!collides(candidate,frame.getChildren())&&!collides(candidate,frame.getStaticChildren()))return offset;
        }
        return 32;
    }

    private boolean collides(Rectangle candidate,Widget[] widgets)
    {
        if(widgets==null)return false;
        for(Widget w:widgets)
        {
            if(w==null||w==button||w.isHidden())continue;
            Rectangle b=w.getBounds();
            if(b.width>0&&b.width<=90&&b.height>0&&b.height<=40&&candidate.intersects(b))return true;
        }
        return false;
    }

    void toggle()
    {
        if(!running||!isOpen())return;
        if(enabled)enabled=false;
        else if(planReady)enabled=true;
        applyFilter();updateButton();
    }

    private void updateButton()
    {
        if(button==null)return;
        button.setOpacity(enabled?0:planReady?65:150);
        button.setAction(0,enabled?(labels.isEmpty()?"No needed seeds here - show entire vault":"Show entire vault"):
            planReady?"Show farming seeds":"No farming seeds planned");
    }

    void stop()
    {
        running=false;closeView();
        if(button!=null&&stillAttached(button))
        {
            button.setAction(0,null);button.setOnOpListener((Object[])null);
            button.setClickMask(0);button.setHasListener(false);button.setHidden(true);
        }
        button=null;
    }
}
