package vn.foodmanagement.app;

import android.content.Intent;
import android.view.View;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/** Only the shared bottom bar; screen loading and actions live in each Activity. */
public final class ActivityNavigation {
  private ActivityNavigation() {}

  public static void bind(SessionActivity activity, String screen) {
    boolean admin = activity.client.session.admin();
    String[] screens =
        admin
            ? new String[] {"adminStats", "adminCatalog", "adminRecipes", "adminUsers", "account"}
            : new String[] {"home", "fridge", "recipes", "plans", "account"};
    int[] ids = {R.id.nav_home, R.id.nav_fridge, R.id.nav_recipes, R.id.nav_plan, R.id.nav_account};
    int[] icons = {
      R.drawable.ic_home,
      R.drawable.ic_fridge,
      R.drawable.ic_meal,
      R.drawable.ic_plan,
      R.drawable.ic_account
    };
    String[] labels =
        admin
            ? new String[] {"Thống kê", "Danh mục", "Công thức", "Người dùng", "Tài khoản"}
            : new String[] {"Trang chủ", "Tủ lạnh", "Món ngon", "Thực đơn", "Tài khoản"};
    int selected = -1;
    for (int i = 0; i < screens.length; i++) if (screens[i].equals(screen)) selected = i;
    BottomNavigationView navigation = activity.findViewById(R.id.bottom_navigation);
    if (selected < 0 || navigation == null) return;
    navigation.setVisibility(View.VISIBLE);
    navigation.setLabelVisibilityMode(BottomNavigationView.LABEL_VISIBILITY_LABELED);
    navigation.setBackgroundTintList(
        android.content.res.ColorStateList.valueOf(Ui.color(activity, R.color.card)));
    navigation.setItemActiveIndicatorColor(
        android.content.res.ColorStateList.valueOf(Ui.color(activity, R.color.soft_green)));
    android.content.res.ColorStateList tint =
        new android.content.res.ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
            new int[] {Ui.color(activity, R.color.green), Ui.color(activity, R.color.muted)});
    navigation.setItemIconTintList(tint);
    navigation.setItemTextColor(tint);
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
        navigation,
        (view, insets) -> {
          view.setPadding(0, 0, 0, 0);
          return insets;
        });
    for (int i = 0; i < ids.length; i++)
      navigation.getMenu().add(0, ids[i], i, labels[i]).setIcon(icons[i]);
    navigation.setSelectedItemId(ids[selected]);
    navigation.setOnItemSelectedListener(
        item -> {
          int index = 0;
          while (index < ids.length && ids[index] != item.getItemId()) index++;
          if (index == ids.length || screens[index].equals(screen)) return true;
          activity.startActivity(
              new Intent(activity, ScreenNavigator.collection(screens[index]))
                  .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
          if (!"home".equals(screen) && !"adminStats".equals(screen)) activity.finish();
          return true;
        });
  }
}
