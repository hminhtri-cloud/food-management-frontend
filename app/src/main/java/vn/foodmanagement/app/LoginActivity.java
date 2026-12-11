package vn.foodmanagement.app;

/** Login entry point, including the existing user/admin portal selector. */
public final class LoginActivity extends BaseAuthActivity {
    @Override protected String authMode() { return "login"; }
    @Override protected int layoutResource() { return R.layout.activity_login; }
}
