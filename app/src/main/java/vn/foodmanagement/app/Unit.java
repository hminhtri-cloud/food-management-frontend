package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Unit {
    public String code, name, conversionGroup;
    public int baseFactor;
    public List<String> aliases;
    @Override public String toString() { return code + " · " + name; }
}
