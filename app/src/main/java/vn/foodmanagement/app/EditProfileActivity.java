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
import com.google.gson.Gson;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;

/** Owns this screen's XML bindings, validation and API submission. */
public final class EditProfileActivity extends SessionActivity {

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
      User user = raw == null ? null : gson.fromJson(raw, User.class);
      if (user != null) {
        put("fullName", user.fullName);
        put("imageUrl", user.avatarUrl);
        put("originalImageUrl", user.avatarUrl);
        put("email", user.email);
        put("phone", user.phone);
      } else model.ready = false;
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
                if ((result.data.user != null)) {
                  put("fullName", result.data.user.fullName);
                  put("imageUrl", result.data.user.avatarUrl);
                  put("originalImageUrl", result.data.user.avatarUrl);
                }
                model.ready = true;
                render();
              }
            });
  }

  private void loadSeed() {
    model.run("seed", client.api().profile());
  }

  private void render() {
    controls.clear();
    setContentView(R.layout.activity_edit_profile);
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
      field("fullName", "Họ và tên", InputType.TYPE_CLASS_TEXT);
      imageFields();
    }
    save.setText("Lưu thay đổi");
    busy(false);
  }

  private String title() {

    return "Hồ sơ cá nhân";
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

  private JsonObject command() {
    JsonObject b = new JsonObject();
    {
      b.addProperty("fullName", Validation.required(text("fullName"), "họ tên"));
      nullable(b, "avatarUrl", optional("imageUrl"));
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
        call = client.api().profile(b);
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
        "fullName",
        new Ui.Field(findViewById(R.id.field_fullName_layout), findViewById(R.id.field_fullName)));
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
