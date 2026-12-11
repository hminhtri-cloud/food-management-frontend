package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Missing {
    public long ingredientId;
    public String name, unit, reason,measureText;
    public Double requiredQuantity, availableQuantity, missingQuantity;
}
