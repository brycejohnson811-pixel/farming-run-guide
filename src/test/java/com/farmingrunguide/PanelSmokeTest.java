package com.farmingrunguide;
import java.awt.Component;
import java.awt.Container;
import java.util.EnumSet;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.farmingrunguide.FarmData.*;

public class PanelSmokeTest
{
    @Test public void panelBuildsRouteAndLocksWithoutAClient()
        throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            Snapshot s=new Snapshot(55,60,45,40,Book.STANDARD,
                EnumSet.of(Quest.PLAGUE_CITY,Quest.PRIEST_IN_PERIL,Quest.GHOSTS_AHOY),true,
                false,false,false,true,true,Map.of("ectophial",1,"skills necklace(3)",1),Map.of());
            p.acceptSnapshot(s,null);
            assertTrue(labelContains(p,"Farming 55"));
            assertTrue(labelContains(p,"Packing list"));
            assertFalse(p.bankPacking().isEmpty());
            Map<Need,Integer> packing=p.bankPacking();
            JButton start=findButton(p,"Start run");
            assertNotNull(start);assertTrue(start.isEnabled());start.doClick();
            assertTrue(labelContains(p,"Run locked"));
            assertNotNull(p.guideView());
            GuideProgress.Task first=p.guideView().task;
            assertNotNull(first);
            assertTrue(labelContains(p,"Current step"));
            JButton next=findButton(p,"Done / next");assertNotNull(next);next.doClick();
            assertEquals(1,p.guideView().doneTasks);
            findButton(p,"Previous").doClick();
            assertEquals(first,p.guideView().task);
            assertEquals(0,p.guideView().doneTasks);
            assertEquals(packing,p.bankPacking());
            JButton end=findButton(p,"End / replan");assertNotNull(end);end.doClick();
            assertTrue(labelContains(p,"Packing list"));
            assertNull(p.guideView());
            p.acceptSnapshot(Snapshot.offline(),null);
            assertTrue(labelContains(p,"Waiting for character"));
            assertTrue(p.bankPacking().isEmpty());
        });
    }
    @Test public void travelOnlyModeHidesCropInputsAndRetainsGuideWithoutSeeds() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel panel=new FarmingRunGuidePanel(null,()->{});
            Snapshot state=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),
                true,true,true,true,true,true,Map.of(),Map.of());
            panel.acceptSnapshot(state,null);
            javax.swing.JComboBox<?> modes=findRunTypeBox(panel);
            assertNotNull(modes);modes.setSelectedItem(RunType.HERB_TRAVEL);
            assertTrue(labelContains(panel,"Travel supplies"));
            assertFalse(labelContains(panel,"Auto herb selection"));
            assertFalse(panel.bankPacking().isEmpty());
            assertFalse(panel.bankPacking().keySet().stream().anyMatch(SeedStock::isCropSeed));
            assertFalse(findCropBox(panel).isEnabled());
            findButton(panel,"Start run").doClick();
            assertNotNull(panel.guideView());assertTrue(panel.guideView().task.selfManaged());
            assertTrue(labelContains(panel,"Farm this patch using your own supplies"));
            findButton(panel,"End / replan").doClick();
            modes.setSelectedItem(RunType.HERBS);
            assertTrue(labelContains(panel,"Auto herb selection"));
            assertTrue(findCropBox(panel).isEnabled());
        });
    }

    private static javax.swing.JComboBox<?> findRunTypeBox(Container root)
    {
        for(Component c:root.getComponents())
        {
            if(c instanceof javax.swing.JComboBox)
            {
                javax.swing.JComboBox<?> box=(javax.swing.JComboBox<?>)c;
                if(box.getItemCount()>0&&box.getItemAt(0) instanceof RunType)return box;
            }
            if(c instanceof Container)
            {
                javax.swing.JComboBox<?> found=findRunTypeBox((Container)c);
                if(found!=null)return found;
            }
        }
        return null;
    }

    @Test public void packingListShowsRunesAlreadyInPouch() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel panel=new FarmingRunGuidePanel(null,()->{});
            RunePouchContents pouch=RunePouchContents.decode(RunePouchContents.Kind.DIVINE,
                new int[]{1,2,3,4},new int[]{100,100,100,100},
                id->new String[]{"","Air rune","Water rune","Law rune","Astral rune"}[id]);
            Snapshot state=new Snapshot(32,37,1,1,Book.STANDARD,EnumSet.noneOf(Quest.class),true,
                false,false,false,false,true,Map.of(),Map.of(),pouch);
            panel.acceptSnapshot(state,null);
            assertTrue(labelContains(panel,"Divine rune pouch (4 slots) detected"));
            assertTrue(labelContains(panel,"Packed · pouch included"));
            assertTrue(labelContains(panel,"Pouch: 100 · loose: 0"));
        });
    }

    @Test public void autoHerbShowsMixedSeedsAndVaultSourceAndManualChoice() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            Snapshot s=new Snapshot(99,99,99,99,Book.STANDARD,EnumSet.allOf(Quest.class),
                true,true,true,true,true,true,Map.of("torstol seed",1),Map.of("torstol seed",1),
                RunePouchContents.EMPTY,RunePouchContents.EMPTY,Map.of("dwarf weed seed",5),true);
            p.acceptSnapshot(s,null);
            assertTrue(labelContains(p,"Auto herb selection"));
            assertTrue(labelContains(p,"Seed vault scanned"));
            assertTrue(labelContains(p,"Seed vault:"));
            assertTrue(p.bankPacking().containsKey(item("Torstol seed")));
            assertTrue(p.bankPacking().containsKey(item("Dwarf weed seed")));
            javax.swing.JComboBox<?> herbBox=findCropBox(p);
            assertNotNull(herbBox);
            herbBox.setSelectedItem(Crop.RANARR);
            assertFalse(labelContains(p,"Auto herb selection"));
            assertTrue(p.bankPacking().containsKey(item("Ranarr seed")));
            assertFalse(p.bankPacking().containsKey(item("Dwarf weed seed")));
        });
    }

    @Test public void bankViewShrinksDuringRunAndStaffIsShown() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            p.acceptSnapshot(new Snapshot(32,37,1,1,Book.STANDARD,EnumSet.noneOf(Quest.class),true,
                false,false,false,true,true,Map.of("staff of air",1),Map.of("ranarr seed",20)),null);
            assertTrue(labelContains(p,"Covered — wield staff of air"));
            Map<Need,Integer> before=p.bankPacking();
            int seeds=before.get(item("Ranarr seed"));
            findButton(p,"Start run").doClick();
            assertEquals(before,p.bankPacking());
            findButton(p,"Done / next").doClick();
            assertEquals(seeds-1,(int)p.bankPacking().getOrDefault(item("Ranarr seed"),0));
            findButton(p,"Previous").doClick();
            assertEquals(before,p.bankPacking());
            findButton(p,"End / replan").doClick();
            assertEquals(before,p.bankPacking());
        });
    }

    @Test public void bankButtonShowsOnlyWhilePlanningOrDuringARun() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            p.acceptSnapshot(new Snapshot(32,37,1,1,Book.STANDARD,EnumSet.noneOf(Quest.class),true,
                false,false,false,true,true,Map.of("staff of air",1),Map.of("ranarr seed",20)),null);
            assertFalse(p.bankPacking().isEmpty());assertFalse(p.wantsStorageButtons());
            p.onActivate();assertTrue(p.wantsStorageButtons());
            p.onDeactivate();assertFalse(p.wantsStorageButtons());
            findButton(p,"Start run").doClick();assertTrue(p.wantsStorageButtons());
            for(int i=0;i<100&&findButton(p,"Done / next").isEnabled();i++)findButton(p,"Done / next").doClick();
            assertTrue(labelContains(p,"Run complete"));assertFalse(p.wantsStorageButtons());
            findButton(p,"Previous").doClick();assertTrue(p.wantsStorageButtons());
            findButton(p,"End / replan").doClick();assertFalse(p.wantsStorageButtons());
        });
    }

    @Test public void startsAndFinishesARunWithNothingScanned() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            p.acceptSnapshot(new Snapshot(70,70,50,50,Book.STANDARD,EnumSet.allOf(Quest.class),true,
                false,false,false,false,true,Map.of("seed box",1,"ectophial",1,"skills necklace(4)",1),Map.of()),null);
            findRunTypeBox(p).setSelectedItem(RunType.HERBS);
            assertTrue(labelContains(p,"Your own herb seeds"));assertTrue(labelContains(p,"Bring your own"));
            assertFalse(labelContains(p,"No eligible"));
            JButton start=findButton(p,"Start run");assertTrue(start.isEnabled());start.doClick();
            GuideProgress.Task task=p.guideView().task;
            assertFalse(task.selfManaged());assertEquals("Plant your herb seed",task.planting());
            assertEquals("Apply ultracompost",task.care());
            for(int i=0;i<100&&findButton(p,"Done / next").isEnabled();i++)findButton(p,"Done / next").doClick();
            assertTrue(labelContains(p,"Run complete"));
        });
    }

    @Test public void recommendsShortestPathUntilItIsDetected() throws Exception
    {
        SwingUtilities.invokeAndWait(()->{
            FarmingRunGuidePanel p=new FarmingRunGuidePanel(null,()->{});
            assertTrue(labelContains(p,"Works best with the Shortest Path plugin"));
            p.setShortestPath(true);
            assertTrue(labelContains(p,"Shortest Path detected"));
            assertFalse(labelContains(p,"Works best with"));
            p.setShortestPath(false);
            assertTrue(labelContains(p,"Works best with the Shortest Path plugin"));
        });
    }

    private static javax.swing.JComboBox<?> findCropBox(Container root)
    {
        for(Component c:root.getComponents())
        {
            if(c instanceof javax.swing.JComboBox)
            {
                javax.swing.JComboBox<?> box=(javax.swing.JComboBox<?>)c;
                if(box.getItemCount()>0&&"Auto (highest level)".equals(box.getItemAt(0)))return box;
            }
            if(c instanceof Container)
            {
                javax.swing.JComboBox<?> box=findCropBox((Container)c);
                if(box!=null)return box;
            }
        }
        return null;
    }

    private static JButton findButton(Container root,String text)
    {
        for(Component c:root.getComponents())
        {
            if(c instanceof JButton&&text.equals(((JButton)c).getText()))return (JButton)c;
            if(c instanceof Container){JButton b=findButton((Container)c,text);if(b!=null)return b;}
        }
        return null;
    }
    private static boolean labelContains(Container root,String text)
    {
        for(Component c:root.getComponents())
        {
            if(c instanceof JLabel&&((JLabel)c).getText()!=null&&((JLabel)c).getText().contains(text))return true;
            if(c instanceof Container&&labelContains((Container)c,text))return true;
        }
        return false;
    }
}
