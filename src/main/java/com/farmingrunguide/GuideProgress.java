package com.farmingrunguide;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import static com.farmingrunguide.FarmData.*;

/** Progress over the frozen itinerary. Only the panel mutates this model; Views are immutable. */
final class GuideProgress
{
    enum Kind { HERB, ALLOTMENT, CONNECTION }

    static final class Task
    {
        final Site site;
        final Kind kind;
        final int stop, ordinal, count;
        final Crop crop;
        final Compost compost;
        final boolean water, travelOnly;
        final String travel, directions;
        final TravelCatalog.Leg leg;

        Task(RunPlanner.Step step, int stop, Kind kind, int ordinal, int count, Crop crop, Compost compost, boolean water)
        {this(step,stop,kind,ordinal,count,crop,compost,water,false);}
        Task(RunPlanner.Step step, int stop, Kind kind, int ordinal, int count, Crop crop, Compost compost, boolean water, boolean travelOnly)
        {
            this.travelOnly=travelOnly;
            this.site=step.patch.site; this.stop=stop; this.kind=kind;
            this.ordinal=ordinal;this.count=count;this.crop=crop;this.compost=compost;this.water=water;
            leg=step.leg;travel=leg.title;directions=leg.directions;
        }

        String name()
        {
            switch(kind)
            {
                case HERB: return "Herb patch";
                case ALLOTMENT: return "Allotment "+(ordinal+1)+"/"+count;
                default: return "Travel connection";
            }
        }

        boolean selfManaged(){return kind==Kind.HERB&&travelOnly;}

        String planting()
        {
            if(kind==Kind.HERB&&crop==null)return travelOnly?"":"Plant your herb seed";
            return crop==null?"": "Plant "+(kind==Kind.ALLOTMENT?"3 × ":"")+crop.seed;
        }

        String care()
        {
            String text=compost==Compost.NONE?"":compost==Compost.BOTTOMLESS?"Apply compost from bucket":"Apply "+compost.label.toLowerCase(java.util.Locale.ROOT);
            if(water)text+=(text.isEmpty()?"":" · ")+"Water";
            return text;
        }

        String instructions()
        {
            if(kind==Kind.CONNECTION)return directions;
            if(selfManaged())return "Farm this patch using your own supplies.";
            return "Harvest / clear if needed. "+planting()+". "+(care().isEmpty()?"":care()+".");
        }
    }

    static final class View
    {
        final Task task;
        final int stopCount, doneStops, doneTasks, totalTasks;
        final boolean useGlobal;
        View(Task task,int stopCount,int doneStops,int doneTasks,int totalTasks)
        {this(task,stopCount,doneStops,doneTasks,totalTasks,true);}
        View(Task task,int stopCount,int doneStops,int doneTasks,int totalTasks,boolean useGlobal)
        {this.useGlobal=useGlobal;this.task=task;this.stopCount=stopCount;this.doneStops=doneStops;this.doneTasks=doneTasks;this.totalTasks=totalTasks;}
        boolean complete(){return task==null;}
        View withGlobal(boolean enabled){return new View(task,stopCount,doneStops,doneTasks,totalTasks,enabled);}
    }

    private final List<Task> tasks;
    private final List<RunPlanner.Step> stops;
    private final BitSet done = new BitSet();

    GuideProgress(RunPlanner.Plan plan,Options options)
    {
        stops=plan.steps;
        List<Task> list=new ArrayList<>();
        for(int i=0;i<stops.size();i++)
        {
            RunPlanner.Step step=stops.get(i);
            if(step.patch.herbs>0)
                list.add(new Task(step,i,Kind.HERB,0,1,step.herbCrop,options.runType.travelOnly?Compost.NONE:options.compost,false,options.runType.travelOnly));
            for(int a=0;a<step.patch.allotments;a++)
                list.add(new Task(step,i,Kind.ALLOTMENT,a,step.patch.allotments,options.allotment,options.compost,options.waterAllotments));
            if(step.patch.count()==0)
                list.add(new Task(step,i,Kind.CONNECTION,0,1,null,Compost.NONE,false));
        }
        tasks=List.copyOf(list);
    }

    boolean isStopDone(Site site)
    {
        boolean seen=false;
        for(int i=0;i<tasks.size();i++)
            if(tasks.get(i).site==site){seen=true;if(!done.get(i))return false;}
        return seen;
    }

    void setStopDone(Site site,boolean finished)
    {
        for(int i=0;i<tasks.size();i++)
            if(tasks.get(i).site==site)done.set(i,finished);
    }

    void next()
    {
        int i=done.nextClearBit(0);
        if(i<tasks.size())done.set(i);
    }

    void back()
    {
        int i=Math.min(done.nextClearBit(0),tasks.size())-1;
        if(i>=0)done.clear(i);
    }

    /** Unfinished work only. A stop's travel supplies are spent once any of its tasks is done. */
    List<RunPlanner.Step> remaining()
    {
        List<RunPlanner.Step> result=new ArrayList<>();
        for(int stop=0;stop<stops.size();stop++)
        {
            int herbs=0,allotments=0;boolean started=false,open=false;
            for(int i=0;i<tasks.size();i++)
            {
                Task task=tasks.get(i);
                if(task.stop!=stop)continue;
                if(done.get(i)){started=true;continue;}
                open=true;
                if(task.kind==Kind.HERB)herbs++;
                else if(task.kind==Kind.ALLOTMENT)allotments++;
            }
            if(!open)continue;
            RunPlanner.Step step=stops.get(stop);
            TravelCatalog.Leg leg=step.leg;
            if(started)leg=new TravelCatalog.Leg(leg.site,leg.title,leg.directions,leg.seconds,leg.family,Map.of());
            result.add(new RunPlanner.Step(new RunPlanner.Candidate(step.patch,herbs,allotments),leg,step.herbCrop));
        }
        return List.copyOf(result);
    }

    boolean canBack(){return done.nextClearBit(0)>0;}

    View view()
    {
        int i=done.nextClearBit(0), completeStops=0;
        for(RunPlanner.Step step:stops)if(isStopDone(step.patch.site))completeStops++;
        return new View(i<tasks.size()?tasks.get(i):null,stops.size(),completeStops,done.cardinality(),tasks.size());
    }
}
