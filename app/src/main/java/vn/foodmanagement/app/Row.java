package vn.foodmanagement.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Row {
    public final String key,title,subtitle;
    public String badge,image;
    public boolean danger;
    public boolean warning;
    public boolean compact;
    public int progress=-1;
    public Runnable tap;
    public Boolean checked;
    public Runnable toggle;
    public Row check(boolean value,Runnable action){checked=value;toggle=action;return this;}
    public final List<Action> actions=new ArrayList<>();
    public static class Action { final String title; final Runnable run; Action(String title,Runnable run) { this.title=title; this.run=run; } }
    public Row(String key,String title,String subtitle) { this.key=key; this.title=title; this.subtitle=subtitle; }
    public Row badge(String value) { badge=value; return this; }
    public Row image(String value) { image=value; return this; }
    public Row tap(Runnable action) { tap=action; return this; }
    public Row action(String title,Runnable action) { actions.add(new Action(title,action)); return this; }
    public Row danger() { danger=true; return this; }
    public Row warning(boolean value) { warning=value;return this; }
    public Row progress(int value) { progress=Math.max(0,Math.min(100,value));return this; }
    public Row compact() { compact=true;return this; }
    public boolean same(Row other) {
        if(!Objects.equals(checked,other.checked)||compact!=other.compact||!Objects.equals(title,other.title)||!Objects.equals(subtitle,other.subtitle)||!Objects.equals(badge,other.badge)||!Objects.equals(image,other.image)||danger!=other.danger||warning!=other.warning||progress!=other.progress||actions.size()!=other.actions.size()) return false;
        for(int i=0;i<actions.size();i++) if(!actions.get(i).title.equals(other.actions.get(i).title)) return false;
        return true;
    }
}
