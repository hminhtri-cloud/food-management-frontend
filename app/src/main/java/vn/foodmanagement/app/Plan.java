package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Plan {
    public long id;
    public Long recipeId;
    public String recipeName, plannedDate, meal, note,dishType;
    public Long cookingSessionId;
    public int servings;
}
