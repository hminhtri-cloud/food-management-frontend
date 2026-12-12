package vn.foodmanagement.app;

import android.app.Activity;
import android.content.Intent;
import com.google.gson.Gson;
import java.time.LocalDate;

/**
 * Compatibility navigation helper, no Activity/UI/validation implementation. Each destination
 * Activity builds and submits its own request.
 */
public final class FormNavigator {
  private FormNavigator() {}

  public static void open(Activity activity, String kind, Object value) {
    if ("plan".equals(kind)) {
      Plan plan = value instanceof Plan ? (Plan) value : null;
      Recipe recipe = null;
      if (plan != null && plan.id == 0 && plan.recipeId != null) {
        recipe = new Recipe();
        recipe.id = plan.recipeId;
        recipe.name = plan.recipeName;
        recipe.dishType = plan.dishType;
        recipe.servings = plan.servings;
      }
      DayPlanActivity.open(
          activity,
          plan == null || plan.plannedDate == null ? LocalDate.now().toString() : plan.plannedDate,
          plan == null ? "LUNCH" : plan.meal,
          recipe);
      return;
    }
    Intent intent = new Intent(activity, ScreenNavigator.form(kind, value));
    if (value != null) intent.putExtra("value", new Gson().toJson(value));
    activity.startActivity(intent);
  }
}
