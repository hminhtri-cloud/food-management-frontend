package vn.foodmanagement.app;

import android.net.Uri;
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class EditRecipeActivity extends SessionActivity {

  private FormModel model;

  private final Map<String, Ui.Field> boundFields = new java.util.LinkedHashMap<>();
  private final Gson gson = new Gson();
  private LinearLayout root, body;
  private TextView error;
  private ProgressBar progress;
  private MaterialButton save;
  private final List<View> controls = new ArrayList<>();
  private final ActivityResultLauncher<String[]> photo =
      registerForActivityResult(
          new ActivityResultContracts.OpenDocument(),
          uri -> {
            if (uri != null) upload(uri);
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
                cleanupOldImage();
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
    model
        .<Envelope>slot("upload")
        .data()
        .observe(
            this,
            result -> {
              busy(result.loading);
              if (result.error != null) {
                showError(result.error);
                return;
              }
              if (!result.loading
                  && result.data != null
                  && result.data.image != null
                  && model.uploadHandled != result.version) {
                model.uploadHandled = result.version;
                model.fields.put("imageUrl", result.data.image.url);
                render();
                Toast.makeText(this, "Ảnh đã tải lên. Bấm Lưu để áp dụng.", Toast.LENGTH_SHORT)
                    .show();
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
    String raw = getIntent().getStringExtra("value");
    {
      Recipe recipe = raw == null ? null : gson.fromJson(raw, Recipe.class);
      if (recipe != null) {
        model.recordId = recipe.id;
        model.ready = false;
      }
    }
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
                if ((result.data.recipe != null)) {
                  Recipe recipe = result.data.recipe;
                  put("name", recipe.name);
                  put("cuisine", recipe.cuisine);
                  put("quantityNotes", recipe.quantityNotes);
                  put("dishType", recipe.dishType);
                  put("slug", recipe.slug);
                  put("imageUrl", recipe.imageUrl);
                  put("originalImageUrl", recipe.imageUrl);
                  put("sourceUrl", recipe.sourceUrl);
                  model.ids.put("regionId", recipe.regionId);
                  List<Ingredient> ingredients = new ArrayList<>();
                  if (recipe.ingredients != null) ingredients.addAll(recipe.ingredients);
                  model.selections.put("recipeIngredients", ingredients);
                }
                model.ready = true;
                render();
              }
            });
  }

  private void loadSeed() {
    model.run("seed", client.api().adminRecipe(model.recordId));
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_edit_recipe);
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
      adminRecipeFields();
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private String title() {

    return "Biên tập công thức";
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

  private void imageFields() {
    body.addView(
        Ui.text(
            this,
            text("imageUrl").isEmpty()
                ? "Chưa chọn ảnh"
                : "Đã có ảnh. Ảnh mới sẽ áp dụng sau khi lưu.",
            14,
            false));
    if (!text("imageUrl").isEmpty()) {
      android.widget.ImageView image = new android.widget.ImageView(this);
      image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
      image.setContentDescription("Ảnh đã chọn");
      body.addView(image, new LinearLayout.LayoutParams(-1, Ui.dp(this, 180)));
      com.bumptech.glide.Glide.with(this)
          .load(client.imageUrl(text("imageUrl")))
          .placeholder(R.drawable.ic_meal)
          .error(R.drawable.ic_meal)
          .into(image);
    }
    body.addView(
        Ui.outline(
            this,
            "Chọn ảnh từ thiết bị (tối đa 5 MB)",
            () -> photo.launch(new String[] {"image/jpeg", "image/png", "image/webp"})),
        Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Gỡ ảnh hiện tại",
            () -> {
              model.fields.put("imageUrl", "");
              render();
            }),
        Ui.match());
  }

  @SuppressWarnings("unchecked")
  private List<Ingredient> recipeIngredients() {
    return (List<Ingredient>)
        model.selections.computeIfAbsent("recipeIngredients", key -> new ArrayList<Ingredient>());
  }

  private void adminRecipeFields() {
    if (text("cuisine").isEmpty()) put("cuisine", "VIETNAMESE");
    choice(
        "cuisine",
        "Ẩm thực",
        new String[] {"Món Việt", "Món nước ngoài"},
        new String[] {"VIETNAMESE", "INTERNATIONAL"});
    if (text("dishType").isEmpty()) put("dishType", "OTHER");
    choice(
        "dishType",
        "Loại món",
        vn.foodmanagement.app.DishTypes.LABELS,
        vn.foodmanagement.app.DishTypes.CODES);
    field("name", "Tên món", InputType.TYPE_CLASS_TEXT);
    field("slug", "Slug (tự tạo nếu để trống)", InputType.TYPE_CLASS_TEXT)
        .help("Chữ thường không dấu, số và dấu gạch ngang.");
    body.addView(
        Ui.outline(
            this,
            text("regionName").isEmpty() ? "Chọn / đổi vùng miền" : text("regionName"),
            () ->
                Pickers.showPaged(
                    this,
                    "Vùng miền",
                    (q, page) -> client.api().adminNames("regions", q, page, 100),
                    item -> item.name,
                    item -> {
                      model.ids.put("regionId", item.id);
                      model.fields.put("regionName", item.name);
                      render();
                    })),
        Ui.match());
    field(
        "sourceUrl",
        "Link bài hướng dẫn HTTP/HTTPS",
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    imageFields();
    Ui.space(body, 12);
    body.addView(Ui.text(this, "Nguyên liệu cho một mẻ cơ sở", 19, true));
    field("quantityNotes", "Ghi chú định lượng nguồn (không bắt buộc)", multi());
    for (Ingredient item : new ArrayList<>(recipeIngredients()))
      body.addView(
          Ui.outline(
              this,
              item.name
                  + " · "
                  + (item.quantity == null
                      ? "Theo nguồn: " + item.measureText
                      : Validation.number(item.quantity) + " " + item.unit),
              () -> editRecipeIngredient(item)),
          Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Thêm nguyên liệu công thức",
            () ->
                Pickers.showPaged(
                    this,
                    "Nguyên liệu chuẩn",
                    (q, page) -> client.api().adminIngredients(q, page, 100),
                    item -> item.name,
                    item -> {
                      Ingredient draft = new Ingredient();
                      draft.ingredientId = item.id;
                      draft.name = item.name;
                      draft.unit = item.defaultUnit == null ? "g" : item.defaultUnit;
                      draft.quantity = 1d;
                      for (Ingredient existing : recipeIngredients())
                        if (existing.ingredientKey() == item.id) {
                          editRecipeIngredient(existing);
                          return;
                        }
                      editRecipeIngredient(draft);
                    })),
        Ui.match());
  }

  private void editRecipeIngredient(Ingredient ingredient) {
    LinearLayout layout = Ui.column(this);
    layout.setPadding(24, 8, 24, 8);
    Ui.Field quantity =
        Ui.field(layout, "Số lượng", decimal())
            .value(ingredient.quantity == null ? "" : Validation.number(ingredient.quantity));
    if (ingredient.measureText != null)
      quantity.help(
          "Nguồn: " + ingredient.measureText + ". Để trống nếu chưa xác định được lượng.");
    Ui.Field unit = Ui.field(layout, "Đơn vị", InputType.TYPE_CLASS_TEXT).value(ingredient.unit);
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle(ingredient.name)
            .setView(layout)
            .setNegativeButton("Hủy", null)
            .setNeutralButton(
                "Bỏ nguyên liệu",
                (d, w) -> {
                  recipeIngredients().remove(ingredient);
                  render();
                })
            .setPositiveButton("Lưu", null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        ingredient.quantity =
                            quantity.value().trim().isEmpty() && ingredient.measureText != null
                                ? null
                                : Validation.quantity(quantity.value(), false);
                        ingredient.unit = Validation.required(unit.value(), "đơn vị");
                        if (!recipeIngredients().contains(ingredient))
                          recipeIngredients().add(ingredient);
                        dialog.dismiss();
                        render();
                      } catch (IllegalArgumentException error) {
                        quantity.layout.setError(error.getMessage());
                      }
                    }));
    dialog.show();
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
      b.addProperty("name", Validation.required(text("name"), "tên món"));
      String slug = text("slug").trim();
      if (slug.isEmpty())
        slug =
            Normalizer.normalize(text("name"), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
      if (!slug.matches("[a-z0-9]+(-[a-z0-9]+)*") || slug.length() > 150)
        throw new IllegalArgumentException(
            "Slug cần chữ thường không dấu, số và gạch ngang, tối đa 150 ký tự");
      b.addProperty("slug", slug);
      b.addProperty("regionId", selected("regionId", "vùng miền"));
      String source = Validation.required(text("sourceUrl"), "link hướng dẫn");
      try {
        URI uri = URI.create(source);
        if (!Arrays.asList("http", "https").contains(uri.getScheme()) || uri.getHost() == null)
          throw new IllegalArgumentException();
      } catch (Exception error) {
        throw new IllegalArgumentException("Link hướng dẫn cần HTTP/HTTPS hợp lệ");
      }
      b.addProperty("sourceUrl", source);
      nullable(b, "imageUrl", optional("imageUrl"));
      if (recipeIngredients().isEmpty())
        throw new IllegalArgumentException("Công thức cần ít nhất một nguyên liệu");
      JsonArray values = new JsonArray();
      for (Ingredient ingredient : recipeIngredients()) {
        JsonObject row = new JsonObject();
        row.addProperty("ingredientId", ingredient.ingredientKey());
        row.addProperty("quantity", ingredient.quantity);
        row.addProperty("unit", ingredient.unit);
        values.add(row);
      }
      b.add("ingredients", values);
    }
    {
      b.addProperty("dishType", text("dishType"));
      b.addProperty("cuisine", text("cuisine"));
      nullable(b, "quantityNotes", optional("quantityNotes"));
      com.google.gson.JsonArray rows = b.getAsJsonArray("ingredients");
      for (int i = 0; i < recipeIngredients().size(); i++)
        if (recipeIngredients().get(i).measureText != null)
          rows.get(i)
              .getAsJsonObject()
              .addProperty("measureText", recipeIngredients().get(i).measureText);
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
        call =
            model.recordId == 0
                ? client.api().addRecipe(b)
                : client.api().editRecipe(model.recordId, b);
      }
      model.run("save", call);
    } catch (IllegalArgumentException error) {
      showError(error.getMessage());
    }
  }

  private void upload(Uri uri) {
    // ContentResolver streams are read off the UI thread; no raw file paths or broad storage
    // permissions.
    model.readingImage = true;
    busy(true);
    android.content.ContentResolver resolver = getApplicationContext().getContentResolver();
    new Thread(
            () -> {
              try (InputStream stream = resolver.openInputStream(uri);
                  ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                if (stream == null) throw new IllegalArgumentException("Không thể đọc ảnh");
                byte[] buffer = new byte[8192];
                int count, total = 0;
                while ((count = stream.read(buffer)) != -1) {
                  total += count;
                  if (total > 5 * 1024 * 1024)
                    throw new IllegalArgumentException("Ảnh tối đa 5 MB");
                  out.write(buffer, 0, count);
                }
                byte[] bytes = out.toByteArray();
                MultipartBody.Part part =
                    MultipartBody.Part.createFormData(
                        "image",
                        "upload.jpg",
                        RequestBody.create(bytes, MediaType.get("application/octet-stream")));
                runOnUiThread(
                    () -> {
                      model.readingImage = false;
                      model.run("upload", client.api().upload(part));
                    });
              } catch (Exception error) {
                runOnUiThread(
                    () -> {
                      model.readingImage = false;
                      if (!isFinishing() && !isDestroyed()) {
                        busy(false);
                        showError(error.getMessage());
                      }
                    });
              }
            },
            "image-reader")
        .start();
  }

  private boolean running(String key) {
    vn.foodmanagement.app.RequestModel.State<Envelope> state = model.<Envelope>slot(key).value();
    return state != null && state.loading;
  }

  private void cleanupOldImage() {
    String old = text("originalImageUrl");
    if (old.equals(text("imageUrl"))) return;
    java.util.regex.Matcher match =
        java.util.regex.Pattern.compile(
                "/uploads/([a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12})$",
                java.util.regex.Pattern.CASE_INSENSITIVE)
            .matcher(old);
    if (match.find())
      client
          .api()
          .deleteImage(match.group(1))
          .enqueue(
              new retrofit2.Callback<Envelope>() {
                public void onResponse(
                    Call<Envelope> call, retrofit2.Response<Envelope> response) {}

                public void onFailure(Call<Envelope> call, Throwable error) {}
              });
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
        "name", new Ui.Field(findViewById(R.id.field_name_layout), findViewById(R.id.field_name)));
    boundFields.put(
        "slug", new Ui.Field(findViewById(R.id.field_slug_layout), findViewById(R.id.field_slug)));
    boundFields.put(
        "sourceUrl",
        new Ui.Field(
            findViewById(R.id.field_sourceUrl_layout), findViewById(R.id.field_sourceUrl)));
    boundFields.put(
        "quantityNotes",
        new Ui.Field(
            findViewById(R.id.field_quantityNotes_layout), findViewById(R.id.field_quantityNotes)));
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
