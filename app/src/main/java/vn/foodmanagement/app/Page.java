package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Page<T> {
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
