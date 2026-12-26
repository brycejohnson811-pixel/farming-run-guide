package com.farmingrunguide;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import static com.farmingrunguide.FarmData.*;

final class FarmingRunGuidePanel extends PluginPanel
{
    static final String GROUP="farmingrunguide";
    private static final Color GREEN=new Color(0x99D398), MUTED=new Color(0xB1B6B2),
        GOLD=new Color(0xE9BC72), CARD=new Color(0x292D29);
    private final ConfigManager config;
    private final Runnable refresh;
    private final Options options=new Options();
    private final JComboBox<RunType> runType=new JComboBox<>(RunType.values());
    private static final String AUTO_HERB="Auto (highest level)";
    private final JComboBox<Object> herb=new JComboBox<>();
    private final JComboBox<Crop> allotment=new JComboBox<>();
    private final JComboBox<Compost> compost=new JComboBox<>(Compost.values());
    private final JComboBox<Object> start=new JComboBox<>();
    private final JCheckBox toolsStored=check("Leprechaun has tools"), water=check("Bring watering can"), compostStored=check("Leprechaun has compost");
    private final JCheckBox weiss=check("Weiss Fire of Nourishment built"), visited=check("First Varlamore visit completed"),
        fairyUnlocked=check("Fairy ring permission unlocked");
    private final Map<Family,JComboBox<Access>> travelAccess=new EnumMap<>(Family.class);
    private final Map<Family,JLabel> travelStatus=new EnumMap<>(Family.class);
    private final JPanel body=new JPanel(new BorderLayout()), routeView=column(), travelView=column(), list=column();
    private final JLabel subtitle=wrapped("",MUTED), summary=wrapped("",GREEN), progress=wrapped("",MUTED);
    private final JButton startRun=new JButton("Start run"), refreshButton=new JButton("Refresh");
    private final JCheckBox onScreenGuide=check("Show in-game guide and trail");
    private final JCheckBox globalTrail=check("Full map trail (Shortest Path)");
    private final JButton nextTask=new JButton("Done / next"), backTask=new JButton("Previous");
    private final JLabel currentTask=wrapped("",GREEN);
    private final JPanel guideCard=card(), cropSettings=column();
    private final JLabel travelOnlyNote=wrapped("Teleports and travel supplies only. Bring your own seeds, tools and compost.",MUTED);
    private static final String PATH_MISSING="Works best with the Shortest Path plugin. Install it from the Plugin Hub for full-map walking trails. Without it, trails only cover the area around you.";
    private final JLabel shortestPathNote=wrapped(PATH_MISSING,GOLD);
    void setShortestPath(boolean available)
    {
        setWrapped(shortestPathNote,available?"Shortest Path detected. Full-map walking trails are available.":PATH_MISSING);
        shortestPathNote.setForeground(available?GREEN:GOLD);
    }
    private volatile boolean open,runActive;
    /** The bank and seed vault buttons only appear while planning in this sidebar or during a run. */
    boolean wantsStorageButtons(){return open||runActive;}
    @Override public void onActivate(){open=true;}
    @Override public void onDeactivate(){open=false;}
    private GuideProgress guide;
    private volatile GuideProgress.View guideView;
    GuideProgress.View guideView(){return guideView;}
    private Snapshot snapshot=Snapshot.offline(), packingSnapshot;
    private RunPlanner.Plan plan;
    private volatile Map<Need,Integer> bankPacking=Map.of();
    Map<Need,Integer> bankPacking(){return bankPacking;}
    private String profileKey;
    private boolean applying, frozen;
    private int lastCropLevel=-1;

    FarmingRunGuidePanel(ConfigManager config,Runnable refresh)
    {
        this.config=config; this.refresh=refresh;
        options.autoHerb=true;
        onScreenGuide.setSelected(true);globalTrail.setSelected(true);
        // Also covers hiding the whole sidebar, which does not deactivate the selected panel.
        addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.SHOWING_CHANGED)!=0)open=isShowing();});
        setLayout(new BorderLayout(0,8));
        setBackground(ColorScheme.DARK_GRAY_COLOR);
        JPanel shell=column();
        JLabel title=new JLabel("Farming Run Guide");
        title.setForeground(GREEN); title.setFont(title.getFont().deriveFont(Font.BOLD,15f)); title.setAlignmentX(Component.LEFT_ALIGNMENT);
        shell.add(title); shell.add(Box.createVerticalStrut(4)); shell.add(subtitle);
        JPanel tabs=new JPanel(new GridLayout(1,2,4,0)); tabs.setOpaque(false); tabs.setAlignmentX(Component.LEFT_ALIGNMENT); tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));
        JButton routeTab=new JButton("Run plan"), travelTab=new JButton("Teleports");
        routeTab.addActionListener(e->switchTab(false)); travelTab.addActionListener(e->switchTab(true));
        tabs.add(routeTab); tabs.add(travelTab); shell.add(Box.createVerticalStrut(8)); shell.add(tabs);
        shell.add(Box.createVerticalStrut(8));
        shell.add(body);
        add(shell,BorderLayout.NORTH);
        body.setOpaque(false); body.setAlignmentX(Component.LEFT_ALIGNMENT);
        buildRouteView();
        buildTravelView();
        switchTab(false);
        applyInputs();
        renderPlan();
    }

    private void buildRouteView()
    {
        JPanel settings=card();
        settings.add(heading("Plan your run"));
        settings.add(label("Patch types")); settings.add(combo(runType));
        cropSettings.add(label("Herb crop")); cropSettings.add(combo(herb));
        cropSettings.add(wrapped("Auto uses your highest-level eligible seeds first, mixing types if needed. Opening your bank and seed vault is optional; it counts seeds stored there.",MUTED));
        cropSettings.add(label("Allotment crop")); cropSettings.add(combo(allotment));
        cropSettings.add(label("Compost")); cropSettings.add(combo(compost));
        cropSettings.add(toolsStored);cropSettings.add(compostStored);cropSettings.add(water);
        settings.add(cropSettings);settings.add(travelOnlyNote);
        settings.add(label("Start location"));
        start.addItem("Any bank / anywhere"); for(Site s:Site.values()) start.addItem(s);
        settings.add(combo(start));
        settings.add(Box.createVerticalStrut(6));settings.add(shortestPathNote);
        routeView.add(settings); routeView.add(Box.createVerticalStrut(8));

        JPanel controls=new JPanel(new GridLayout(1,2,4,0)); controls.setOpaque(false); controls.setAlignmentX(Component.LEFT_ALIGNMENT); controls.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));
        refreshButton.addActionListener(e->{refresh.run(); if(!frozen) rebuild();});
        startRun.addActionListener(e->{
            if(frozen) {frozen=false;guide=null;guideView=null;packingSnapshot=null;refresh.run();rebuild();}
            else if(plan!=null&&!plan.steps.isEmpty()) {frozen=true;guide=new GuideProgress(plan,options);packingSnapshot=snapshot;renderPlan();}
            updateEnabled();
        });
        controls.add(startRun); controls.add(refreshButton); routeView.add(controls);
        routeView.add(Box.createVerticalStrut(6)); routeView.add(summary);
        routeView.add(progress); routeView.add(Box.createVerticalStrut(6));
        guideCard.add(heading("Current step"));guideCard.add(currentTask);guideCard.add(onScreenGuide);guideCard.add(globalTrail);
        JPanel taskButtons=new JPanel(new GridLayout(1,2,4,0));taskButtons.setOpaque(false);taskButtons.setAlignmentX(Component.LEFT_ALIGNMENT);
        taskButtons.setMaximumSize(new Dimension(Integer.MAX_VALUE,30));taskButtons.add(backTask);taskButtons.add(nextTask);
        guideCard.add(taskButtons);routeView.add(guideCard);routeView.add(Box.createVerticalStrut(6));routeView.add(list);
        nextTask.addActionListener(e->advanceGuide(false));
        backTask.addActionListener(e->advanceGuide(true));
        globalTrail.addActionListener(e->{if(!applying){write("globalTrail",Boolean.toString(globalTrail.isSelected()));updateGuide();}});
        onScreenGuide.addActionListener(e->{if(!applying){write("onScreenGuide",Boolean.toString(onScreenGuide.isSelected()));updateGuide();}});

        runType.addActionListener(e->optionChanged());
        herb.addActionListener(e->optionChanged());
        allotment.addActionListener(e->optionChanged());
        compost.addActionListener(e->optionChanged());
        start.addActionListener(e->optionChanged());
        toolsStored.addActionListener(e->optionChanged()); water.addActionListener(e->optionChanged()); compostStored.addActionListener(e->optionChanged());
    }

    private void buildTravelView()
    {
        travelView.add(wrapped("Auto checks worn items, inventory and the last bank snapshot. Confirmed means you can supply that option; Off excludes it. Open your bank once to detect stored items.",MUTED));
        travelView.add(Box.createVerticalStrut(6));
        JPanel special=card(); special.add(heading("Additional unlocks"));
        special.add(weiss); special.add(visited); special.add(fairyUnlocked);
        special.add(wrapped("The Weiss fire and partial fairy-ring unlock cannot be safely inferred. Only confirm after completing them.",MUTED));
        travelView.add(special);travelView.add(Box.createVerticalStrut(6));
        for(Family family:Family.values())
        {
            JPanel row=card();
            row.add(wrapped(family.label,Color.WHITE));
            JComboBox<Access> select=new JComboBox<>(Access.values());
            select.setSelectedItem(Access.AUTO);
            select.addActionListener(e->optionChanged());
            travelAccess.put(family,select); row.add(combo(select));
            JLabel status=wrapped("Waiting for character",MUTED);travelStatus.put(family,status);row.add(status);
            if(family==Family.TABLETS) row.add(wrapped("Confirmed: you can acquire any listed tablet; choose Auto to require detection.",MUTED));
            if(family==Family.BASALT) row.add(wrapped("Confirmed: both basalt varieties can be supplied; Auto detects each separately.",MUTED));
            if(family==Family.TITHE||family==Family.TROUBLE) row.add(wrapped("Confirm access and a ready shared cooldown. Only one minigame teleport is used.",MUTED));
            if(family.name().startsWith("POH_")) row.add(wrapped("Requires confirmation of this exact house feature. Bring a house tab for each visit.",MUTED));
            if(family==Family.SPELLS) row.add(wrapped("Checks live spellbook, Magic level and quest requirements. Runes are listed even if not yet packed.",MUTED));
            travelView.add(row); travelView.add(Box.createVerticalStrut(4));
        }
    }

    private void switchTab(boolean travel)
    {
        body.removeAll(); body.add(travel?travelView:routeView,BorderLayout.NORTH);
        body.revalidate(); body.repaint(); revalidate();
    }

    void acceptSnapshot(Snapshot incoming,String key)
    {
        // All UI state is touched only on Swing's EDT.
        if(!incoming.loggedIn)
        {
            frozen=false; guide=null;guideView=null; packingSnapshot=null;
            if(snapshot.loggedIn){profileKey=null;loadProfile();} lastCropLevel=-1;
        }
        boolean profileChanged=incoming.loggedIn && !Objects.equals(profileKey,key);
        if(profileChanged)
        {
            profileKey=key; frozen=false; guide=null;guideView=null; packingSnapshot=null;
            loadProfile(); lastCropLevel=-1;
        }
        boolean changed=profileChanged||!snapshot.equals(incoming);
        snapshot=incoming;
        if(snapshot.loggedIn&&lastCropLevel!=snapshot.farming&&!frozen) updateCropChoices();
        if(changed&&!frozen) rebuild();
        else if(changed) {updateStatus(); updateEnabled();}
    }

    private void loadProfile()
    {
        onScreenGuide.setSelected(read("onScreenGuide")==null||Boolean.parseBoolean(read("onScreenGuide")));
        globalTrail.setSelected(read("globalTrail")==null||Boolean.parseBoolean(read("globalTrail")));
        options.runType=parse(RunType.class,read("runType"),RunType.BOTH);
        options.herb=parse(Crop.class,read("herb"),Crop.RANARR);
        options.autoHerb=read("autoHerb")==null||Boolean.parseBoolean(read("autoHerb"));
        options.allotment=parse(Crop.class,read("allotment"),Crop.POTATO);
        options.compost=parse(Compost.class,read("compost"),Compost.ULTRA);
        options.startAt=null;
        options.toolsStored=Boolean.parseBoolean(read("toolsStored"));
        options.waterAllotments=Boolean.parseBoolean(read("water"));
        options.compostStored=Boolean.parseBoolean(read("compostStored"));
        options.weissFire=Boolean.parseBoolean(read("weissFire"));
        options.varlamoreVisited=Boolean.parseBoolean(read("visited"));
        options.fairyUnlocked=Boolean.parseBoolean(read("fairy"));
        options.access.clear();
        for(Family family:Family.values())
            options.access.put(family,parse(Access.class,read("access_"+family.name()),Access.AUTO));
        applyInputs();
    }

    private void applyInputs()
    {
        applying=true;
        try
        {
            runType.setSelectedItem(options.runType); compost.setSelectedItem(options.compost);
            start.setSelectedItem(options.startAt==null?"Any bank / anywhere":options.startAt);
            toolsStored.setSelected(options.toolsStored); water.setSelected(options.waterAllotments);compostStored.setSelected(options.compostStored);
            weiss.setSelected(options.weissFire); visited.setSelected(options.varlamoreVisited); fairyUnlocked.setSelected(options.fairyUnlocked);
            for(Family family:Family.values()) travelAccess.get(family).setSelectedItem(options.access(family));
        }
        finally { applying=false; }
    }

    private void updateCropChoices()
    {
        applying=true;
        try
        {
            lastCropLevel=snapshot.farming;
            DefaultComboBoxModel<Object> herbChoices=new DefaultComboBoxModel<>();
            herbChoices.addElement(AUTO_HERB);
            for(Crop crop:Crop.eligible(snapshot.farming,true))herbChoices.addElement(crop);
            herb.setModel(herbChoices);
            allotment.setModel(new DefaultComboBoxModel<>(Crop.eligible(snapshot.farming,false)));
            options.herb=eligibleOrFirst(options.herb,true);
            herb.setSelectedItem(options.autoHerb||options.herb==null?AUTO_HERB:options.herb);
            allotment.setSelectedItem(eligibleOrFirst(options.allotment,false));
            options.allotment=(Crop)allotment.getSelectedItem();
        }
        finally { applying=false; }
    }
    private Crop eligibleOrFirst(Crop crop,boolean isHerb)
    {
        Crop[] choices=Crop.eligible(snapshot.farming,isHerb);
        if(crop!=null&&crop.herb==isHerb&&crop.level<=snapshot.farming) return crop;
        return choices.length==0?null:choices[0];
    }

    private void optionChanged()
    {
        if(applying||frozen||!snapshot.loggedIn) return;
        options.runType=(RunType)runType.getSelectedItem();
        options.autoHerb=!(herb.getSelectedItem() instanceof Crop);
        if(!options.autoHerb)options.herb=(Crop)herb.getSelectedItem();
        options.allotment=(Crop)allotment.getSelectedItem();
        options.compost=(Compost)compost.getSelectedItem();
        options.startAt=start.getSelectedItem() instanceof Site?(Site)start.getSelectedItem():null;
        options.toolsStored=toolsStored.isSelected(); options.waterAllotments=water.isSelected();options.compostStored=compostStored.isSelected();
        options.weissFire=weiss.isSelected();options.varlamoreVisited=visited.isSelected();options.fairyUnlocked=fairyUnlocked.isSelected();
        for(Family f:Family.values()) options.access.put(f,(Access)travelAccess.get(f).getSelectedItem());
        saveProfile(); rebuild();
    }
    private String read(String key) { return profileKey==null?null:config.getRSProfileConfiguration(GROUP,key); }
    private void write(String key,String value) { if(profileKey!=null) config.setRSProfileConfiguration(GROUP,key,value); }
    private void saveProfile()
    {
        write("runType",options.runType.name());write("compost",options.compost.name());
        write("autoHerb",Boolean.toString(options.autoHerb));
        if(options.herb!=null)write("herb",options.herb.name());
        if(options.allotment!=null)write("allotment",options.allotment.name());
        write("toolsStored",Boolean.toString(options.toolsStored));write("water",Boolean.toString(options.waterAllotments));write("compostStored",Boolean.toString(options.compostStored));
        write("weissFire",Boolean.toString(options.weissFire));write("visited",Boolean.toString(options.varlamoreVisited));
        write("fairy",Boolean.toString(options.fairyUnlocked));
        for(Family f:Family.values()) write("access_"+f.name(),options.access(f).name());
    }
    private static <T extends Enum<T>> T parse(Class<T> type,String value,T fallback)
    { try { return value==null?fallback:Enum.valueOf(type,value); } catch(IllegalArgumentException e) {return fallback;} }

    private void rebuild() { if(!frozen)plan=RunPlanner.plan(snapshot,options); renderPlan(); }
    private void updateStatus()
    {
        if(!snapshot.loggedIn) setWrapped(subtitle,"Log in to read your character's unlocks.");
        else setWrapped(subtitle,"Farming "+snapshot.farming+" · Magic "+snapshot.magic+" · "+snapshot.book.name().toLowerCase(java.util.Locale.ROOT)
            +"\n"+(snapshot.bankSeen?"Bank scanned":"Bank not scanned")+(options.runType.travelOnly?"":" · "+
            (snapshot.vaultSeen?"Seed vault scanned":"Seed vault not scanned")));
    }

    private void renderPlan()
    {
        bankPacking=plan!=null&&plan.ready&&snapshot.loggedIn?
            Map.copyOf(frozen&&guide!=null?RunPlanner.pack(guide.remaining(),options):plan.packing):Map.of();
        updateStatus(); updateTravelStatus(); list.removeAll(); updateGuide();
        if(plan==null||!plan.ready)
        {
            setWrapped(summary,snapshot.loggedIn?"Farming patches require a members world.":"Waiting for character data.");
            setWrapped(progress,"");updateEnabled();finishRender();return;
        }
        int unlocked=plan.candidates.stream().mapToInt(c->c.count()).sum();
        setWrapped(summary,plan.herbs+" herb · "+plan.allotments+" allotment patches\n"+
            plan.steps.size()+" stops · ~"+duration(plan.seconds)+" travel");
        setProgress();
        Snapshot planningStock=frozen?packingSnapshot:snapshot;
        int herbUnlocked=plan.candidates.stream().mapToInt(c->c.herbs).sum();
        boolean autoSelect=options.autoHerb&&!options.runType.travelOnly;
        boolean unseenHerbs=autoSelect&&SeedStock.mayHaveUnseenHerbs(planningStock);
        int herbStock=autoSelect&&!unseenHerbs?SeedStock.bestHerbs(planningStock,herbUnlocked).size():herbUnlocked;
        if(autoSelect&&options.runType.herbs)
        {
            JPanel chosen=card();chosen.add(heading("Auto herb selection"));
            Map<Crop,Integer> allocated=new EnumMap<>(Crop.class);
            for(RunPlanner.Step step:plan.steps)
                if(step.herbCrop!=null)allocated.merge(step.herbCrop,step.patch.herbs,Integer::sum);
            int own=plan.steps.stream().filter(step->step.herbCrop==null).mapToInt(step->step.patch.herbs).sum();
            if(allocated.isEmpty()&&own==0)chosen.add(wrapped("No eligible owned seed allocated.",GOLD));
            else
            {
                java.util.List<Crop> crops=new java.util.ArrayList<>(allocated.keySet());
                crops.sort(java.util.Comparator.comparingInt((Crop crop)->crop.level).reversed());
                for(Crop crop:crops)
                    chosen.add(wrapped(crop.label+" · "+allocated.get(crop)+" patch(es)",GREEN));
            }
            if(own>0)
                chosen.add(wrapped("Your own herb seeds · "+own+" patch(es)\nBring one seed for each. You can start without opening your bank or vault.",GREEN));
            if(herbStock<herbUnlocked)
                chosen.add(wrapped("Observed eligible seed stock covers "+herbStock+" of "+herbUnlocked+" unlocked herb patches.",GOLD));
            if(!planningStock.bankSeen||!planningStock.vaultSeen)
                chosen.add(wrapped("Optional: open "+(!planningStock.bankSeen&&!planningStock.vaultSeen?"your bank and Farming Guild seed vault":!planningStock.bankSeen?"your bank":"the Farming Guild seed vault")+" to count seeds stored there.",MUTED));
            list.add(chosen);list.add(Box.createVerticalStrut(8));
        }
        if(plan.steps.isEmpty())
            list.add(wrapped(autoSelect&&options.runType==RunType.HERBS&&herbStock==0&&herbUnlocked>0?
                "No eligible herb seeds found in your inventory, bank or seed vault. Get some or choose a specific herb manually.":
                unlocked>0?"No supported transport detected. Carry a teleport item, open your bank, enable your available methods in Teleports, or choose a starting patch.":"No patches available for your current selections.",GOLD));
        else
        {
            if(!frozen)list.add(wrapped("Travel estimate only. Harvesting and planting time varies. Start run to lock the plan.",MUTED));
            JPanel packing=card(); packing.add(heading(options.runType.travelOnly?"Travel supplies":frozen?"Original packing list":"Packing list"));
            packing.add(wrapped(options.runType.travelOnly?"Click the Farming icon in your bank to highlight outstanding teleport items and runes. Bring your own farming supplies.":"Click the Farming icon in your bank or seed vault to show and highlight outstanding supplies stored there.",MUTED));
            if(frozen)packing.add(wrapped("The bank and vault views count only unfinished stops.",MUTED));
            if(plan.packing.isEmpty())packing.add(wrapped("No travel items required for this route.",GREEN));
            Snapshot stock=frozen?packingSnapshot:snapshot;
            if(stock.pouch.kind!=RunePouchContents.Kind.NONE)
                packing.add(wrapped(stock.pouch.kind.label+" ("+stock.pouch.kind.slots+" slots) detected",GREEN));
            int ownHerbs=options.runType.travelOnly?0:plan.steps.stream().filter(step->step.herbCrop==null).mapToInt(step->step.patch.herbs).sum();
            if(ownHerbs>0)
            {
                packing.add(wrapped("Herb seeds · ×"+ownHerbs,Color.WHITE));packing.add(wrapped("Bring your own",GOLD));
                packing.add(Box.createVerticalStrut(3));
            }
            RuneCover cover=RuneCover.of(plan.packing,stock);
            for(Map.Entry<Need,Integer> entry:plan.packing.entrySet())
            {
                Need need=entry.getKey();int combos=cover.combinationRunes(need);
                int required=entry.getValue(),bag=stock.packedCount(need)+combos,bank=need.count(stock.bank);
                int pouchAmount=stock.pouchCount(need), bankPouchAmount=stock.bankPouchCount(need)+cover.bankPouchCombinationRunes(need);
                int fromBankPouch=Math.min(Math.max(0,required-bag),bankPouchAmount);
                String count=need.unit==Unit.CHARGES?required+" charges":need==BUCKET?required+" doses":
                    need.unit==Unit.VERIFY?"confirm usable": "×"+required;
                String availability;
                Color color;
                if(need.unit==Unit.VERIFY)
                {
                    availability=bag>0?"Present — verify uses":bank>0?"Banked — verify uses":"Confirm and pack";
                    color=GOLD;
                }
                else if(cover.staffCovers(need)) { availability="Covered — wield "+cover.staff;color=GREEN; }
                else if(bag>=required&&combos>0) { availability="Packed · combination runes included";color=GREEN; }
                else if(bag>=required) { availability=pouchAmount>0?"Packed · pouch included":"Packed";color=GREEN; }
                else if(SeedStock.isCropSeed(need))
                {
                    SeedStock.Withdrawal w=SeedStock.withdrawal(stock,need,required);
                    java.util.List<String> sources=new java.util.ArrayList<>();
                    if(w.bank>0)sources.add("Bank: "+w.bank);
                    if(w.vault>0)sources.add("Seed vault: "+w.vault);
                    if(w.missing>0)sources.add("Unaccounted: "+w.missing);
                    availability="Withdraw "+String.join(" · ",sources);
                    color=GOLD;
                }
                else if(fromBankPouch>0)
                {
                    int loose=Math.max(0,required-bag-fromBankPouch);
                    availability="Withdraw "+stock.bankPouch.kind.label.toLowerCase(java.util.Locale.ROOT)
                        +(loose>0?" + "+loose+" loose"+(bank<loose?" (bank short)":""):"");
                    color=GOLD;
                }
                else if(bag+bank>=required) { availability="Withdraw "+(required-bag)+(need.unit==Unit.CHARGES?" charge(s)":"");color=GOLD; }
                else { availability="Need "+(required-bag)+(stock.bankSeen?" · bank short":" · bank unknown");color=GOLD; }
                packing.add(wrapped(need.label+" · "+count,Color.WHITE));packing.add(wrapped(availability,color));
                if(pouchAmount>0)packing.add(wrapped("Pouch: "+pouchAmount+" · loose: "+need.count(stock.bag),MUTED));
                packing.add(Box.createVerticalStrut(3));
            }
            if(!options.runType.travelOnly&&options.compostStored && options.compost!=Compost.NONE && options.compost!=Compost.BOTTOMLESS)
                packing.add(wrapped("Leprechaun stock: confirm "+(plan.herbs+plan.allotments)+" doses of "+options.compost.label.toLowerCase(java.util.Locale.ROOT)+". Withdraw as you go.",GOLD));
            if(!options.runType.travelOnly&&plan.herbs+plan.allotments>=15&&options.compost!=Compost.BOTTOMLESS&&!options.compostStored&&options.compost!=Compost.NONE)
                packing.add(wrapped("These are full-run totals, not a 28-slot packing guarantee. Consider a bottomless bucket or stocked leprechaun.",GOLD));
            packing.add(wrapped("Rune pouch contents are counted. One carried elemental staff and combination runes are counted too."+(options.runType.travelOnly?"":" Note harvests at tool leprechauns. Food/stamina optional."),MUTED));
            if(!frozen){list.add(packing);list.add(Box.createVerticalStrut(8));}
            list.add(heading("Route"));
            int i=1;
            for(RunPlanner.Step step:plan.steps)
            {
                JPanel card=card();
                JCheckBox done=check(i+". "+step.patch.site.label);done.setSelected(guide!=null&&guide.isStopDone(step.patch.site));done.setEnabled(frozen);
                done.addActionListener(e->{if(guide!=null){guide.setStopDone(step.patch.site,done.isSelected());renderPlan();}});
                card.add(done);
                card.add(wrapped(step.patch.herbs+" herb · "+step.patch.allotments+" allotment",MUTED));
                card.add(wrapped(step.leg.title+" (~"+step.leg.seconds+"s)",GREEN));
                card.add(wrapped(step.leg.directions,Color.WHITE));
                String tasks=(step.patch.herbs>0?(options.runType.travelOnly?"Herb patch — use your own supplies.":"Herb: harvest/clear, plant "+(step.herbCrop==null?"your herb seed":step.herbCrop.label)+", compost."):"")
                    +(step.patch.allotments>0?(step.patch.herbs>0?"\n":"")+"Allotments: plant "+options.allotment.label+" (3 seeds per patch), compost.":"");
                card.add(wrapped(tasks.isEmpty()?"Travel connection only — no crop allocated at this stop.":tasks,MUTED));
                list.add(card);list.add(Box.createVerticalStrut(4));i++;
            }
            if(frozen){list.add(Box.createVerticalStrut(8));list.add(packing);}
        }
        JPanel missing=card();missing.add(heading("Locked / not routed"));
        Map<Site,RunPlanner.Step> included=new EnumMap<>(Site.class);
        for(RunPlanner.Step step:plan.steps)included.put(step.patch.site,step);
        int problems=0;
        for(RunPlanner.Candidate c:plan.candidates)
        {
            StringBuilder text=new StringBuilder();
            if(c.herbLock!=null)text.append("Herb: ").append(c.herbLock).append(". ");
            if(c.allotmentLock!=null)text.append("Allotment: ").append(c.allotmentLock).append(". ");
            RunPlanner.Step routed=included.get(c.site);
            if(c.count()>0&&routed==null)
                text.append(autoSelect&&c.herbs>0&&herbStock<herbUnlocked?
                    "Not routed: available herb seed stock and travel options limit coverage.":"Unlocked; no feasible enabled travel route.");
            else if(routed!=null&&c.herbs>routed.patch.herbs)
                text.append("Herb: no additional seed allocated.");
            if(text.length()>0){missing.add(wrapped(c.site.label,Color.WHITE));missing.add(wrapped(text.toString(),GOLD));missing.add(Box.createVerticalStrut(4));problems++;}
        }
        if(problems==0)missing.add(wrapped("All selected, unlocked patches are routed.",GREEN));
        missing.add(wrapped("This is an unlock and route planner, not a growth timer. Check whether crops are ready before leaving.",MUTED));
        list.add(missing);
        updateEnabled();finishRender();
    }

    private void updateTravelStatus()
    {
        if(!snapshot.loggedIn) { for(JLabel label:travelStatus.values())setWrapped(label,"Waiting for character");return; }
        Map<Family,Integer> counts=new EnumMap<>(Family.class);
        for(java.util.List<TravelCatalog.Leg> legs:TravelCatalog.available(snapshot,options).values())
            for(TravelCatalog.Leg leg:legs)if(leg.family!=null)counts.merge(leg.family,1,Integer::sum);
        for(Map.Entry<Family,JLabel> entry:travelStatus.entrySet())
        {
            Family f=entry.getKey();int count=counts.getOrDefault(f,0);
            setWrapped(entry.getValue(),options.access(f)==Access.OFF?"Excluded":count>0?count+" supported travel option(s)":"Not available / not confirmed");
            entry.getValue().setForeground(count>0?GREEN:MUTED);
        }
    }
    private void setProgress()
    {
        GuideProgress.View view=guide==null?null:guide.view();
        setWrapped(progress,frozen&&view!=null?"Run locked · "+view.doneStops+"/"+view.stopCount+" stops done": "Fastest modeled route · "+(plan.herbs+plan.allotments)+" of "+plan.candidates.stream().mapToInt(c->c.count()).sum()+" unlocked patches");
    }
    void advanceGuide(boolean back)
    {
        if(!frozen||guide==null)return;
        if(back)guide.back();else guide.next();
        renderPlan();
    }
    private void updateGuide()
    {
        GuideProgress.View view=frozen&&guide!=null&&snapshot.loggedIn?guide.view():null;
        guideView=onScreenGuide.isSelected()&&view!=null?view.withGlobal(globalTrail.isSelected()):null;
        runActive=view!=null&&!view.complete();
        guideCard.setVisible(view!=null);
        nextTask.setEnabled(view!=null&&!view.complete());backTask.setEnabled(view!=null&&guide.canBack());
        if(view==null)return;
        if(view.complete()){setWrapped(currentTask,"Run complete — all "+view.stopCount+" stops done.");return;}
        GuideProgress.Task task=view.task;
        setWrapped(currentTask,"Stop "+(task.stop+1)+"/"+view.stopCount+" · "+task.site.label+"\n"+task.name()+"\n"+task.instructions()+"\nTravel: "+task.travel);
    }
    private void updateEnabled()
    {
        boolean active=snapshot.loggedIn&&!frozen&&snapshot.members;
        boolean cropPlanning=!options.runType.travelOnly;
        cropSettings.setVisible(cropPlanning);travelOnlyNote.setVisible(!cropPlanning);
        runType.setEnabled(active); herb.setEnabled(active&&cropPlanning&&options.runType.herbs&&snapshot.farming>=9);
        allotment.setEnabled(active&&options.runType.allotments&&allotment.getItemCount()>0);
        compost.setEnabled(active&&cropPlanning);start.setEnabled(active);toolsStored.setEnabled(active&&cropPlanning);water.setEnabled(active&&cropPlanning);compostStored.setEnabled(active&&cropPlanning&&options.compost!=Compost.BOTTOMLESS&&options.compost!=Compost.NONE);
        weiss.setEnabled(active);visited.setEnabled(active);fairyUnlocked.setEnabled(active);
        for(JComboBox<Access> box:travelAccess.values())box.setEnabled(active);
        startRun.setEnabled(frozen||plan!=null&&!plan.steps.isEmpty());startRun.setText(frozen?"End / replan":"Start run");
        refreshButton.setEnabled(snapshot.loggedIn&&!frozen);
    }
    private void finishRender(){list.revalidate();list.repaint();revalidate();repaint();}
    private static String duration(int seconds){return seconds/60==0?seconds+"s":seconds/60+"m "+seconds%60+"s";}
    private static JPanel column()
    {
        JPanel p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);return p;
    }
    private static JPanel card()
    {
        JPanel p=column();p.setOpaque(true);p.setBackground(CARD);p.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));return p;
    }
    private static JLabel heading(String text)
    {JLabel j=label(text);j.setFont(j.getFont().deriveFont(Font.BOLD,13f));j.setForeground(GREEN);return j;}
    private static JLabel label(String text)
    {JLabel j=new JLabel(text);j.setForeground(Color.WHITE);j.setAlignmentX(Component.LEFT_ALIGNMENT);return j;}
    private static JLabel wrapped(String text,Color color)
    {JLabel j=label("");j.setForeground(color);setWrapped(j,text);return j;}
    private static void setWrapped(JLabel j,String text)
    {
        String safe=text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>");
        j.setText("<html><body style='width:152px'>"+safe+"</body></html>");
    }
    private static JCheckBox check(String text)
    {JCheckBox b=new JCheckBox("<html><body style='width:132px'>"+text+"</body></html>");b.setOpaque(false);b.setForeground(Color.WHITE);b.setAlignmentX(Component.LEFT_ALIGNMENT);return b;}
    private static <T> JComboBox<T> combo(JComboBox<T> box)
    {box.setAlignmentX(Component.LEFT_ALIGNMENT);box.setMinimumSize(new Dimension(120,25));box.setPreferredSize(new Dimension(175,25));box.setMaximumSize(new Dimension(Integer.MAX_VALUE,25));return box;}
}
