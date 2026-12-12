package vn.foodmanagement.app;

import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class PreferencesActivity extends SessionActivity {

  private FormModel model;

  private final Map<String, Ui.Field> boundFields = new java.util.LinkedHashMap<>();
  private final Gson gson = new Gson();
  private LinearLayout root, body;
  private TextView error;
  private ProgressBar progress;
  private MaterialButton save;
  private final List<View> controls = new ArrayList<>();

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
                Toast.makeText(
                        this,
                        result.data.replayed || result.data.alreadyMoved
                            ? "Yêu cầu đã được xử lý trước đó, không tạo trùng"
                            : "Đã lưu thay đổi",
                        Toast.LENGTH_LONG)
                    .show();
                finish();
              }
            });

    observeSeed();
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
        .<Preferences>slot("preferencesSeed")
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
                put("defaultRegion", result.data.defaultRegion);
                put("excludedIngredients", join(result.data.excludedIngredients));
                put("allergies", join(result.data.allergies));
                model.ready = true;
                render();
              }
            });
  }

  private void loadSeed() {
    model.run("preferencesSeed", client.api().preferences());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_preferences);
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
      preferencesFields();
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private String title() {

    return "Khẩu vị & nguyên liệu kiêng";
  }

  private int multi() {
    return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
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

  private void preferencesFields() {
    body.addView(
        Ui.outline(
            this,
            text("defaultRegion").isEmpty() ? "Chọn vùng mặc định" : text("defaultRegion"),
            () ->
                Pickers.show(
                    this,
                    "Vùng mặc định",
                    q -> client.api().regions(),
                    item -> item.name,
                    item -> {
                      model.fields.put("defaultRegion", item.name);
                      render();
                    })),
        Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Không đặt vùng mặc định",
            () -> {
              model.fields.put("defaultRegion", "");
              render();
            }),
        Ui.match());
    field("excludedIngredients", "Nguyên liệu / nhóm không ăn", multi())
        .help("Các tên cách nhau bằng dấu phẩy; chọn từ danh mục để khớp chính xác.");
    field("allergies", "Nguyên liệu / nhóm dị ứng", multi());
    for (String key : new String[] {"excludedIngredients", "allergies"}) {
      body.addView(
          Ui.outline(
              this,
              "Thêm nguyên liệu vào " + (key.equals("allergies") ? "dị ứng" : "danh sách kiêng"),
              () ->
                  Pickers.show(
                      this,
                      "Chọn nguyên liệu",
                      q -> client.api().ingredients(q),
                      item -> item.name,
                      item -> {
                        append(key, item.name);
                        render();
                      })),
          Ui.match());
      body.addView(
          Ui.outline(
              this,
              "Thêm nhóm vào " + (key.equals("allergies") ? "dị ứng" : "danh sách kiêng"),
              () ->
                  Pickers.show(
                      this,
                      "Chọn nhóm",
                      q -> client.api().categories(),
                      item -> item.name,
                      item -> {
                        append(key, item.name);
                        render();
                      })),
          Ui.match());
    }
    body.addView(
        Ui.text(
            this,
            "Ứng dụng lọc theo tên và nhóm chuẩn, không suy luận toàn bộ chất gây dị ứng trong mọi"
                + " món ăn.",
            13,
            false));
  }

  private void append(String key, String name) {
    LinkedHashSet<String> values = new LinkedHashSet<>(split(text(key)));
    values.add(name);
    model.fields.put(key, String.join(", ", values));
  }

  private List<String> split(String text) {
    List<String> values = new ArrayList<>();
    for (String s : text.split(","))
      if (!s.trim().isEmpty() && !values.contains(s.trim())) values.add(s.trim());
    return values;
  }

  private String join(List<String> values) {
    return values == null ? "" : String.join(", ", values);
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      nullable(b, "defaultRegion", optional("defaultRegion"));
      b.add("excludedIngredients", gson.toJsonTree(split(text("excludedIngredients"))));
      b.add("allergies", gson.toJsonTree(split(text("allergies"))));
    }
    return b;
  }

  private String optional(String name) {
    String value = text(name).trim();
    return value.isEmpty() ? null : value;
  }

  private void nullable(JsonObject body, String key, String value) {
    if (value == null) body.add(key, JsonNull.INSTANCE);
    else body.addProperty(key, value);
  }

  private void submit() {
    if (!model.ready || model.readingImage || running("save") || running("upload")) return;
    try {
      JsonObject b = command();
      Call<Envelope> call;
      {
        call = client.api().preferences(b);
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
  }

  private void initViews() {
    boundFields.clear();
    boundFields.put(
        "excludedIngredients",
        new Ui.Field(
            findViewById(R.id.field_excludedIngredients_layout),
            findViewById(R.id.field_excludedIngredients)));
    boundFields.put(
        "allergies",
        new Ui.Field(
            findViewById(R.id.field_allergies_layout), findViewById(R.id.field_allergies)));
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
