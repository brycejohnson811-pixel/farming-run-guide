package com.farmingrunguide;

import java.awt.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.ToIntFunction;

/** Bounded shortest path within a loaded scene. No client input or movement commands. */
final class GuidePath
{
    interface Move { boolean allowed(int x,int y,int dx,int dy); }
    interface Goal { boolean reached(int x,int y); }
    private static final int[][] DIRECTIONS={{0,1},{1,0},{0,-1},{-1,0},{1,1},{1,-1},{-1,-1},{-1,1}};

    private GuidePath(){}

    static List<Point> find(int width,int height,int sx,int sy,Move move,Goal goal)
    {
        return search(width,height,sx,sy,move,goal,null);
    }

    /** Best reachable local endpoint towards a distant anchor; not a claim of a global route. */
    static List<Point> toward(int width,int height,int sx,int sy,Move move,Goal goal,ToIntFunction<Point> distance)
    {
        return search(width,height,sx,sy,move,goal,distance);
    }

    private static List<Point> search(int width,int height,int sx,int sy,Move move,Goal goal,ToIntFunction<Point> distance)
    {
        if(width<=0||height<=0||sx<0||sy<0||sx>=width||sy>=height)return List.of();
        int[][] from=new int[width][height];
        for(int[] row:from)java.util.Arrays.fill(row,-1);
        ArrayDeque<Point> queue=new ArrayDeque<>();
        Point best=new Point(sx,sy);int bestDistance=distance==null?Integer.MAX_VALUE:distance.applyAsInt(best);
        queue.add(best);from[sx][sy]=8;
        while(!queue.isEmpty())
        {
            Point p=queue.removeFirst();
            if(goal.reached(p.x,p.y))return reconstruct(from,sx,sy,p);
            if(distance!=null)
            {
                int d=distance.applyAsInt(p);
                if(d<bestDistance){bestDistance=d;best=p;}
            }
            for(int i=0;i<DIRECTIONS.length;i++)
            {
                int dx=DIRECTIONS[i][0],dy=DIRECTIONS[i][1],nx=p.x+dx,ny=p.y+dy;
                if(nx<0||ny<0||nx>=width||ny>=height||from[nx][ny]!=-1||!move.allowed(p.x,p.y,dx,dy))continue;
                from[nx][ny]=i;queue.addLast(new Point(nx,ny));
            }
        }
        return distance==null?List.of():reconstruct(from,sx,sy,best);
    }

    private static List<Point> reconstruct(int[][] from,int sx,int sy,Point end)
    {
        List<Point> route=new ArrayList<>();
        int x=end.x,y=end.y;
        while(x!=sx||y!=sy)
        {
            route.add(new Point(x,y));int[] delta=DIRECTIONS[from[x][y]];
            x-=delta[0];y-=delta[1];
        }
        Collections.reverse(route);
        return List.copyOf(route);
    }
}
