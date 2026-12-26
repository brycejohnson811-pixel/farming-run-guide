package com.farmingrunguide;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.ScriptID;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.WorldType;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ExternalPluginsChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import static com.farmingrunguide.FarmData.*;

@PluginDependency(BankTagsPlugin.class)
@PluginDescriptor(
    name="Farming Run Guide",
    description="Personalized farming route planner, packing checklist and in-game patch guide. Use with Shortest Path for full-map trails.",
    tags={"farming","herbs","allotment","route","teleport","guide"}
)
public class FarmingRunGuidePlugin extends Plugin
{
    private static final EnumSet<Quest> RELEVANT_QUESTS=EnumSet.of(
        Quest.PRIEST_IN_PERIL,Quest.CHILDREN_OF_THE_SUN,Quest.TWILIGHTS_PROMISE,Quest.MY_ARMS_BIG_ADVENTURE,
        Quest.MAKING_FRIENDS_WITH_MY_ARM,Quest.THE_GREAT_BRAIN_ROBBERY,Quest.SONG_OF_THE_ELVES,
        Quest.LUNAR_DIPLOMACY,Quest.PLAGUE_CITY,Quest.GHOSTS_AHOY,Quest.DESERT_TREASURE_I,
        Quest.THE_DEPTHS_OF_DESPAIR,Quest.CLIENT_OF_KOUREND,Quest.EADGARS_RUSE,Quest.CABIN_FEVER,
        Quest.FAIRYTALE_II__CURE_A_QUEEN);
    @Inject private Client client;
    @Inject private ClientToolbar toolbar;
    @Inject private ConfigManager configManager;
    @Inject private ClientThread clientThread;
    @Inject private FarmBankController farmBank;
    @Inject private FarmVaultController farmVault;
    @Inject private FarmBankOverlay farmBankOverlay;
    @Inject private OverlayManager overlayManager;
    @Inject private GuideScene guideScene;
    @Inject private GuideGlobalPath guideGlobalPath;
    @Inject private FarmTravelItemOverlay farmTravelItemOverlay;
    @Inject private FarmTravelWidgetOverlay farmTravelWidgetOverlay;
    @Inject private FarmGuideStatusOverlay farmGuideStatusOverlay;
    @Inject private FarmGuideSceneOverlay farmGuideSceneOverlay;
    private volatile FarmingRunGuidePanel panel;
    private volatile NavigationButton navigation;
    GuideProgress.View guideView(){FarmingRunGuidePanel p=panel;return active&&p!=null?p.guideView():null;}
    void advanceGuide(boolean back)
    {
        FarmingRunGuidePanel p=panel;
        if(active&&p!=null)SwingUtilities.invokeLater(()->{if(active&&p==panel)p.advanceGuide(back);});
    }
    void walkFromHere()
    {
        clientThread.invokeLater(()->{if(active)guideScene.walkFromHere(guideView());});
    }
    private volatile boolean active,refreshRequested,resetRequested;
    private volatile int lifecycle;
    // These snapshots are accessed on the client thread. The panel only receives immutable copies.
    private Map<String,Integer> bank=Map.of(), vault=Map.of();
    private RunePouchContents bankPouch=RunePouchContents.EMPTY;
    private boolean bankSeen,vaultSeen,itemsDirty=true;
    private EnumSet<Quest> quests=EnumSet.noneOf(Quest.class);
    private int ticks;
    private Snapshot previous=Snapshot.offline();
    private String previousProfile;

    @Override protected void startUp()
    {
        active=true;int generation=++lifecycle; refreshRequested=true;resetRequested=true;
        overlayManager.add(farmBankOverlay);
        overlayManager.add(farmGuideStatusOverlay);overlayManager.add(farmGuideSceneOverlay);
        overlayManager.add(farmTravelItemOverlay);overlayManager.add(farmTravelWidgetOverlay);
        clientThread.invokeLater(()->{if(active&&generation==lifecycle){farmBank.start();farmVault.start();}});
        SwingUtilities.invokeLater(()->{
            if(!active||generation!=lifecycle)return;
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(configManager,()->refreshRequested=true);
            NavigationButton button=NavigationButton.builder().tooltip("Farming Run Guide").priority(7).icon(icon()).panel(p).build();
            p.setShortestPath(guideGlobalPath.available());
            panel=p;navigation=button;toolbar.addNavigation(button);
            refreshRequested=true;
        });
    }

    @Override protected void shutDown()
    {
        active=false; int generation=++lifecycle;
        overlayManager.remove(farmBankOverlay);
        overlayManager.remove(farmGuideStatusOverlay);overlayManager.remove(farmGuideSceneOverlay);
        overlayManager.remove(farmTravelItemOverlay);overlayManager.remove(farmTravelWidgetOverlay);
        clientThread.invokeLater(()->{if(!active&&generation==lifecycle){farmBank.stop();farmVault.stop();guideScene.clear();}});
        NavigationButton old=navigation;navigation=null;panel=null;
        if(old!=null)SwingUtilities.invokeLater(()->toolbar.removeNavigation(old));
        // Clear session data at the next start, no background tasks or external data access.
        refreshRequested=true;
    }

    // Other plugins can be installed, enabled or removed while the sidebar is open.
    @Subscribe public void onPluginChanged(PluginChanged event){refreshShortestPath();}
    @Subscribe public void onExternalPluginsChanged(ExternalPluginsChanged event){refreshShortestPath();}
    private void refreshShortestPath()
    {
        SwingUtilities.invokeLater(()->{
            FarmingRunGuidePanel p=panel;
            if(active&&p!=null)p.setShortestPath(guideGlobalPath.available());
        });
    }

    @Subscribe public void onPluginMessage(PluginMessage event){guideGlobalPath.message(event);}

    @Subscribe public void onGameStateChanged(GameStateChanged event)
    {
        if(!active)return;
        GameState state=event.getGameState();
        if(state==GameState.LOGIN_SCREEN||state==GameState.LOGIN_SCREEN_AUTHENTICATOR)
        {
            resetSession();guideScene.clear();
            publish(Snapshot.offline(),null,true);
            farmBank.tick(Map.of(),Snapshot.offline(),false);
            farmVault.tick(Map.of(),Snapshot.offline(),false);
        }
        if(state==GameState.LOGGED_IN)refreshRequested=true;
    }

    private void resetSession()
    {
        bank=Map.of();vault=Map.of();bankPouch=RunePouchContents.EMPTY;bankSeen=false;vaultSeen=false;quests=EnumSet.noneOf(Quest.class);ticks=0;itemsDirty=true;previousProfile=null;
    }

    @Subscribe public void onItemContainerChanged(ItemContainerChanged event)
    {
        if(!active||client.getGameState()!=GameState.LOGGED_IN)return;
        int id=event.getContainerId();
        if(id==InventoryID.BANK.getId())
        {
            bank=collect(event.getItemContainer(),true);bankSeen=true;itemsDirty=true;
        }
        else if(id==InventoryID.SEED_VAULT.getId())
        {
            if(vaultOpen()&&event.getItemContainer()!=null)
            {
                vault=collect(event.getItemContainer(),true);vaultSeen=true;
            }
            itemsDirty=true;
        }
        else if(id==InventoryID.INVENTORY.getId()||id==InventoryID.EQUIPMENT.getId())itemsDirty=true;
    }

    private boolean vaultOpen()
    {
        Widget widget=client.getWidget(InterfaceID.SeedVault.FRAME);
        return widget!=null&&!widget.isHidden();
    }

    @Subscribe public void onScriptPreFired(ScriptPreFired event)
    {
        if(active&&event.getScriptId()==ScriptID.SEED_VAULT_BUILD)farmVault.beforeBuild();
    }

    @Subscribe public void onScriptPostFired(ScriptPostFired event)
    {
        if(active&&event.getScriptId()==ScriptID.SEED_VAULT_BUILD)farmVault.afterBuild();
    }

    @Subscribe public void onWidgetClosed(WidgetClosed event)
    {
        if(!active||!event.isUnload())return;
        if(event.getGroupId()==InterfaceID.SEED_VAULT)farmVault.onClosed();
        else if(event.getGroupId()==InterfaceID.BANKMAIN)
            clientThread.invokeLater(()->{if(active)farmBank.onBankClosed();});
    }

    @Subscribe public void onVarbitChanged(VarbitChanged event)
    {
        if(active&&client.getGameState()==GameState.LOGGED_IN&&RunePouchContents.isPouchVarbit(event.getVarbitId()))
            itemsDirty=true;
    }

    @Subscribe public void onGameTick(GameTick tick)
    {
        if(!active||client.getGameState()!=GameState.LOGGED_IN||client.getLocalPlayer()==null)return;
        if(resetRequested){resetRequested=false;resetSession();refreshRequested=true;}
        ++ticks;
        guideScene.update(guideView());
        String profile=configManager.getRSProfileKey();
        boolean profileChanged=!Objects.equals(profile,previousProfile);
        if(profileChanged&&previousProfile!=null) { resetSession();refreshRequested=true; }
        previousProfile=profile;
        boolean forced=refreshRequested;
        refreshRequested=false;
        // Quest state uses a client script. Query only on a game tick, periodically or on request.
        if(forced||ticks==1||ticks%20==0)
        {
            EnumSet<Quest> updated=EnumSet.noneOf(Quest.class);
            for(Quest quest:RELEVANT_QUESTS)
                if(quest.getState(client)==QuestState.FINISHED)updated.add(quest);
            quests=updated;
        }
        Widget visibleBank=client.getWidget(InterfaceID.Bankmain.ITEMS);
        boolean bankOpen=visibleBank!=null&&!visibleBank.isHidden();
        boolean seedVaultOpen=vaultOpen();
        if(!forced&&!itemsDirty&&!bankOpen&&!seedVaultOpen&&ticks%5!=0)
        {
            farmBank.tick(Map.of(),previous,false);
            farmVault.tick(Map.of(),previous,false);
            return;
        }
        itemsDirty=false;
        if(bankOpen)
        {
            ItemContainer container=client.getItemContainer(InventoryID.BANK);
            if(container!=null){bank=collect(container,true);bankSeen=true;bankPouch=RunePouchContents.read(client,container);}
        }
        else bankPouch=RunePouchContents.EMPTY;
        if(seedVaultOpen)
        {
            ItemContainer container=client.getItemContainer(InventoryID.SEED_VAULT);
            if(container!=null){vault=collect(container,true);vaultSeen=true;}
        }
        ItemContainer inventory=client.getItemContainer(InventoryID.INVENTORY);
        Map<String,Integer> carried=new HashMap<>(collect(inventory,false));
        collect(client.getItemContainer(InventoryID.EQUIPMENT),false).forEach((k,v)->carried.merge(k,v,Integer::sum));
        // ItemContainerChanged provides a fresh bank snapshot when the bank is opened/updated.
        Snapshot state=new Snapshot(client.getRealSkillLevel(Skill.FARMING),client.getRealSkillLevel(Skill.MAGIC),
            client.getRealSkillLevel(Skill.AGILITY),client.getRealSkillLevel(Skill.COOKING),
            Book.of(client.getVarbitValue(VarbitID.SPELLBOOK)),quests,true,
            client.getVarbitValue(VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE)>0,
            client.getVarbitValue(VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE)>0,
            client.getVarbitValue(VarbitID.FREMENNIK_DIARY_HARD_COMPLETE)>0,
            bankSeen,client.getWorldType().contains(WorldType.MEMBERS),carried,bank,RunePouchContents.read(client,inventory),bankPouch,vault,vaultSeen);
        publish(state,profile,forced||profileChanged);
        FarmingRunGuidePanel p=panel;
        Map<Need,Integer> packing=p==null||profileChanged?Map.of():p.bankPacking();
        boolean showButtons=p!=null&&p.wantsStorageButtons();
        farmBank.tick(packing,state,showButtons);
        farmVault.tick(packing,state,showButtons);
    }

    private Map<String,Integer> collect(ItemContainer container,boolean storage)
    {
        if(container==null)return Map.of();
        Map<String,Integer> items=new HashMap<>();
        for(Item item:container.getItems())
        {
            if(item==null||item.getId()<=0||item.getQuantity()<=0)continue;
            ItemComposition composition=client.getItemDefinition(item.getId());
            if(composition==null||composition.getPlaceholderTemplateId()!=-1||(!storage&&composition.getNote()!=-1))continue;
            String name=normalize(composition.getMembersName());
            if(name.isEmpty())name=normalize(composition.getName());
            if(!name.isEmpty())items.merge(name,item.getQuantity(),Integer::sum);
        }
        return Map.copyOf(items);
    }

    private void publish(Snapshot state,String profile,boolean force)
    {
        if(!force&&state.equals(previous))return;
        previous=state;
        FarmingRunGuidePanel target=panel;
        if(target!=null)SwingUtilities.invokeLater(()->{
            if(active&&target==panel)target.acceptSnapshot(state,profile);
        });
    }

    /** Original sprout icon, not a copied game sprite. */
    private static BufferedImage icon()
    {
        BufferedImage image=new BufferedImage(24,24,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x99D398));g.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawLine(12,19,12,8);
        Path2D leaf=new Path2D.Double();leaf.moveTo(12,12);leaf.curveTo(4,12,3,6,3,4);leaf.curveTo(10,4,12,7,12,12);g.fill(leaf);
        leaf=new Path2D.Double();leaf.moveTo(12,9);leaf.curveTo(12,3,18,2,22,2);leaf.curveTo(22,8,18,10,12,9);g.fill(leaf);
        g.setColor(new Color(0xC69A69));g.drawLine(6,20,18,20);g.dispose();
        return image;
    }
}
