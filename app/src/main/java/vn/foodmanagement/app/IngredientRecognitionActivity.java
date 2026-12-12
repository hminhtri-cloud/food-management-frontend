package vn.foodmanagement.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** AI suggestions are always reviewed by the user before a fridge write. */
public final class IngredientRecognitionActivity extends SessionActivity {
  private LinearLayout body;
  private TextView error;
  private ProgressBar progress;
  private MaterialButton choose, add;
  private final List<Choice> choices = new ArrayList<>();
  private final ActivityResultLauncher<String[]> photo =
      registerForActivityResult(
          new ActivityResultContracts.OpenDocument(),
          uri -> {
            if (uri != null) recognize(uri);
          });

  private static final class Choice {
    final RecognitionItem item;
    final CheckBox checked;
    final Ui.Field quantity, unit;

    Choice(RecognitionItem item, CheckBox checked, Ui.Field quantity, Ui.Field unit) {
      this.item = item;
      this.checked = checked;
      this.quantity = quantity;
      this.unit = unit;
    }
  }

  public static void open(Activity activity) {
    activity.startActivity(new Intent(activity, IngredientRecognitionActivity.class));
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (!client.session.loggedIn()) return;
    render();
  }

  private void render() {
    LinearLayout root = Ui.column(this);
    Ui.insets(root);
    setContentView(root);
    root.addView(Ui.toolbar(this, "Nhận diện nguyên liệu", true));
    body = Ui.form(this, root);
    error = Ui.text(this, "", 14, false);
    error.setTextColor(Ui.color(this, R.color.danger));
    error.setVisibility(View.GONE);
    body.addView(error);
    body.addView(
        Ui.text(
            this,
            "Chụp hoặc chọn ảnh nguyên liệu. AI chỉ đề xuất; ứng dụng không tự thêm gì vào tủ nếu"
                + " anh chưa xác nhận lượng.",
            16,
            false));
    choose =
        Ui.button(
            this,
            "Chọn ảnh nguyên liệu",
            () -> photo.launch(new String[] {"image/jpeg", "image/png", "image/webp"}));
    body.addView(choose, Ui.match());
    progress = new ProgressBar(this);
    progress.setVisibility(View.GONE);
    body.addView(progress);
    add = Ui.button(this, "Thêm các mục đã chọn vào tủ", this::addSelected);
    add.setVisibility(View.GONE);
    body.addView(add, Ui.match());
  }

  private void recognize(Uri uri) {
    setBusy(true);
    error.setVisibility(View.GONE);
    choices.clear();
    new Thread(
            () -> {
              try (InputStream stream = getContentResolver().openInputStream(uri);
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
                        "ingredients.jpg",
                        RequestBody.create(bytes, MediaType.get("application/octet-stream")));
                runOnUiThread(
                    () ->
                        client
                            .api()
                            .recognizeIngredients(part)
                            .enqueue(
                                new Callback<RecognitionEnvelope>() {
                                  public void onResponse(
                                      Call<RecognitionEnvelope> call,
                                      Response<RecognitionEnvelope> response) {
                                    setBusy(false);
                                    if (!response.isSuccessful()
                                        || response.body() == null
                                        || response.body().recognition == null) {
                                      showError(
                                          response.code() == 503
                                              ? "AI chưa được cấu hình hoặc đang tạm thời không sẵn"
                                                  + " sàng"
                                              : "Không đọc được kết quả nhận diện");
                                      return;
                                    }
                                    showResults(response.body().recognition);
                                  }

                                  public void onFailure(
                                      Call<RecognitionEnvelope> call, Throwable throwable) {
                                    setBusy(false);
                                    showError(
                                        "Kết nối AI bị gián đoạn. Ảnh chưa được thêm vào tủ.");
                                  }
                                }));
              } catch (Exception exception) {
                runOnUiThread(
                    () -> {
                      setBusy(false);
                      showError(
                          exception.getMessage() == null
                              ? "Không thể đọc ảnh"
                              : exception.getMessage());
                    });
              }
            },
            "ingredient-image-reader")
        .start();
  }

  private void showResults(Recognition recognition) {
    body.removeViews(3, body.getChildCount() - 3);
    choices.clear();
    List<RecognitionItem> items = recognition.items == null ? new ArrayList<>() : recognition.items;
    int matched = 0;
    for (RecognitionItem item : items) {
      if (item.ingredientId == null) continue;
      matched++;
      CheckBox box = new CheckBox(this);
      box.setText(
          item.ingredientName
              + " · độ tin cậy "
              + Math.round((item.confidence == null ? 0 : item.confidence) * 100)
              + "%");
      box.setTextSize(16);
      box.setChecked(true);
      body.addView(box);
      Ui.Field quantity =
          Ui.field(
              body,
              "Số lượng (bắt buộc)",
              InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
      if (item.quantity != null) quantity.value(Validation.number(item.quantity));
      Ui.Field unit =
          Ui.field(body, "Đơn vị", InputType.TYPE_CLASS_TEXT)
              .value(item.unit == null ? "" : item.unit);
      if (item.quantityNote != null && !item.quantityNote.isEmpty())
        body.addView(
            Ui.text(
                this, "Nguồn ảnh ghi: " + item.quantityNote + ". Hãy kiểm tra lại.", 13, false));
      choices.add(new Choice(item, box, quantity, unit));
    }
    if (items.size() == 0)
      body.addView(
          Ui.text(
              this,
              "Không nhận diện được nguyên liệu rõ ràng. Hãy thử ảnh sáng hơn và chụp gần hơn.",
              16,
              false));
    if (matched == 0 && items.size() > 0)
      body.addView(
          Ui.text(
              this,
              "AI thấy nguyên liệu nhưng chưa khớp danh mục chuẩn. Hãy thêm thủ công từ màn Tủ"
                  + " lạnh.",
              16,
              false));
    add.setVisibility(matched > 0 ? View.VISIBLE : View.GONE);
    body.addView(add);
    Ui.space(body, 16);
    body.addView(
        Ui.outline(
            this,
            "Chọn ảnh khác",
            () -> photo.launch(new String[] {"image/jpeg", "image/png", "image/webp"})),
        Ui.match());
  }

  private void addSelected() {
    List<JsonBody> selected = new ArrayList<>();
    try {
      for (Choice choice : choices)
        if (choice.checked.isChecked()) {
          if (choice.quantity.value().trim().isEmpty())
            throw new IllegalArgumentException("Nhập lượng cho " + choice.item.ingredientName);
          double amount = Validation.quantity(choice.quantity.value(), false);
          String unit = Validation.required(choice.unit.value(), "đơn vị");
          JsonBody.add(selected, choice.item.ingredientId, amount, unit);
        }
    } catch (IllegalArgumentException exception) {
      showError(exception.getMessage());
      return;
    }
    if (selected.isEmpty()) {
      showError("Chọn ít nhất một nguyên liệu");
      return;
    }
    setBusy(true);
    AtomicInteger left = new AtomicInteger(selected.size());
    AtomicInteger failed = new AtomicInteger();
    for (JsonBody value : selected) {
      client
          .api()
          .addFridge(value.body)
          .enqueue(
              new Callback<Envelope>() {
                public void onResponse(Call<Envelope> call, Response<Envelope> response) {
                  if (!response.isSuccessful()) failed.incrementAndGet();
                  finishBatch(left, failed);
                }

                public void onFailure(Call<Envelope> call, Throwable error) {
                  failed.incrementAndGet();
                  finishBatch(left, failed);
                }
              });
    }
  }

  private void finishBatch(AtomicInteger left, AtomicInteger failed) {
    if (left.decrementAndGet() != 0) return;
    runOnUiThread(
        () -> {
          setBusy(false);
          if (failed.get() > 0)
            showError("Có " + failed.get() + " nguyên liệu chưa thêm được; kiểm tra lại tủ lạnh.");
          else {
            new MaterialAlertDialogBuilder(this)
                .setTitle("Đã thêm vào tủ lạnh")
                .setMessage("Các nguyên liệu đã xác nhận được lưu với lượng anh nhập.")
                .setPositiveButton(
                    "Mở tủ lạnh",
                    (d, w) -> {
                      ScreenNavigation.open(this, "fridge");
                      finish();
                    })
                .setNegativeButton("Đóng", (d, w) -> finish())
                .show();
          }
        });
  }

  private void setBusy(boolean busy) {
    if (progress != null) progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    if (choose != null) choose.setEnabled(!busy);
    if (add != null) add.setEnabled(!busy);
  }

  private void showError(String message) {
    error.setText(message);
    error.setVisibility(View.VISIBLE);
  }

  private static final class JsonBody {
    final com.google.gson.JsonObject body;

    JsonBody(com.google.gson.JsonObject body) {
      this.body = body;
    }

    static void add(List<JsonBody> values, Long id, double quantity, String unit) {
      com.google.gson.JsonObject body = new com.google.gson.JsonObject();
      body.addProperty("ingredientId", id);
      body.addProperty("quantity", quantity);
      body.addProperty("unit", unit);
      body.add("expiresAt", com.google.gson.JsonNull.INSTANCE);
      values.add(new JsonBody(body));
    }
  }
}
