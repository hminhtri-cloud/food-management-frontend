package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Envelope {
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
