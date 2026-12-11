package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Cooking {
    public long id;
    public Long recipeId;
    public String recipeName, note, createdAt;
    public int servings;
    public List<Consumption> consumptions;
}
