package vn.foodmanagement.app.core.model;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** DTOs reflect the existing Express contracts, including legacy snake_case fields. */
public final class Models {
    private Models() {}
    public static class Pagination { public int page, limit, total, totalPages; }
    public static class Page<T> {
        public List<T> recipes, ingredients, items, plans, sessions, reviews, adjustments, regions, users, households;
        @SerializedName(value="categories",alternate={"ingredient-categories"}) public List<T> categories;
        public Pagination pagination;
        public List<ReservationNeed> reservationNeeds;
        public boolean hasList() { return recipes!=null||ingredients!=null||items!=null||plans!=null||sessions!=null||reviews!=null||adjustments!=null||categories!=null||regions!=null||users!=null||households!=null; }
        public List<T> values() {
            if (recipes != null) return recipes;
            if (ingredients != null) return ingredients;
            if (items != null) return items;
            if (plans != null) return plans;
            if (sessions != null) return sessions;
            if (reviews != null) return reviews;
            if (adjustments != null) return adjustments;
            if (categories != null) return categories;
            if (regions != null) return regions;
            if (users != null) return users;
            if (households != null) return households;
            return new ArrayList<>();
        }
    }
    public static class User {
        public long id;
        public String email, phone, role, status;
        @SerializedName(value="fullName", alternate={"full_name"}) public String fullName;
        @SerializedName(value="avatarUrl", alternate={"avatar_url"}) public String avatarUrl;
        @SerializedName("email_verified_at") public String emailVerifiedAt;
        @SerializedName("phone_verified_at") public String phoneVerifiedAt;
    }
    public static class Auth { public String accessToken, refreshToken; public User user; }
    public static class Named { public long id; public String name; @Override public String toString() { return name == null ? "" : name; } }
    public static class Unit {
        public String code, name, conversionGroup;
        public int baseFactor;
        public List<String> aliases;
        @Override public String toString() { return code + " · " + name; }
    }
    public static class Units { public List<Unit> units; }
    public static class Ingredient {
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
    public static class Missing {
        public long ingredientId;
        public String name, unit, reason,measureText;
        public Double requiredQuantity, availableQuantity, missingQuantity;
    }
    public static class Recipe {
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
    }
    public static class Summary { public int totalItems, freshItems, expiringSoonItems, expiredItems, noExpiryItems; }
    public static class Preferences {
        public String defaultRegion;
        public List<String> excludedIngredients, allergies;
    }
    public static class Shopping {
        public long id, ingredientId;
        public String name, unit, movedAt;
        public Long recipeId, fridgeItemId;
        public double quantity;
        public boolean purchased;
    }
    public static class Plan {
        public long id;
        public Long recipeId;
        public String recipeName, plannedDate, meal, note,dishType;
        public Long cookingSessionId;
        public int servings;
    }
    public static class Consumption {
        public long fridgeItemId;
        public Long ingredientId;
        public String ingredientName, unit;
        public double quantity;
    }
    public static class DayPlan { public String date,revision; public List<Plan> plans; }
    public static class ReservationNeed { public long recipeId,ingredientId; public String recipeName,meal,name,unit,status,measureText; public Double requiredQuantity,missingQuantity;public double reservedQuantity,expiredQuantity; }
    public static class Warning {public String message;public Long recipeId,ingredientId;}
    public static class Cooking {
        public long id;
        public Long recipeId;
        public String recipeName, note, createdAt;
        public int servings;
        public List<Consumption> consumptions;
    }
    public static class Adjustment {
        public long id;
        @SerializedName("fridge_item_id") public long fridgeItemId;
        @SerializedName("ingredient_name") public String ingredientName;
        @SerializedName("category_name") public String categoryName;
        @SerializedName("created_at") public String createdAt;
        public String unit, reason, note;
        public double quantity;
    }
    public static class WasteGroup { public String date, categoryName, reason, conversionGroup, unit; public double quantity; public int events; }
    public static class Waste { public int discardEvents; public List<WasteGroup> groups; }
    public static class Review {
        public long id;
        public Long recipeId, userId;
        public String comment, authorName, createdAt;
        public int rating;
        public boolean visible, isMine;
    }
    public static class Session { public long id; public String deviceName, userAgent, createdAt, lastUsedAt, expiresAt; public boolean current; }
    public static class NotificationSettings { public boolean enabled; public String reminderTime, timezone; public int daysBefore; }
    public static class Asset { public String id, url, contentType; public int size; }
    public static class RecognitionItem {
        public String detectedName, ingredientName, categoryName, unit, quantityNote;
        public Long ingredientId;
        public Double confidence, quantity;
    }
    public static class Recognition { public String model; public boolean requiresConfirmation; public List<RecognitionItem> items; }
    public static class RecognitionEnvelope { public Recognition recognition; }
    public static class Device { public long id; public String platform; public boolean enabled; }
    public static class Household { public long id,ownerId; public String name,inviteExpiresAt; public int memberCount; }
    public static class Envelope {
        public String message;
        public List<Warning> warnings;
        public Household household;
        public List<User> members;
        public String inviteCode,expiresAt;
        public User user;
        public Recipe recipe;
        public Shopping item;
        public Plan plan;
        public Cooking session;
        public Preferences preferences;
        public NotificationSettings settings;
        public Asset image;
        public Device device;
        public Review review;
        public Named category,region;
        public Ingredient ingredient;
        public List<Shopping> items;
        public boolean replayed, alreadyMoved;
    }
    public static class Overview { public Map<String,Number> statistics; }
    public static class Rank { public long id; public String name; public int views, recommendations; }
    public static class RecipeStats { public List<Rank> topViewed, topRecommended; public Map<String,Number> totals; }
    public static class ApiError { public String message; public ErrorDetail error; }
    public static class ErrorDetail { public String code, message, requestId; }
}
