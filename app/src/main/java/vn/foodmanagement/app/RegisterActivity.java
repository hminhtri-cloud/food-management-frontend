package vn.foodmanagement.app;

public final class RegisterActivity extends BaseAuthActivity {
    @Override protected String authMode() { return "register"; }
    @Override protected int layoutResource() { return R.layout.activity_register; }
}
