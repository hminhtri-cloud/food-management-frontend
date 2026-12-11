package vn.foodmanagement.app;

public final class ForgotPasswordActivity extends BaseAuthActivity {
    @Override protected String authMode() { return "forgot"; }
    @Override protected int layoutResource() { return R.layout.activity_forgot_password; }
}
