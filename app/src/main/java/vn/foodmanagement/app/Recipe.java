package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Recipe {
    public long id;
    public String name, slug, imageUrl, sourceUrl, regionName, quantityCheckStatus,dishType,cuisine,quantityNotes;
    public long regionId;
    public int matchPercentage, missingIngredientCount, expiringIngredientCount, servings, reviewCount;
    public boolean isFavorite, shouldCookSoon, canCook;
    public Boolean matchesPreferences;
    public Double averageRating;
    public List<Ingredient> ingredients, missingIngredients;
    public List<Missing> missingQuantities;
    public int quantityMatchPercentage,reservedIngredientCount;
    public boolean selected;
    public Long planId;
    public int cookedCount;
}
