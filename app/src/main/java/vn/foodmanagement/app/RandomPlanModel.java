package vn.foodmanagement.app;
import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.util.UUID;
public final class RandomPlanModel extends RequestModel {
    public String start=LocalDate.now().toString(),days="7",mode="ANY";
    public final java.util.Set<String> meals=new java.util.LinkedHashSet<>(java.util.Arrays.asList("LUNCH","DINNER"));
    public boolean dessert=true;
    public JsonObject preview,confirmBody;
    public String key=UUID.randomUUID().toString();
    public long generated=-1,confirmed=-1;
}
