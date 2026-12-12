package vn.foodmanagement.app;

import android.app.Activity;
import android.content.Intent;

/** Navigation only: the destination Activity owns its views, loading and actions. */
public final class ScreenNavigation {
  private ScreenNavigation() {}

  public static void open(Activity activity, String screen) {
    open(activity, screen, 0);
  }

  public static void open(Activity activity, String screen, long id) {
    activity.startActivity(
        new Intent(activity, ScreenNavigator.collection(screen)).putExtra("id", id));
  }
}
