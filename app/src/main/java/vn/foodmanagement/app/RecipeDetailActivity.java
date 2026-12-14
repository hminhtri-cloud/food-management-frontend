package vn.foodmanagement.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.util.Locale;
import retrofit2.Call;

public final class RecipeDetailActivity extends SessionActivity {
  private ScreenModel model;
  private long id;
  private Recipe recipe;
  private LinearLayout root, body;
  private TextView error;
  private ProgressBar progress;
  private int timerMinutes;
  private boolean refreshing, mutating;
  private final ActivityResultLauncher<String> notificationPermission =
      registerForActivityResult(
          new ActivityResultContracts.RequestPermission(),
          granted -> {
            if (granted && timerMinutes > 0) Notifications.timer(this, timerMinutes);
            else
              Toast.makeText(
                      this,
                      "Chưa cấp quyền nên không thể hiện thông báo hết giờ.",
                      Toast.LENGTH_LONG)
                  .show();
          });

  public static void open(Activity activity, long id, int servings) {
    activity.startActivity(
        new Intent(activity, RecipeDetailActivity.class)
            .putExtra("id", id)
            .putExtra("servings", servings));
  }

  public static void openPlan(Activity activity, Plan plan) {
    activity.startActivity(
        new Intent(activity, RecipeDetailActivity.class)
            .putExtra("id", plan.recipeId.longValue())
            .putExtra("servings", plan.servings)
            .putExtra("planId", plan.cookingSessionId == null ? plan.id : 0L));
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    if (!client.session.loggedIn()) return;
    id = getIntent().getLongExtra("id", 0);
    if (id <= 0) {
      Toast.makeText(this, "Thiếu mã công thức", Toast.LENGTH_SHORT).show();
      finish();
      return;
    }
    model = new ViewModelProvider(this).get(ScreenModel.class);
    if (!model.initialized) {
      model.initialized = true;
      model.servings = getIntent().getIntExtra("servings", 1);
    }
    render();
    model
        .<Envelope>slot("recipe")
        .data()
        .observe(
            this,
            result -> {
              refreshing = result.loading;
              if (result.data != null && result.data.recipe != null) recipe = result.data.recipe;
              render();
              if (result.error != null) showError(result.error);
            });
    model
        .<Envelope>slot("mutation")
        .data()
        .observe(
            this,
            result -> {
              mutating = result.loading;
              if (progress != null)
                progress.setVisibility(result.loading || refreshing ? View.VISIBLE : View.GONE);
              if (result.error != null) {
                showError(result.error);
                return;
              }
              if (!result.loading
                  && result.data != null
                  && model.mutationHandled != result.version) {
                model.mutationHandled = result.version;
                String message = model.mutationMessage;
                if (result.data.items != null)
                  message =
                      result.data.items.isEmpty()
                          ? "Không có nhu cầu có định lượng cần thêm"
                          : "Đã thêm " + result.data.items.size() + " mục cần mua";
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  message +=
                      " · "
                          + result.data.warnings.size()
                          + " mục cần xem nguồn/nhập lượng thủ công";
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                app.changed();
              }
            });
    model.observedRevision = app.changes.getValue() == null ? 0 : app.changes.getValue();
    app.changes.observe(
        this,
        revision -> {
          if (model.observedRevision != revision) {
            model.observedRevision = revision;
            load();
          }
        });
    load();
  }

  private void load() {
    model.run("recipe", client.api().recipe(id, model.servings));
  }

  private void perform(Call<Envelope> call, String message) {
    vn.foodmanagement.app.RequestModel.State<Envelope> current =
        model.<Envelope>slot("mutation").value();
    if (current != null && current.loading) return;
    model.mutationMessage = message;
    model.run("mutation", call);
  }

  private void render() {
    int scrollY = 0;
    if (body != null
        && body.getParent() != null
        && body.getParent().getParent() instanceof ScrollView)
      scrollY = ((ScrollView) body.getParent().getParent()).getScrollY();
    root = Ui.screen(this, R.layout.activity_recipe_detail);
    MaterialToolbar bar = Ui.toolbar(this, recipe == null ? "Chi tiết món" : recipe.name, true);
    bar.setNavigationContentDescription("Quay lại");
    bar.setNavigationOnClickListener(v->{
      if(isTaskRoot()){startActivity(new Intent(this,MealsActivity.class));finish();}
      else getOnBackPressedDispatcher().onBackPressed();
    });
    root.addView(bar);
    bar.getMenu()
        .add("Cập nhật")
        .setOnMenuItemClickListener(
            item -> {
              load();
              return true;
            });
    if (recipe != null)
      bar.getMenu()
          .add(recipe.isFavorite ? "♥ Đã lưu" : "♡ Yêu thích")
          .setOnMenuItemClickListener(
              item -> {
                perform(
                    recipe.isFavorite ? client.api().unfavorite(id) : client.api().favorite(id),
                    "Đã cập nhật yêu thích");
                return true;
              });
    body = Ui.form(this, root);
    error = Ui.text(this, "", 14, false);
    error.setTextColor(Ui.color(this, R.color.danger));
    error.setVisibility(View.GONE);
    body.addView(error);
    progress = new ProgressBar(this);
    body.addView(progress);
    progress.setVisibility(recipe == null || refreshing || mutating ? View.VISIBLE : View.GONE);
    if (recipe == null) {
      body.addView(Ui.text(this, "Đang tải công thức…", 18, true));
      body.addView(Ui.outline(this, "Thử lại", this::load));
      return;
    }
    String imageUrl = client.imageUrl(recipe.imageUrl);
    if (imageUrl != null) {
      ImageView image = new ImageView(this);
      image.setScaleType(ImageView.ScaleType.CENTER_CROP);
      image.setContentDescription(recipe.name);
      body.addView(image, new LinearLayout.LayoutParams(-1, Ui.dp(this, 220)));
      Glide.with(this)
          .load(imageUrl)
          .placeholder(R.drawable.ic_meal)
          .error(R.drawable.ic_meal)
          .into(image);
    }
    Ui.space(body, 12);
    body.addView(Ui.text(this, recipe.name, 28, true));
    body.addView(
        Ui.text(
            this,
            vn.foodmanagement.app.DishTypes.label(recipe.dishType)
                + " · "
                + "Khớp "
                + recipe.matchPercentage
                + "% theo loại nguyên liệu",
            15,
            false));
    if (recipe.shouldCookSoon)
      body.addView(Ui.text(this, "Nên nấu sớm · Có nguyên liệu sắp hết hạn", 15, true));
    body.addView(
        Ui.text(
            this,
            refreshing
                ? "Đang kiểm tra lại định lượng…"
                : recipe.canCook
                    ? "✓ Đủ định lượng để ghi nhận nấu tự động"
                    : "UNSPECIFIED".equals(recipe.quantityCheckStatus)
                        ? "Nguồn có lượng nêm theo khẩu vị hoặc chưa ghi chính xác. Ghi nhận nấu"
                            + " bằng lượng thực tế, không tự đoán để trừ kho."
                        : "Chưa đủ lượng hoặc cần kiểm tra độ chia của đơn vị lô",
            16,
            true));
    if (recipe.quantityNotes != null)
      body.addView(Ui.text(this, "Ghi chú nguồn: " + recipe.quantityNotes, 14, false));
    if (Boolean.FALSE.equals(recipe.matchesPreferences)) {
      TextView warning =
          Ui.text(
              this,
              "Món có nguyên liệu trùng danh sách kiêng / dị ứng của bạn. Kiểm tra kỹ trước khi"
                  + " chọn.",
              15,
              true);
      warning.setTextColor(Ui.color(this, R.color.danger));
      body.addView(warning);
    }
    Ui.space(body, 12);
    LinearLayout servings = Ui.row(this);
    servings.addView(
        Ui.outline(
            this,
            "−",
            () -> {
              if (model.servings > 1) {
                model.servings--;
                load();
              }
            }));
    TextView amount = Ui.text(this, model.servings + " phần cơ sở", 17, true);
    amount.setGravity(android.view.Gravity.CENTER);
    servings.addView(amount, new LinearLayout.LayoutParams(0, -2, 1));
    servings.addView(
        Ui.outline(
            this,
            "+",
            () -> {
              if (model.servings < 100) {
                model.servings++;
                load();
              }
            }));
    body.addView(servings);
    body.addView(
        Ui.text(
            this, "Số phần là hệ số nhân định lượng gốc, không tự suy ra số người ăn.", 13, false));
    Ui.space(body, 16);
    body.addView(Ui.text(this, "Nguyên liệu", 21, true));
    if (recipe.ingredients != null)
      for (Ingredient ingredient : recipe.ingredients) {
        double required = (ingredient.quantity == null ? 0 : ingredient.quantity) * model.servings;
        String status =
            Boolean.TRUE.equals(ingredient.quantitySufficient)
                ? "Đủ lượng"
                : Boolean.TRUE.equals(ingredient.available)
                    ? "Có nhưng chưa đủ / chưa quy đổi được"
                    : "Chưa có trong tủ";
        TextView name =
            Ui.text(
                this,
                ingredient.name
                    + " · "
                    + (ingredient.quantity == null
                        ? "Theo nguồn: " + ingredient.measureText
                        : Validation.number(required) + " " + ingredient.unit),
                16,
                true);
        name.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
        body.addView(name);
        String available =
            ingredient.availableQuantity == null
                ? ""
                : " · Có "
                    + Validation.number(ingredient.availableQuantity)
                    + " "
                    + ingredient.unit;
        body.addView(
            Ui.text(
                this,
                status
                    + available
                    + (Boolean.TRUE.equals(ingredient.expiringSoon) ? " · Sắp hết hạn" : "")
                    + (Boolean.TRUE.equals(ingredient.avoided) ? " · Thuộc danh sách kiêng" : ""),
                14,
                false));
      }
    if (recipe.missingQuantities != null && !recipe.missingQuantities.isEmpty()) {
      Ui.space(body, 16);
      body.addView(Ui.text(this, "Cần bổ sung / kiểm tra", 19, true));
      for (Missing missing : recipe.missingQuantities)
        body.addView(
            Ui.text(
                this,
                missing.name
                    + ": "
                    + ("UNSPECIFIED".equals(missing.reason)
                        ? "Cần xác nhận lượng theo nguồn — " + missing.measureText
                        : "PRECISION".equals(missing.reason)
                            ? "Không thể trừ chính xác với đơn vị của lô"
                            : "Thiếu "
                                + Validation.number(missing.missingQuantity)
                                + " "
                                + missing.unit),
                14,
                false));
    }
    Ui.space(body, 20);
    com.google.android.material.button.MaterialButton cook =
        Ui.button(
            this,
            "Ghi nhận đã nấu",
            () -> {
              recipe.servings = model.servings;
              long planId = getIntent().getLongExtra("planId", 0);
              recipe.planId = planId > 0 ? planId : null;
              FormNavigator.open(this, "cook", recipe);
            });
    cook.setEnabled(!refreshing && !mutating);
    body.addView(cook, Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Thêm nguyên liệu thiếu vào danh sách mua",
            () -> {
              JsonObject command = new JsonObject();
              command.addProperty("servings", model.servings);
              perform(client.api().missingShopping(id, command), "Đã đồng bộ danh sách mua");
            }),
        Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Thêm vào thực đơn",
            () -> {
              recipe.servings = model.servings;
              DayPlanActivity.open(this, LocalDate.now().toString(), "DINNER", recipe);
            }),
        Ui.match());
    body.addView(
        Ui.outline(
            this,
            "Xem hướng dẫn nấu",
            () -> {
              try {
                Uri uri = Uri.parse(recipe.sourceUrl);
                if (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme()))
                  throw new IllegalArgumentException();
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
              } catch (Exception e) {
                showError("Link hướng dẫn không hợp lệ hoặc thiết bị chưa có trình duyệt.");
              }
            }),
        Ui.match());
    body.addView(Ui.outline(this, "Đặt / hủy hẹn giờ", this::timer), Ui.match());
    Ui.space(body, 12);
    body.addView(
        Ui.text(
            this,
            "Đánh giá · "
                + (recipe.averageRating == null
                    ? "Chưa có điểm"
                    : String.format(Locale.ROOT, "%.1f/5", recipe.averageRating))
                + " · "
                + recipe.reviewCount
                + " lượt",
            18,
            true));
    body.addView(
        Ui.outline(
            this,
            "Viết / sửa đánh giá của tôi",
            () -> {
              Review review = new Review();
              review.recipeId = id;
              review.rating = 5;
              FormNavigator.open(this, "review", review);
            }),
        Ui.match());
    body.addView(
        Ui.outline(this, "Xem nhận xét", () -> ScreenNavigation.open(this, "reviews", id)),
        Ui.match());
    for(int index=body.getChildCount()-1;index>=0;index--){
      View child=body.getChildAt(index);
      if(child instanceof com.google.android.material.button.MaterialButton&&child!=cook){
        com.google.android.material.button.MaterialButton action=(com.google.android.material.button.MaterialButton)child;
        bar.getMenu().add(action.getText()).setOnMenuItemClickListener(item->{action.performClick();return true;});
        body.removeViewAt(index);
      }
    }
    final int previous = scrollY;
    final LinearLayout renderedBody = body;
    renderedBody.post(
        () -> {
          if (body == renderedBody
              && renderedBody.getParent() != null
              && renderedBody.getParent().getParent() instanceof ScrollView)
            ((ScrollView) renderedBody.getParent().getParent()).scrollTo(0, previous);
        });
  }

  private void timer() {
    LinearLayout layout = Ui.column(this);
    layout.setPadding(24, 8, 24, 8);
    Ui.Field minutes = Ui.field(layout, "Số phút (1–240)", InputType.TYPE_CLASS_NUMBER).value("10");
    long due = getSharedPreferences("cooking_timer", 0).getLong("due", 0);
    if (due > System.currentTimeMillis())
      layout.addView(
          Ui.text(
              this,
              "Còn khoảng "
                  + ((due - System.currentTimeMillis()) / 60000 + 1)
                  + " phút. Hẹn mới sẽ thay thế hẹn hiện tại.",
              14,
              false));
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(this)
            .setTitle("Hẹn giờ nấu ăn")
            .setView(layout)
            .setNeutralButton(
                "Hủy hẹn hiện tại",
                (d, w) -> {
                  Notifications.cancelTimer(this);
                  Toast.makeText(this, "Đã hủy hẹn giờ", Toast.LENGTH_SHORT).show();
                })
            .setNegativeButton("Đóng", null)
            .setPositiveButton("Đặt hẹn", null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        timerMinutes = Validation.integer(minutes.value(), 1, 240, "Số phút");
                        dialog.dismiss();
                        if (android.os.Build.VERSION.SDK_INT >= 33 && !Notifications.allowed(this))
                          notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                        else Notifications.timer(this, timerMinutes);
                      } catch (IllegalArgumentException error) {
                        minutes.layout.setError(error.getMessage());
                      }
                    }));
    dialog.show();
  }

  private void showError(String message) {
    error.setText(message);
    error.setVisibility(View.VISIBLE);
  }
}
