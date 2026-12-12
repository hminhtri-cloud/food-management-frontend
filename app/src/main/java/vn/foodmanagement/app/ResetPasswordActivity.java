package vn.foodmanagement.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.gson.JsonObject;

/** XML-backed authentication screen; owns its validation, listeners and API calls. */
public final class ResetPasswordActivity extends AppCompatActivity {
  private String authMode() {
    return "reset";
  }

  private FormModel model;
  private RetrofitClient client;
  private LinearLayout root, body;
  private TextView error;
  private ProgressBar progress;
  private MaterialButton submit, resend;
  private CountDownTimer cooldown;

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    client = ((FoodApp) getApplication()).client();
    if (client.session.loggedIn()) {
      enter();
      return;
    }
    model = new ViewModelProvider(this).get(FormModel.class);
    if (!model.initialized) {
      model.initialized = true;
      model.mode = authMode();
      String identifier = getIntent().getStringExtra("identifier");
      if (identifier != null) model.fields.put("identifier", identifier);
      model.cooldownUntil = getIntent().getLongExtra("cooldownUntil", 0);
    }
    render();
    model
        .<Auth>slot("login")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              showError(result.error);
              if (!result.loading
                  && result.error == null
                  && result.data != null
                  && model.handledLogin != result.version) {
                model.handledLogin = result.version;
                try {
                  client.session.login(result.data, model.loginPortal);
                  model.fields.remove("password");
                  Notifications.register((FoodApp) getApplication());
                  enter();
                } catch (RuntimeException failure) {
                  showError(failure.getMessage());
                }
              }
            });
    model
        .<Envelope>slot("operation")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              showError(result.error);
              if (!result.loading
                  && result.error == null
                  && result.data != null
                  && model.handled != result.version) {
                model.handled = result.version;
                {
                  Toast.makeText(this, result.data.message, Toast.LENGTH_LONG).show();
                  changeMode("login");
                }
              }
            });
  }

  private void enter() {
    String screen = getIntent().getStringExtra("openScreen");
    if (screen == null && "EXPIRY_REMINDER".equals(getIntent().getStringExtra("type")))
      screen = "fridge";
    startActivity(
        new Intent(this, MainActivity.class)
            .putExtra("openScreen", screen)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    finish();
  }

  private void render() {
    if (cooldown != null) cooldown.cancel();
    setContentView(R.layout.activity_reset_password);
    initViews();
    setupClickListeners();
    busy(inFlight());
  }

  private void initViews() {
    root = findViewById(R.id.screen_root);
    Ui.insets(root);
    body = findViewById(R.id.auth_body);
    error = findViewById(R.id.auth_error);
    progress = findViewById(R.id.auth_progress);
    submit = findViewById(R.id.auth_submit);
    field("otp", "Mã OTP 6 chữ số", InputType.TYPE_CLASS_NUMBER);
    field(
        "password",
        "Mật khẩu mới",
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    field(
        "confirm",
        "Nhập lại mật khẩu",
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    ((TextView) findViewById(R.id.auth_identity))
        .setText("Mã xác nhận cho " + value("identifier") + ". Mã có hiệu lực 5 phút.");
    resend = findViewById(R.id.auth_resend);
    startCooldown();
  }

  private void setupClickListeners() {
    submit.setOnClickListener(v -> submit());
    findViewById(R.id.auth_back).setOnClickListener(v -> changeMode("login"));
    resend.setOnClickListener(v -> resend());
  }

  private Ui.Field field(String key, String label, int type) {
    Ui.Field field;
    switch (key) {
      case "otp":
        field = new Ui.Field(findViewById(R.id.auth_otp_layout), findViewById(R.id.auth_otp));
        break;
      case "password":
        field =
            new Ui.Field(findViewById(R.id.auth_password_layout), findViewById(R.id.auth_password));
        break;
      case "confirm":
        field =
            new Ui.Field(findViewById(R.id.auth_confirm_layout), findViewById(R.id.auth_confirm));
        break;
      default:
        throw new IllegalArgumentException("Unknown field: " + key);
    }
    field.value(model.fields.getOrDefault(key, ""));
    field.edit.setSaveEnabled(false);
    field.edit.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int st, int count, int after) {}

          public void onTextChanged(CharSequence s, int st, int before, int count) {
            model.fields.put(key, s.toString());
            error.setVisibility(View.GONE);
          }

          public void afterTextChanged(Editable s) {}
        });
    return field;
  }

  private void changeMode(String mode) {
    if (inFlight()) return;
    Intent intent =
        new Intent(this, ScreenNavigator.authentication(mode))
            .putExtra("identifier", value("identifier"))
            .putExtra("cooldownUntil", model.cooldownUntil)
            .putExtra("openScreen", getIntent().getStringExtra("openScreen"))
            .putExtra("type", getIntent().getStringExtra("type"));
    if ("login".equals(mode))
      intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    startActivity(intent);
    finish();
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    String identifier = intent.getStringExtra("identifier");
    if (identifier != null) model.fields.put("identifier", identifier);
    model.fields.remove("password");
    model.fields.remove("confirm");
    render();
  }

  private String value(String key) {
    return model.fields.getOrDefault(key, "");
  }

  private void submit() {
    if (inFlight()) return;
    try {
      JsonObject body = new JsonObject();
      {
        body = identity();
        String otp = Validation.required(value("otp"), "OTP");
        if (!otp.matches("\\d{6}")) throw new IllegalArgumentException("OTP cần đúng 6 chữ số");
        body.addProperty("otp", otp);
        body.addProperty("newPassword", confirmedPassword());
        model.run("operation", client.publicApi(false).reset(body));
      }
    } catch (IllegalArgumentException failure) {
      showError(failure.getMessage());
    }
  }

  private String confirmedPassword() {
    String password = Validation.password(value("password"));
    if (!password.equals(value("confirm")))
      throw new IllegalArgumentException("Mật khẩu xác nhận không khớp");
    return password;
  }

  private JsonObject identity() {
    String identifier = Validation.identifier(value("identifier"));
    JsonObject body = new JsonObject();
    body.addProperty(identifier.contains("@") ? "email" : "phone", identifier);
    return body;
  }

  private void resend() {
    if (System.currentTimeMillis() < model.cooldownUntil) return;
    model.cooldownUntil = System.currentTimeMillis() + 60000;
    model.run("operation", client.publicApi(false).forgot(identity()));
    startCooldown();
  }

  private void startCooldown() {
    if (resend == null) return;
    if (cooldown != null) cooldown.cancel();
    long remaining = model.cooldownUntil - System.currentTimeMillis();
    if (remaining <= 0) {
      resend.setEnabled(true);
      resend.setText("Gửi lại mã");
      return;
    }
    resend.setEnabled(false);
    cooldown =
        new CountDownTimer(remaining, 1000) {
          public void onTick(long left) {
            resend.setText("Gửi lại sau " + (left / 1000 + 1) + " giây");
          }

          public void onFinish() {
            resend.setEnabled(true);
            resend.setText("Gửi lại mã");
          }
        }.start();
  }

  private boolean inFlight() {
    vn.foodmanagement.app.RequestModel.State<Auth> login = model.<Auth>slot("login").value();
    vn.foodmanagement.app.RequestModel.State<Envelope> operation =
        model.<Envelope>slot("operation").value();
    return login != null && login.loading || operation != null && operation.loading;
  }

  private void busy(boolean loading) {
    boolean active = loading || inFlight();
    if (body != null) enable(body, !active);
    if (progress != null) progress.setVisibility(active ? View.VISIBLE : View.GONE);
    if (resend != null && !active) startCooldown();
  }

  private void enable(android.view.ViewGroup group, boolean value) {
    for (int i = 0; i < group.getChildCount(); i++) {
      View child = group.getChildAt(i);
      child.setEnabled(value);
      if (child instanceof android.view.ViewGroup) enable((android.view.ViewGroup) child, value);
    }
  }

  private void showError(String value) {
    if (error != null) {
      error.setText(value);
      error.setVisibility(value == null ? View.GONE : View.VISIBLE);
    }
  }

  @Override
  protected void onDestroy() {
    if (cooldown != null) cooldown.cancel();
    super.onDestroy();
  }
}
