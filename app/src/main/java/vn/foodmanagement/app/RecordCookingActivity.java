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
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class RecordCookingActivity extends SessionActivity {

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
      Recipe recipe = raw == null ? null : gson.fromJson(raw, Recipe.class);
      if (recipe != null) {
        model.recordId = recipe.id;
        model.selections.put("recipe", recipe);
        put("name", recipe.name);
        put("servings", String.valueOf(recipe.servings < 1 ? 1 : recipe.servings));
        if (recipe.planId != null) model.ids.put("planId", recipe.planId);
        if ("UNSPECIFIED".equals(recipe.quantityCheckStatus)) put("manual", "true");
      }
    }
    put("servings", "1");
  }

  private void loadSeed() {
    model.run("seed", client.api().profile());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_record_cooking);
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
      cookFields();
    }
    save.setText("Xác nhận đã nấu");
    busy(false);
  }

  private String title() {

    return "Ghi nhận đã nấu";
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

  public static class Used {
    public long fridgeItemId;
    public String name, unit;
    public double quantity, available;
  }

  @SuppressWarnings("unchecked")
  private List<Used> used() {
    return (List<Used>) model.selections.computeIfAbsent("used", key -> new ArrayList<Used>());
  }

  private void cookFields() {
    body.addView(Ui.text(this, text("name"), 23, true));
    field("servings", "Số phần cơ sở", InputType.TYPE_CLASS_NUMBER);
    field("note", "Ghi chú", multi());
    MaterialCheckBox manual = new MaterialCheckBox(this);
    manual.setText("Tự xác nhận lô và lượng thực tế đã dùng");
    manual.setChecked(Boolean.parseBoolean(text("manual")));
    manual.setOnCheckedChangeListener(
        (button, on) -> {
          model.fields.put("manual", String.valueOf(on));
          render();
        });
    body.addView(manual);
    if (manual.isChecked()) {
      body.addView(
          Ui.text(
              this,
              "Lượng nhập theo đơn vị của từng lô; chỉ trừ các lô bạn xác nhận, có thể khác định"
                  + " lượng công thức.",
              14,
              false));
      for (Used item : new ArrayList<>(used()))
        body.addView(
            Ui.outline(
                this,
                item.name + " · " + Validation.number(item.quantity) + " " + item.unit,
                () -> editUsed(item)),
            Ui.match());
      body.addView(
          Ui.outline(
              this,
              "Chọn lô đã dùng",
              () -> {
                Recipe recipe = (Recipe) model.selections.get("recipe");
                Pickers.show(
                    this,
                    "Lô trong tủ của bạn",
                    q -> client.api().fridge(null, null),
                    item ->
                        item.name
                            + " · "
                            + (item.quantity == null ? "" : Validation.number(item.quantity))
                            + " "
                            + item.unit
                            + ("EXPIRED".equals(item.expiryStatus) ? " · ĐÃ HẾT HẠN" : ""),
                    item -> {
                      boolean allowed = false;
                      if (recipe != null && recipe.ingredients != null)
                        for (Ingredient ingredient : recipe.ingredients)
                          if (ingredient.ingredientKey() == item.ingredientKey()) allowed = true;
                      if (!allowed
                          || "EXPIRED".equals(item.expiryStatus)
                          || item.quantity == null
                          || item.quantity <= 0) {
                        showError(
                            "Chọn lô còn hạn, còn số lượng và thuộc nguyên liệu của công thức.");
                        return;
                      }
                      for (Used existing : used())
                        if (existing.fridgeItemId == item.id) {
                          editUsed(existing);
                          return;
                        }
                      Used draft = new Used();
                      draft.fridgeItemId = item.id;
                      draft.name = item.name;
                      draft.unit = item.unit;
                      draft.quantity = item.quantity;
                      draft.available = item.quantity;
                      editUsed(draft);
                    });
              }),
          Ui.match());
    } else
      body.addView(
          Ui.text(
              this,
              "Tự trừ lô gần hết hạn trước, không lấy đồ hết hạn. Nếu không đủ hoặc không thể trừ"
                  + " chính xác theo đơn vị lô, hệ thống sẽ từ chối toàn bộ.",
              14,
              false));
    body.addView(
        Ui.outline(
            this,
            "Kiểm tra lịch sử nếu lần gửi trước bị gián đoạn",
            () -> ScreenNavigation.open(this, "history")),
        Ui.match());
  }

  private void editUsed(Used item) {
    LinearLayout layout = Ui.column(this);
    layout.setPadding(24, 8, 24, 8);
    Ui.Field quantity =
        Ui.field(layout, "Lượng đã dùng (" + item.unit + ")", decimal())
            .value(Validation.number(item.quantity));
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(item.name)
            .setView(layout)
            .setNegativeButton("Hủy", null)
            .setNeutralButton(
                "Bỏ lô",
                (d, w) -> {
                  used().remove(item);
                  render();
                })
            .setPositiveButton("Chọn", null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        double value = Validation.quantity(quantity.value(), false);
                        if (value > item.available)
                          throw new IllegalArgumentException(
                              "Lượng dùng không được lớn hơn tồn kho");
                        item.quantity = value;
                        if (!used().contains(item)) used().add(item);
                        dialog.dismiss();
                        render();
                      } catch (IllegalArgumentException error) {
                        quantity.layout.setError(error.getMessage());
                      }
                    }));
    dialog.show();
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      if (model.recordId <= 0) throw new IllegalArgumentException("Chưa chọn công thức");
      b.addProperty("recipeId", model.recordId);
      b.addProperty("servings", Validation.integer(text("servings"), 1, 100, "Số phần"));
      nullable(b, "note", optional("note"));
      if (Boolean.parseBoolean(text("manual"))) {
        if (used().isEmpty())
          throw new IllegalArgumentException("Chọn ít nhất một lô thực tế đã dùng");
        JsonArray values = new JsonArray();
        for (Used item : used()) {
          JsonObject row = new JsonObject();
          row.addProperty("fridgeItemId", item.fridgeItemId);
          row.addProperty("quantity", item.quantity);
          values.add(row);
        }
        b.add("consumptions", values);
      }
    }
    if ((model.ids.containsKey("planId"))) b.addProperty("planId", model.ids.get("planId"));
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
        call = client.api().cook(model.key, b);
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
        "servings",
        new Ui.Field(findViewById(R.id.field_servings_layout), findViewById(R.id.field_servings)));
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
