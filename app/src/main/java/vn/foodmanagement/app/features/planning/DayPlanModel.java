package vn.foodmanagement.app.features.planning;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import vn.foodmanagement.app.core.model.Models.*;
import vn.foodmanagement.app.core.state.RequestModel;

public final class DayPlanModel extends RequestModel {
    public String day,revision,meal="LUNCH",dishType,query="";
    public String cuisine="VIETNAMESE";
    public boolean initialized,loaded,dirty;
    public int page=1,pages=1;
    public long catalogHandled=-1,saveHandled=-1;
    public final List<Recipe> catalog=new ArrayList<>();
    public final List<ReservationNeed> needs=new ArrayList<>();
    public final LinkedHashMap<String,Plan> selected=new LinkedHashMap<>();
    public static String key(Plan plan){return plan.meal+":"+(plan.recipeId==null?"deleted:"+plan.id:plan.recipeId);}
    public static String key(String meal,long recipeId){return meal+":"+recipeId;}
}
