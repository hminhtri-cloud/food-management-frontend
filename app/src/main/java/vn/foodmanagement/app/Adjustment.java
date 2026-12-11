package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Adjustment {
    public long id;
    @SerializedName("fridge_item_id") public long fridgeItemId;
    @SerializedName("ingredient_name") public String ingredientName;
    @SerializedName("category_name") public String categoryName;
    @SerializedName("created_at") public String createdAt;
    public String unit, reason, note;
    public double quantity;
}
