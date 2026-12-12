package vn.foodmanagement.app;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class NotificationSettingsActivity extends SessionActivity {

  private FormModel model;

  private final Map<String, Ui.Field> boundFields = new java.util.LinkedHashMap<>();
  private final Gson gson = new Gson();
  private LinearLayout root, body;
  private TextView error;
  private ProgressBar progress;
  private MaterialButton save;
  private final List<View> controls = new ArrayList<>();

  private final ActivityResultLauncher<String> permission =
      registerForActivityResult(
          new ActivityResultContracts.RequestPermission(),
          granted -> {
            if (granted) {
              Notifications.register(app);
              render();
            } else
              showError("Quyền thông báo chưa được cấp. Bạn có thể bật lại trong cài đặt Android.");
          });

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (!client.session.loggedIn()) return;
    model = new ViewModelProvider(this).get(FormModel.class);
    if (state != null && state.containsKey("requestKey")) model.key = state.getString("requestKey");
    if (!model.initialized) {
      model.initialized = true;
      seedIntent();
    }
    render();
    model
        .<Envelope>slot("save")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              if (result.error != null) {
                if (result.httpCode == 400 || result.httpCode == 404) {
                  model.frozenCommand = null;
                  model.key = java.util.UUID.randomUUID().toString();
                }
                showError(result.error);
                return;
              }
              if (!result.loading && result.data != null && model.handled != result.version) {
                model.handled = result.version;

                app.changed();
                {
                  Notifications.register(app);
                  Toast.makeText(
                          this,
                          "Đã lưu cài đặt. Kiểm tra trạng thái FCM trên thiết bị.",
                          Toast.LENGTH_LONG)
                      .show();
                  render();
                  return;
                }
              }
            });

    observeSeed();
    app.changes.observe(
        this,
        revision -> {
          if (model.ready) render();
        });
    if (!model.ready) loadSeed();
  }

  private String text(String name) {
    return model.fields.getOrDefault(name, "");
  }

  private void put(String name, String value) {
    if (!model.fields.containsKey(name)) model.fields.put(name, value == null ? "" : value);
  }

  private void seedIntent() {

    model.ready = false;
  }

  private void observeSeed() {

    model
        .<Envelope>slot("seed")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              if (result.error != null) {
                showError(result.error);
                return;
              }
              if (!result.loading && result.data != null && !model.ready) {
                if ((result.data.settings != null)) {
                  NotificationSettings settings = result.data.settings;
                  put("enabled", String.valueOf(settings.enabled));
                  put("reminderTime", settings.reminderTime);
                  put("timezone", settings.timezone);
                  put("daysBefore", String.valueOf(settings.daysBefore));
                }
                model.ready = true;
                render();
              }
            });
  }

  private void loadSeed() {
    model.run("seed", client.api().notifications());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_notification_settings);
    root = findViewById(R.id.screen_root);
    Ui.insets(root);
    com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.setTitle(title());
    toolbar.setNavigationIcon(R.drawable.ic_back);
    toolbar.setNavigationOnClickListener(v -> finish());
    body = findViewById(R.id.form_fields);
    error = findViewById(R.id.tvError);
    progress = findViewById(R.id.progressBar);
    initViews();
    save = findViewById(R.id.btnSave);
    save.setOnClickListener(v -> submit());
    findViewById(R.id.btnCancel).setOnClickListener(v -> finish());
    if (!model.ready) {
      body.addView(Ui.text(this, "Đang tải dữ liệu hiện tại để tránh ghi đè nhầm…", 16, false));
      body.addView(Ui.outline(this, "Tải lại", this::loadSeed));
      return;
    }
    {
      notificationFields();
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private String title() {

    return "Nhắc hạn dùng";
  }

  private Ui.Field field(String key, String label, int type) {
    Ui.Field field = bindField(key, label, type).value(text(key));
    field.edit.setSaveEnabled(false);
    controls.add(field.edit);
    if (key.equals("quantity")) field.edit.setId(R.id.form_quantity);
    if (key.equals("unit")) field.edit.setId(R.id.form_unit);
    field.edit.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(Editable s) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            model.fields.put(key, s.toString());
            field.layout.setError(null);
          }
        });
    return field;
  }

  private void check(String key, String label) {
    MaterialCheckBox box = new MaterialCheckBox(this);
    box.setText(label);
    box.setChecked(Boolean.parseBoolean(text(key)));
    box.setOnCheckedChangeListener((button, on) -> model.fields.put(key, String.valueOf(on)));
    body.addView(box);
    controls.add(box);
  }

  private List<String> split(String text) {
    List<String> values = new ArrayList<>();
    for (String s : text.split(","))
      if (!s.trim().isEmpty() && !values.contains(s.trim())) values.add(s.trim());
    return values;
  }

  private void notificationFields() {
    body.addView(Ui.text(this, Notifications.status(app), 14, false));
    Ui.space(body, 12);
    check("enabled", "Nhận nhắc nguyên liệu sắp hết hạn");
    Ui.Field time = field("reminderTime", "Giờ nhắc (HH:mm)", InputType.TYPE_CLASS_TEXT);
    time.edit.setKeyListener(null);
    time.edit.setOnClickListener(
        v -> {
          int hour = 9, minute = 0;
          try {
            String[] p = text("reminderTime").split(":");
            hour = Integer.parseInt(p[0]);
            minute = Integer.parseInt(p[1]);
          } catch (Exception ignored) {

          }
          new TimePickerDialog(
                  this,
                  (picker, h, m) -> {
                    model.fields.put("reminderTime", String.format(Locale.ROOT, "%02d:%02d", h, m));
                    render();
                  },
                  hour,
                  minute,
                  true)
              .show();
        });
    field("timezone", "Múi giờ IANA", InputType.TYPE_CLASS_TEXT).help("Ví dụ Asia/Ho_Chi_Minh");
    body.addView(
        Ui.outline(
            this,
            "Dùng múi giờ thiết bị",
            () -> {
              String zone = ZoneId.systemDefault().getId();
              model.fields.put("timezone", zone.startsWith("GMT") ? "Asia/Ho_Chi_Minh" : zone);
              render();
            }),
        Ui.match());
    field("daysBefore", "Nhắc trước bao nhiêu ngày (0–30)", InputType.TYPE_CLASS_NUMBER);
    body.addView(
        Ui.outline(
            this,
            "Cấp quyền / đăng ký lại thiết bị",
            () -> {
              if (android.os.Build.VERSION.SDK_INT >= 33 && !Notifications.allowed(this))
                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
              else {
                Notifications.register(app);
                showError(Notifications.status(app));
              }
            }),
        Ui.match());
    body.addView(
        Ui.outline(this, "Mở cài đặt thông báo Android", () -> Notifications.openSettings(this)),
        Ui.match());
    body.addView(
        Ui.text(
            this,
            "Cần Firebase được cấu hình ở Android và backend, cùng worker đang chạy. Lưu cài đặt"
                + " không đồng nghĩa đã gửi push thành công.",
            13,
            false));
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      b.addProperty("enabled", Boolean.parseBoolean(text("enabled")));
      if (!text("reminderTime").matches("([01]\\d|2[0-3]):[0-5]\\d"))
        throw new IllegalArgumentException("Giờ cần định dạng HH:mm");
      b.addProperty("reminderTime", text("reminderTime"));
      String zone = Validation.required(text("timezone"), "múi giờ");
      try {
        ZoneId.of(zone);
      } catch (Exception error) {
        throw new IllegalArgumentException("Múi giờ IANA không hợp lệ");
      }
      b.addProperty("timezone", zone);
      b.addProperty("daysBefore", Validation.integer(text("daysBefore"), 0, 30, "Số ngày"));
    }
    return b;
  }

  private void submit() {
    if (!model.ready || model.readingImage || running("save") || running("upload")) return;
    try {
      JsonObject b = command();
      Call<Envelope> call;
      {
        call = client.api().notifications(b);
      }
      model.run("save", call);
    } catch (IllegalArgumentException error) {
      showError(error.getMessage());
    }
  }

  private boolean running(String key) {
    vn.foodmanagement.app.RequestModel.State<Envelope> state = model.<Envelope>slot(key).value();
    return state != null && state.loading;
  }

  private void busy(boolean loading) {
    boolean active = loading || model.readingImage || running("save") || running("upload");
    if (save != null) save.setEnabled(!active && model.ready);
    if (progress != null) progress.setVisibility(active ? View.VISIBLE : View.GONE);
    if (body != null) enable(body, !active);
  }

  private void enable(android.view.ViewGroup group, boolean value) {
    for (int i = 0; i < group.getChildCount(); i++) {
      View child = group.getChildAt(i);
      child.setEnabled(value);
      if (child instanceof android.view.ViewGroup) enable((android.view.ViewGroup) child, value);
    }
  }

  private void showError(String message) {
    if (error != null) {
      error.setText(message);
      error.setVisibility(View.VISIBLE);
    }
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    if (model != null) out.putString("requestKey", model.key);
    super.onSaveInstanceState(out);
  }

  @Override
  protected void onResume() {
    super.onResume();
    if ((model != null && model.ready)) render();
  }

  private void initViews() {
    boundFields.clear();
    boundFields.put(
        "reminderTime",
        new Ui.Field(
            findViewById(R.id.field_reminderTime_layout), findViewById(R.id.field_reminderTime)));
    boundFields.put(
        "timezone",
        new Ui.Field(findViewById(R.id.field_timezone_layout), findViewById(R.id.field_timezone)));
    boundFields.put(
        "daysBefore",
        new Ui.Field(
            findViewById(R.id.field_daysBefore_layout), findViewById(R.id.field_daysBefore)));
    for (Ui.Field field : boundFields.values()) field.layout.setVisibility(View.GONE);
  }

  private Ui.Field bindField(String key, String label, int type) {
    Ui.Field field = boundFields.get(key);
    if (field == null) return Ui.field(body, label, type);
    // Repeated, data-dependent bulk fields.
    field.layout.setVisibility(View.VISIBLE);
    field.layout.setHint(label);
    field.edit.setInputType(type);
    if ((type & InputType.TYPE_TEXT_VARIATION_PASSWORD) == InputType.TYPE_TEXT_VARIATION_PASSWORD)
      field.layout.setEndIconMode(
          com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE);
    if (field.layout.getParent() != null)
      ((android.view.ViewGroup) field.layout.getParent()).removeView(field.layout);
    body.addView(field.layout);
    return field;
  }
}
