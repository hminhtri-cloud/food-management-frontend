package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Review {
    public long id;
    public Long recipeId, userId;
    public String comment, authorName, createdAt;
    public int rating;
    public boolean visible, isMine;
}
