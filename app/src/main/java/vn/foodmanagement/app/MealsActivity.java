package vn.foodmanagement.app;

public final class MealsActivity extends FeatureActivity {
    @Override protected String defaultScreen() { return "recipes"; }
    @Override protected int layoutResource() { return R.layout.activity_meals; }
}
