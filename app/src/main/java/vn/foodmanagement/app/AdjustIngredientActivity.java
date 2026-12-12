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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class AdjustIngredientActivity extends SessionActivity {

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

    if (!model.ready) loadSeed();
  }

  private String text(String name) {
    return model.fields.getOrDefault(name, "");
  }

  private void put(String name, String value) {
    if (!model.fields.containsKey(name)) model.fields.put(name, value == null ? "" : value);
  }

  private void seedIntent() {
    String raw = getIntent().getStringExtra("value");
    {
      Ingredient item = raw == null ? null : gson.fromJson(raw, Ingredient.class);
      if (item != null) {
        model.recordId = item.id;
        put("name", item.name);
        put("quantity", item.quantity == null ? "" : Validation.number(item.quantity));
        put("unit", item.unit == null ? item.defaultUnit : item.unit);
        put("expiresAt", item.expiresAt);
        model.ids.put("ingredientId", item.ingredientKey());
        if (item.categoryId != null) model.ids.put("categoryId", item.categoryId);
        put("categoryName", item.categoryName);
      }
    }

    put("reason", "USED");
  }

  private void loadSeed() {
    model.run("seed", client.api().profile());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_adjust_ingredient);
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
      body.addView(Ui.text(this, text("name"), 23, true));
      body.addView(
          Ui.text(
              this,
              "Số lượng theo đơn vị của lô: "
                  + text("unit")
                  + ". Ghi nhận sẽ giảm tồn kho và lưu lịch sử.",
              14,
              false));
      field("quantity", "Lượng đã dùng / bỏ đi", decimal());
      choice(
          "reason",
          "Lý do",
          new String[] {"Đã sử dụng", "Bỏ vì hết hạn", "Bị hỏng", "Bỏ vì lý do khác"},
          new String[] {"USED", "EXPIRED", "SPOILED", "OTHER"});
      field("note", "Ghi chú (không bắt buộc)", multi());
      body.addView(
          Ui.outline(
              this,
              "Kiểm tra lịch sử nếu lần gửi trước bị gián đoạn",
              () -> ScreenNavigation.open(this, "adjustments")),
          Ui.match());
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private String title() {

    return "Ghi nhận sử dụng / bỏ đi";
  }

  private int decimal() {
    return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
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

  private void choice(String key, String label, String[] labels, String[] values) {
    int current = Math.max(0, Arrays.asList(values).indexOf(text(key)));
    body.addView(
        Ui.outline(
            this,
            label + ": " + labels[current],
            () ->
                Ui.choose(
                    this,
                    label,
                    labels,
                    current,
                    index -> {
                      model.fields.put(key, values[index]);
                      render();
                    })),
        Ui.match());
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      b.addProperty("quantity", Validation.quantity(text("quantity"), false));
      b.addProperty("reason", text("reason"));
      nullable(b, "note", optional("note"));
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
      {
        if (model.frozenCommand != null && !model.frozenCommand.equals(b))
          throw new IllegalArgumentException(
              "Yêu cầu trước có thể đã được xử lý. Gửi lại cùng nội dung hoặc kiểm tra lịch sử"
                  + " trước khi tạo lần mới.");
        model.frozenCommand = b.deepCopy();
      }
      Call<Envelope> call;
      {
        call = client.api().adjust(model.recordId, model.key, b);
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
        "quantity",
        new Ui.Field(findViewById(R.id.field_quantity_layout), findViewById(R.id.field_quantity)));
    boundFields.put(
        "note", new Ui.Field(findViewById(R.id.field_note_layout), findViewById(R.id.field_note)));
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
