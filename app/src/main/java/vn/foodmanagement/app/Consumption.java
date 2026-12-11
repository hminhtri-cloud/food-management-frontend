package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Consumption {
    public long fridgeItemId;
    public Long ingredientId;
    public String ingredientName, unit;
    public double quantity;
}
