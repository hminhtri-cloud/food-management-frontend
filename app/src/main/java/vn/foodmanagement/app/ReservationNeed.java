package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class ReservationNeed { public long recipeId,ingredientId; public String recipeName,meal,name,unit,status,measureText; public Double requiredQuantity,missingQuantity;public double reservedQuantity,expiredQuantity; }
