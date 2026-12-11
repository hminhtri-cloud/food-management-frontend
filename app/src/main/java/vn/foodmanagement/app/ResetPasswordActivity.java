package vn.foodmanagement.app;

/** OTP and new password are submitted together, as required by the backend. */
public final class ResetPasswordActivity extends BaseAuthActivity {
    @Override protected String authMode() { return "reset"; }
    @Override protected int layoutResource() { return R.layout.activity_reset_password; }
}
