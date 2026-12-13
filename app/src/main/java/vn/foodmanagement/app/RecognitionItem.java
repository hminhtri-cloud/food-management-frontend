package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class RecognitionItem {
    public String detectedName, ingredientName, categoryName, unit, quantityNote;
    public Long ingredientId;
    public Double confidence, quantity;
    public String defaultUnit,selectionTip;
}
