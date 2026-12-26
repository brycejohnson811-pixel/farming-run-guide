package com.farmingrunguide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static com.farmingrunguide.FarmData.*;
import static com.farmingrunguide.TravelCatalog.Leg;

final class RunPlanner
{
    private RunPlanner() {}
    private static final int INF=1_000_000;

    static final class Candidate
    {
        final Site site;
        final int herbs, allotments;
        final String herbLock, allotmentLock;
        Candidate(Site site,Snapshot s,Options o)
        {
            this.site=site;
            herbLock=o.runType.herbs&&site.herbs>0?site.herbLock(s,o):null;
            allotmentLock=o.runType.allotments&&site.allotments>0?site.allotmentLock(s,o):null;
            herbs=o.runType.herbs&&site.herbs>0&&herbLock==null&&(o.runType.travelOnly||o.autoHerb||o.herb!=null&&s.farming>=o.herb.level)?site.herbs:0;
            allotments=o.runType.allotments&&site.allotments>0&&allotmentLock==null&&o.allotment!=null&&s.farming>=o.allotment.level?site.allotments:0;
        }
        Candidate(Candidate original,int herbs){this(original,herbs,original.allotments);}
        Candidate(Candidate original,int herbs,int allotments)
        {
            site=original.site;this.herbs=herbs;this.allotments=allotments;
            herbLock=original.herbLock;allotmentLock=original.allotmentLock;
        }
        int count() { return herbs+allotments; }
    }
    static final class Step
    {
        final Candidate patch; final Leg leg; final Crop herbCrop;
        Step(Candidate patch,Leg leg) { this(patch,leg,null); }
        Step(Candidate patch,Leg leg,Crop herbCrop) { this.patch=patch; this.leg=leg; this.herbCrop=herbCrop; }
    }
    static final class Plan
    {
        final List<Candidate> candidates;
        final List<Step> steps;
        final Map<Need,Integer> packing;
        final int seconds,herbs,allotments;
        final boolean ready;
        Plan(List<Candidate> candidates,List<Step> steps,Map<Need,Integer> packing,int seconds,boolean ready)
        {
            this.candidates=List.copyOf(candidates); this.steps=List.copyOf(steps);
            this.packing=Collections.unmodifiableMap(new LinkedHashMap<>(packing)); this.seconds=seconds; this.ready=ready;
            herbs=steps.stream().mapToInt(step->step.patch.herbs).sum();
            allotments=steps.stream().mapToInt(step->step.patch.allotments).sum();
        }
    }

    static Plan plan(Snapshot s,Options o)
    {
        if(!s.loggedIn||!s.members) return new Plan(List.of(),List.of(),Map.of(),0,false);
        List<Candidate> all=new ArrayList<>(), eligible=new ArrayList<>();
        for(Site site:Site.values())
        {
            Candidate c=new Candidate(site,s,o); all.add(c);
            if(c.count()>0) eligible.add(c);
        }
        Map<Site,List<Leg>> options=TravelCatalog.available(s,o);
        int neckLimit=o.access(Family.SKILLS)==Access.CONFIRMED?4:Math.min(4,s.count(SKILLS));
        int herbPatches=eligible.stream().mapToInt(c->c.herbs).sum();
        boolean autoSelect=o.autoHerb&&!o.runType.travelOnly;
        List<Crop> herbSeeds=autoSelect?SeedStock.bestHerbs(s,herbPatches):List.of();
        int herbLimit=autoSelect&&!SeedStock.mayHaveUnseenHerbs(s)?herbSeeds.size():herbPatches;
        if(herbLimit==0)eligible.removeIf(c->c.allotments==0);
        List<Step> raw=solve(eligible,options,s,o.startAt,neckLimit,herbLimit);
        // Reserve seeds for herb-only stops first, then assign remaining seeds to mixed stops.
        // A zero-patch waypoint can be retained when it is a useful walking connection.
        boolean[] plant=new boolean[raw.size()];
        int available=herbLimit;
        for(int pass=0;pass<2;pass++)
            for(int i=0;i<raw.size()&&available>0;i++)
            {
                Candidate c=raw.get(i).patch;
                if(c.herbs>0&&!plant[i]&&(pass==0?c.allotments==0:true))
                {plant[i]=true;available--;}
            }
        List<Step> steps=new ArrayList<>();
        int seedIndex=0;
        for(int i=0;i<raw.size();i++)
        {
            Step step=raw.get(i);
            // A planted patch with no crop means the player brings a herb seed we have not seen.
            Crop herb=null;
            if(plant[i]&&!o.runType.travelOnly)
            {
                if(!autoSelect)herb=o.herb;
                else if(seedIndex<herbSeeds.size())herb=herbSeeds.get(seedIndex++);
            }
            steps.add(new Step(new Candidate(step.patch,plant[i]?step.patch.herbs:0),step.leg,herb));
        }
        Map<Need,Integer> packing=pack(steps,o);
        int seconds=steps.stream().mapToInt(step->step.leg.seconds).sum();
        return new Plan(all,steps,packing,seconds,true);
    }

    /** Exact subset DP within the modeled graph. Maximize patches, then minimize travel seconds.
     * Teleports may originate anywhere; selected walking links depend on previous stop.
     * Skills necklace charges and one shared grouping teleport are constrained.
     */
    static List<Step> solve(List<Candidate> sites,Map<Site,List<Leg>> options,Snapshot s,Site start,int neckLimit)
    {
        return solve(sites,options,s,start,neckLimit,Integer.MAX_VALUE);
    }

    static List<Step> solve(List<Candidate> sites,Map<Site,List<Leg>> options,Snapshot s,Site start,int neckLimit,int herbLimit)
    {
        int n=sites.size(); if(n==0) return List.of();
        int masks=1<<n, width=n*(neckLimit+1)*2;
        int[] cost=new int[masks*width], prev=new int[cost.length];
        Leg[] via=new Leg[cost.length];
        Arrays.fill(cost,INF); Arrays.fill(prev,-1);
        List<List<Leg>> teleports=new ArrayList<>();
        // Only the fastest option in each distinct resource category is relevant for DP.
        for(Candidate c:sites)
        {
            Map<Integer,Leg> best=new LinkedHashMap<>();
            for(Leg leg:options.getOrDefault(c.site,List.of()))
            {
                int k=leg.necklaceUses()*2+leg.minigameUses();
                if(!best.containsKey(k)||leg.seconds<best.get(k).seconds) best.put(k,leg);
            }
            teleports.add(new ArrayList<>(best.values()));
        }
        for(int i=0;i<n;i++)
        {
            Site site=sites.get(i).site;
            List<Leg> first=new ArrayList<>(teleports.get(i));
            if(start==site) first.add(new Leg(site,"Start here","You selected this as your starting patch.",0,null,Map.of()));
            else if(start!=null) { Leg walk=TravelCatalog.connection(start,site,s); if(walk!=null) first.add(walk); }
            for(Leg leg:first)
                if(leg.necklaceUses()<=neckLimit)
                    relax(cost,prev,via,index(1<<i,i,leg.necklaceUses(),leg.minigameUses(),n,neckLimit),leg.seconds,-1,leg);
        }
        int bestIndex=-1,bestPatches=0,bestCost=INF; boolean bestEndsGuild=false;
        for(int mask=1;mask<masks;mask++)
        {
            int herbCount=0,allotmentCount=0;
            for(int i=0;i<n;i++) if((mask&(1<<i))!=0)
            {herbCount+=sites.get(i).herbs;allotmentCount+=sites.get(i).allotments;}
            int covered=Math.min(herbCount,herbLimit)+allotmentCount;
            for(int last=0;last<n;last++)
            {
                if((mask&(1<<last))==0) continue;
                for(int neck=0;neck<=neckLimit;neck++) for(int mini=0;mini<2;mini++)
                {
                    int idx=index(mask,last,neck,mini,n,neckLimit), time=cost[idx];
                    if(time==INF) continue;
                    boolean guild=sites.get(last).site==Site.GUILD;
                    if(covered>0&&(covered>bestPatches || covered==bestPatches&&(time<bestCost||time==bestCost&&guild&&!bestEndsGuild)))
                    { bestPatches=covered;bestCost=time;bestIndex=idx;bestEndsGuild=guild; }
                    for(int next=0;next<n;next++)
                    {
                        if((mask&(1<<next))!=0) continue;
                        for(Leg leg:teleports.get(next))
                        {
                            int newNeck=neck+leg.necklaceUses(),newMini=mini+leg.minigameUses();
                            if(newNeck<=neckLimit&&newMini<=1)
                                relax(cost,prev,via,index(mask|(1<<next),next,newNeck,newMini,n,neckLimit),time+leg.seconds,idx,leg);
                        }
                        Leg walk=TravelCatalog.connection(sites.get(last).site,sites.get(next).site,s);
                        if(walk!=null)
                            relax(cost,prev,via,index(mask|(1<<next),next,neck,mini,n,neckLimit),time+walk.seconds,idx,walk);
                    }
                }
            }
        }
        List<Step> route=new ArrayList<>();
        while(bestIndex>=0)
        {
            Leg leg=via[bestIndex];
            Candidate c=sites.stream().filter(site->site.site==leg.site).findFirst().orElseThrow();
            route.add(new Step(c,leg)); bestIndex=prev[bestIndex];
        }
        Collections.reverse(route);
        return route;
    }
    private static int index(int mask,int last,int neck,int mini,int n,int limit)
    { return (((mask*n+last)*(limit+1)+neck)*2)+mini; }
    private static void relax(int[] cost,int[] prev,Leg[] via,int idx,int candidate,int previous,Leg leg)
    { if(candidate<cost[idx]) {cost[idx]=candidate;prev[idx]=previous;via[idx]=leg;} }

    static Map<Need,Integer> pack(List<Step> route,Options o)
    {
        Map<Need,Integer> list=new LinkedHashMap<>();
        if(route.isEmpty()) return list;
        // Travel-only plans deliberately omit seeds, farming tools and compost.
        if(!o.runType.travelOnly)
        {
            int herbs=route.stream().mapToInt(step->step.patch.herbs).sum(), allotments=route.stream().mapToInt(step->step.patch.allotments).sum();
            // Remaining stops can be travel-only once their patches are done.
            if(!o.toolsStored&&herbs+allotments>0)
            {
                list.put(reusable("Spade"),1); list.put(reusable("Rake"),1); list.put(reusable("Seed dibber"),1);
            }
            for(Step step:route)
            {
                if(step.patch.herbs==0)continue;
                Crop crop=step.herbCrop==null&&!o.autoHerb?o.herb:step.herbCrop;
                if(crop!=null)list.merge(item(crop.seed),step.patch.herbs,Integer::sum);
            }
            if(allotments>0)
            {
                list.put(item(o.allotment.seed),allotments*3);
                if(o.waterAllotments) list.put(WATER_CAN,1);
            }
            int total=herbs+allotments;
            if(total>0&&(!o.compostStored || o.compost==Compost.BOTTOMLESS)) switch(o.compost)
            {
                case ULTRA:list.put(item("Ultracompost"),total);break;
                case SUPER:list.put(item("Supercompost"),total);break;
                case BASIC:list.put(item("Compost"),total);break;
                case BOTTOMLESS:list.put(BUCKET,total);break;
                default:break;
            }
        }
        for(Step step:route)
        {
            List<Map.Entry<Need,Integer>> sorted=new ArrayList<>(step.leg.supplies.entrySet());
            sorted.sort(Comparator.comparing(e->e.getKey().label));
            for(Map.Entry<Need,Integer> need:sorted)
                list.merge(need.getKey(),need.getValue(),need.getKey().unit==Unit.REUSABLE?Math::max:Integer::sum);
        }
        // The same cloak covers both its farm and monastery teleports.
        if(list.containsKey(ARDY))list.remove(ARDY_CLOAK);
        return list;
    }
}
