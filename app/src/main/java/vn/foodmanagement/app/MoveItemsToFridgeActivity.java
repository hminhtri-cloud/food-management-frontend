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
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class MoveItemsToFridgeActivity extends SessionActivity {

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
        .<Page<Shopping>>slot("bulkSeed")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              if (result.error != null) {
                showError(result.error);
                return;
              }
              if (!result.loading && result.data != null && model.bulkHandled != result.version) {
                model.bulkHandled = result.version;
                List<Shopping> items = bulkItems();
                for (Shopping item : result.data.values()) {
                  boolean known = false;
                  for (Shopping existing : items) if (existing.id == item.id) known = true;
                  if (!known) items.add(item);
                  put("selected:" + item.id, String.valueOf(item.purchased));
                  put("quantity:" + item.id, Validation.number(item.quantity));
                }
                model.bulkPage = result.data.pagination == null ? 1 : result.data.pagination.page;
                model.bulkPages =
                    result.data.pagination == null ? 1 : result.data.pagination.totalPages;
                model.ready = true;
                render();
              }
            });
  }

  private void loadSeed() {
    model.run("bulkSeed", client.api().shopping("OPEN", "", model.bulkPage + 1, 100));
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_move_items_to_fridge);
    root = findViewById(R.id.screen_root);
    Ui.insets(root);
    com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.setTitle("Đưa đồ mua vào tủ");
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
      bulkFields();
    }
    save.setText("Chuyển các mục đã chọn");
    busy(false);
  }

  private int decimal() {
    return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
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

  private long selected(String key, String label) {
    Long id = model.ids.get(key);
    if (id == null || id <= 0)
      throw new IllegalArgumentException("Vui lòng chọn " + label + " từ danh mục");
    return id;
  }

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      JsonArray entries = new JsonArray();
      for (Shopping item : bulkItems())
        if (Boolean.parseBoolean(text("selected:" + item.id))) {
          JsonObject value = new JsonObject();
          value.addProperty("id", item.id);
          value.addProperty("quantity", Validation.quantity(text("quantity:" + item.id), false));
          nullable(value, "expiresAt", Validation.date(text("expires:" + item.id), true));
          entries.add(value);
        }
      if (entries.isEmpty() || entries.size() > 100)
        throw new IllegalArgumentException("Chọn từ 1 đến 100 mục để chuyển");
      b.add("items", entries);
    }
    return b;
  }

  @SuppressWarnings("unchecked")
  private List<Shopping> bulkItems() {
    return (List<Shopping>)
        model.selections.computeIfAbsent("bulkItems", key -> new ArrayList<Shopping>());
  }

  private void bulkFields() {
    body.addView(
        Ui.text(
            this,
            "Chọn các mục cần chuyển. Mục đã mua được chọn sẵn; kiểm tra lượng thực tế và hạn dùng"
                + " riêng của từng mục. Tất cả được lưu cùng một lần, gửi lại không chuyển trùng.",
            15,
            false));
    LinearLayout actions = Ui.row(this);
    for (boolean selected : new boolean[] {true, false})
      actions.addView(
          Ui.outline(
              this,
              selected ? "Chọn tất cả" : "Bỏ chọn",
              () -> {
                for (Shopping item : bulkItems())
                  model.fields.put("selected:" + item.id, String.valueOf(selected));
                render();
              }),
          new LinearLayout.LayoutParams(0, -2, 1));
    body.addView(actions);
    if (bulkItems().isEmpty())
      body.addView(
          Ui.text(
              this, "Không có mục chưa chuyển vào tủ. Thêm vào danh sách mua trước.", 16, true));
    for (Shopping item : bulkItems()) {
      MaterialCheckBox select = new MaterialCheckBox(this);
      select.setText(
          item.name
              + " · "
              + Validation.number(item.quantity)
              + " "
              + item.unit
              + (item.purchased ? " · Đã mua" : " · Chưa mua"));
      select.setChecked(Boolean.parseBoolean(text("selected:" + item.id)));
      select.setOnCheckedChangeListener(
          (button, on) -> {
            model.fields.put("selected:" + item.id, String.valueOf(on));
            render();
          });
      body.addView(select);
      if (select.isChecked()) {
        field("quantity:" + item.id, "Lượng thực tế (" + item.unit + ")", decimal());
        date("expires:" + item.id, "Hạn dùng · " + item.name, true);
      }
    }
    if (model.bulkPage < model.bulkPages)
      body.addView(Ui.outline(this, "Tải thêm mục mua", this::loadSeed), Ui.match());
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
        model.run("save", client.api().moveMany(b));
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
