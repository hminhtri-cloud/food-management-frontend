package vn.foodmanagement.app;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

public final class ScreenModel extends RequestModel {
  public String calendarDay;
    public String query="",status,mode="recommendations";
    public Long categoryId;
    public Boolean canCook;
    public int servings=1,page=0,requestedPage=1,total,totalPages;
    public long handledVersion=-1,observedRevision=-1;
    public boolean initialized;
    public boolean customPeriod;
    public boolean useDefaultRegion=false;
    public String mutationMessage;
    public boolean logoutOnSuccess;
    public boolean closeOnSuccess;
    public String sort="expiry";
    public String dishType;
    public String cuisine="VIETNAMESE";
    public String ingredientGroup="ALL";
    public String checkoutBody;
    public final java.util.Map<Long,String> removalKeys=new java.util.HashMap<>();
    public long mutationHandled=-1,detailHandled=-1;
    public final TreeSet<Long> regionIds=new TreeSet<>();
    public String from=LocalDate.now().with(DayOfWeek.MONDAY).toString();
    public String to=LocalDate.now().with(DayOfWeek.SUNDAY).toString();
    public final List<Object> items=new ArrayList<>();
    public String regions() { if(!"VIETNAMESE".equals(cuisine))return "all";if(regionIds.isEmpty())return useDefaultRegion?null:"all"; StringBuilder result=new StringBuilder();for(long id:regionIds){if(result.length()>0)result.append(',');result.append(id);}return result.toString(); }
}
