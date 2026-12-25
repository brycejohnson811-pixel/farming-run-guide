package com.farmingrunguide;

import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;

public class VaultVisibilityTest
{
    private static final class Fake
    {
        final AtomicBoolean hidden;
        final AtomicInteger changes=new AtomicInteger();
        final Widget widget;

        Fake(boolean startsHidden)
        {
            hidden=new AtomicBoolean(startsHidden);
            widget=(Widget)Proxy.newProxyInstance(Widget.class.getClassLoader(),new Class<?>[]{Widget.class},(self,m,args)->{
                switch(m.getName())
                {
                    case "isSelfHidden":return hidden.get();
                    case "setHidden":hidden.set((Boolean)args[0]);changes.incrementAndGet();return self;
                    case "equals":return self==args[0];
                    case "hashCode":return System.identityHashCode(self);
                    case "toString":return "test widget";
                    default:throw new AssertionError("Unexpected widget mutation/access: "+m.getName());
                }
            });
        }
    }

    @Test public void hidesOnlyRequestedVisibleWidgetsAndRestoresThem()
    {
        Fake other=new Fake(false),keep=new Fake(false),nativeHidden=new Fake(true);
        VaultVisibility state=new VaultVisibility();
        state.apply(Set.of(other.widget,nativeHidden.widget),w->true);
        assertTrue(other.hidden.get());assertFalse(keep.hidden.get());assertTrue(nativeHidden.hidden.get());
        state.restore(w->true);
        assertFalse(other.hidden.get());assertFalse(keep.hidden.get());assertTrue(nativeHidden.hidden.get());
        assertEquals(2,other.changes.get());assertEquals(0,nativeHidden.changes.get());assertEquals(0,keep.changes.get());
    }

    @Test public void changingFilterRestoresOldAndHidesNew()
    {
        Fake a=new Fake(false),b=new Fake(false);
        VaultVisibility state=new VaultVisibility();
        state.apply(Set.of(a.widget),w->true);
        state.apply(Set.of(b.widget),w->true);
        assertFalse(a.hidden.get());assertTrue(b.hidden.get());
        state.restore(w->true);
        assertFalse(b.hidden.get());
    }

    @Test public void detachedWidgetIsNeverRestoredOrMutated()
    {
        Fake old=new Fake(false),replacement=new Fake(false);
        VaultVisibility state=new VaultVisibility();
        state.apply(Set.of(old.widget),w->true);
        state.apply(Set.of(replacement.widget),w->w==replacement.widget);
        assertEquals(1,old.changes.get());
        assertTrue(replacement.hidden.get());
        state.restore(w->w==replacement.widget);
        assertFalse(replacement.hidden.get());
        assertEquals(1,old.changes.get());
    }

    @Test public void rebuildRestoresBeforeNativeLayoutThenFiltersFreshChildren()
    {
        Fake old=new Fake(false),fresh=new Fake(false);
        VaultVisibility state=new VaultVisibility();
        state.apply(Set.of(old.widget),w->true);
        state.restore(w->true); // before native build
        assertFalse(old.hidden.get());
        state.apply(Set.of(fresh.widget),w->w==fresh.widget); // after native build
        assertTrue(fresh.hidden.get());
        state.restore(w->w==fresh.widget);
        assertFalse(fresh.hidden.get());
        assertEquals(2,old.changes.get());
    }
}
