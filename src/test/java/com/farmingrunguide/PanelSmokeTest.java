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
            assertEquals(packing,p.bankPacking());
            JButton end=findButton(p,"End / replan");assertNotNull(end);end.doClick();
            assertTrue(labelContains(p,"Packing list"));
            p.acceptSnapshot(Snapshot.offline(),null);
            assertTrue(labelContains(p,"Waiting for character"));
            assertTrue(p.bankPacking().isEmpty());
        });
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
