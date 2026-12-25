package com.farmingrunguide;

import java.util.Collections;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Predicate;
import net.runelite.api.widgets.Widget;

/** Tracks only widgets this plugin hid. Never changes item IDs, click masks, slots, or positions. */
final class VaultVisibility
{
    private final Set<Widget> hidden=Collections.newSetFromMap(new IdentityHashMap<>());

    void apply(Set<Widget> toHide,Predicate<Widget> stillAttached)
    {
        // Restore widgets that no longer need hiding, but never write into a detached/replaced widget.
        for(Widget w: new ArrayList<>(hidden))
        {
            if(!stillAttached.test(w))hidden.remove(w);
            else if(!toHide.contains(w))
            {
                if(w.isSelfHidden())w.setHidden(false);
                hidden.remove(w);
            }
        }
        for(Widget w:toHide)
        {
            if(!stillAttached.test(w))continue;
            if(hidden.contains(w))
            {
                if(!w.isSelfHidden())w.setHidden(true);
            }
            else if(!w.isSelfHidden())
            {
                w.setHidden(true);
                hidden.add(w);
            }
        }
    }

    void restore(Predicate<Widget> stillAttached){apply(Set.of(),stillAttached);}
    void discard(){hidden.clear();}
}
