package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Ingredient {
    public long householdId;
    public long id;
    public String name, unit,measureText;
    public Double quantity;
    @SerializedName(value="ingredientId", alternate={"ingredient_id"}) public Long ingredientId;
    @SerializedName(value="categoryId", alternate={"category_id"}) public Long categoryId;
    @SerializedName(value="categoryName", alternate={"category_name"}) public String categoryName;
    @SerializedName(value="defaultUnit", alternate={"default_unit"}) public String defaultUnit;
    @SerializedName("expires_at") public String expiresAt;
    @SerializedName("expiry_status") public String expiryStatus;
    public Boolean available, quantitySufficient, expiringSoon, avoided;
    public Double availableQuantity;
    public double reservedQuantity,freeQuantity;
    public String reservationStatus;
    public long ingredientKey() { return ingredientId == null ? id : ingredientId; }
}
