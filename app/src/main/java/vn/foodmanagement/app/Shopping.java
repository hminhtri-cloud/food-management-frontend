package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Shopping {
    public long id, ingredientId;
    public String name, unit, movedAt;
    public Long recipeId, fridgeItemId;
    public double quantity;
    public boolean purchased;
}
