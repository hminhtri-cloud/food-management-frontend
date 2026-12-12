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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class HouseholdIngredientActivity extends SessionActivity {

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
      if ((item != null)) model.ids.put("householdId", item.householdId);
    }
  }

  private void loadSeed() {
    model.run("seed", client.api().profile());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_household_ingredient);
    root = findViewById(R.id.screen_root);
    Ui.insets(root);
    com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.setTitle("Nguyên liệu tủ chung");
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
      if (model.recordId == 0) ingredientPicker(false);
      else body.addView(Ui.text(this, text("name"), 23, true));
      quantityField("Số lượng");
      unitField();
      date("expiresAt", "Hạn sử dụng", true);
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private int decimal() {
    return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
  }

  private void quantityField(String label) {
    Ui.Field field = field("quantity", label, decimal());
    LinearLayout stepper = Ui.row(this);
    for (int direction : new int[] {-1, 1})
      stepper.addView(
          Ui.outline(
              this,
              direction < 0 ? "− Giảm" : "+ Tăng",
              () -> {
                try {
                  java.math.BigDecimal amount =
                      new java.math.BigDecimal(
                          text("quantity").isEmpty() ? "0" : text("quantity").replace(',', '.'));
                  String unit = text("unit").trim().toLowerCase(Locale.ROOT);
                  java.math.BigDecimal step =
                      new java.math.BigDecimal(unit.equals("kg") || unit.equals("l") ? "0.1" : "1");
                  java.math.BigDecimal next =
                      amount
                          .add(step.multiply(java.math.BigDecimal.valueOf(direction)))
                          .max(java.math.BigDecimal.ZERO);
                  if (next.compareTo(new java.math.BigDecimal("99999999.99")) > 0) return;
                  field.value(next.stripTrailingZeros().toPlainString());
                } catch (Exception error) {
                  field.layout.setError("Nhập số lượng hợp lệ trước khi điều chỉnh");
                }
              }),
          new LinearLayout.LayoutParams(0, -2, 1));
    body.addView(stepper);
    Ui.space(body, 8);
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

  private void date(String key, String label, boolean nullable) {
    Ui.Field date =
        Ui.date(
            body,
            bindField(key, label, InputType.TYPE_CLASS_TEXT),
            label,
            text(key),
            nullable,
            this);
    controls.add(date.edit);
    date.edit.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(Editable s) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            model.fields.put(key, s.toString());
          }
        });
  }

  private void ingredientPicker(boolean admin) {
    body.addView(
        Ui.outline(
            this,
            text("name").isEmpty() ? "Chọn nguyên liệu từ danh mục" : text("name"),
            () ->
                Pickers.showPaged(
                    this,
                    "Nguyên liệu chuẩn",
                    (query, page) ->
                        admin
                            ? client.api().adminIngredients(query, page, 100)
                            : client.api().ingredients(query),
                    item -> item.name + (item.defaultUnit == null ? "" : " · " + item.defaultUnit),
                    item -> {
                      model.ids.put("ingredientId", item.id);
                      model.fields.put("name", item.name);
                      if (text("unit").isEmpty() && item.defaultUnit != null)
                        model.fields.put("unit", item.defaultUnit);
                      render();
                    })),
        Ui.match());
  }

  private void unitField() {
    field("unit", "Đơn vị", InputType.TYPE_CLASS_TEXT)
        .help("Dùng g/kg, ml/l hoặc đơn vị đếm. Không tự quy đổi bó sang kg.");
    body.addView(
        Ui.outline(
            this,
            "Chọn đơn vị chuẩn",
            () -> {
              Call<Units> call = client.api().units();
              model.<Units>slot("units").data().removeObservers(this);
              long version =
                  model.<Units>slot("units").value() == null
                      ? 1
                      : model.<Units>slot("units").value().version + 1;

              model.run("units", call);
            }),
        Ui.match());
  }

  private long selected(String key, String label) {
    Long id = model.ids.get(key);
    if (id == null || id <= 0)
      throw new IllegalArgumentException("Vui lòng chọn " + label + " từ danh mục");
    return id;
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      selected("householdId", "gia đình");
      if (model.recordId == 0)
        b.addProperty("ingredientId", selected("ingredientId", "nguyên liệu"));
      b.addProperty("quantity", Validation.quantity(text("quantity"), model.recordId > 0));
      b.addProperty("unit", Validation.required(text("unit"), "đơn vị"));
      nullable(b, "expiresAt", Validation.date(text("expiresAt"), true));
    }
    return b;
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
        long household = selected("householdId", "gia đình");
        model.run(
            "save",
            model.recordId == 0
                ? client.api().addHouseholdFridge(household, b)
                : client.api().editHouseholdFridge(household, model.recordId, b));
        return;
      }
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
        "unit", new Ui.Field(findViewById(R.id.field_unit_layout), findViewById(R.id.field_unit)));
    boundFields.put(
        "expiresAt",
        new Ui.Field(
            findViewById(R.id.field_expiresAt_layout), findViewById(R.id.field_expiresAt)));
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
