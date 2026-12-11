package vn.foodmanagement.app;

public final class FamilyManagementActivity extends FeatureActivity {
    @Override protected String defaultScreen() { return "households"; }
    @Override protected int layoutResource() { return R.layout.activity_family_management; }
}
