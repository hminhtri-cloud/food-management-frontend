package vn.foodmanagement.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import retrofit2.Call;

public final class PlanweekActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "plans";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

  private AppCompatActivity activity() {
    return (AppCompatActivity) PlanweekActivity.this;
  }

  private ApiService api() {
    return client.api();
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    app = (FoodApp) getApplication();
    client = app.client();
    if (!client.session.loggedIn()) return;
    entityId = getIntent().getLongExtra("id", 0);
    setContentView(R.layout.activity_plan_week);
    Ui.insets(findViewById(R.id.screen_root));
    model = new ViewModelProvider(this).get(ScreenModel.class);
    searchHandler = new Handler(Looper.getMainLooper());
    LinearLayout root = findViewById(R.id.screen_actions);
    MaterialButton auto=Ui.button(this,"Bếp xếp thực đơn",()->startActivity(new Intent(this,RandomPlanActivity.class)));
    auto.setIconResource(R.drawable.ic_plan);LinearLayout.LayoutParams autoParams=Ui.match();autoParams.setMargins(Ui.dp(this,16),0,Ui.dp(this,16),Ui.dp(this,4));root.addView(auto,autoParams);
    MaterialToolbar toolbar = findViewById(R.id.toolbar);
    toolbar.setTitle(extraTitle());
    toolbar.setNavigationIcon(R.drawable.ic_back);
    toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    toolbar
        .getMenu()
        .add("Cập nhật")
        .setOnMenuItemClickListener(
            item -> {
              load(1);
              return true;
            });
    if ((!client.session.admin()))
      toolbar
          .getMenu()
          .add("Mua sắm")
          .setOnMenuItemClickListener(
              item -> {
                ScreenNavigation.open(PlanweekActivity.this, "shopping");
                return true;
              });
    String form = null;
    if (form != null)
      toolbar
          .getMenu()
          .add("Thêm")
          .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM)
          .setOnMenuItemClickListener(
              item -> {
                FormNavigator.open(PlanweekActivity.this, form, null);
                return true;
              });
    {
      toolbar
          .getMenu()
          .add("Soạn ngày")
          .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM)
          .setOnMenuItemClickListener(
              item -> {
                DayPlanActivity.open(PlanweekActivity.this, LocalDate.now().toString(), "LUNCH");
                return true;
              });
      LinearLayout weeks = Ui.row(PlanweekActivity.this);
      weeks.addView(
          Ui.outline(PlanweekActivity.this, "‹ Tuần trước", () -> week(-7)),
          new LinearLayout.LayoutParams(0, -2, 1));
      weeks.addView(
          Ui.outline(PlanweekActivity.this, "Tuần sau ›", () -> week(7)),
          new LinearLayout.LayoutParams(0, -2, 1));
      root.addView(weeks);
      toolbar
          .getMenu()
          .add("Gom danh sách mua")
          .setOnMenuItemClickListener(
              item -> {
                JsonObject body = new JsonObject();
                body.addProperty("from", model.from);
                body.addProperty("to", model.to);
                perform(api().planShopping(body), "Đã đồng bộ nhu cầu mua cho tuần này");
                return true;
              });
      toolbar
          .getMenu()
          .add("Tuần hiện tại")
          .setOnMenuItemClickListener(
              item -> {
                model.from = LocalDate.now().with(java.time.DayOfWeek.MONDAY).toString();
                model.to = LocalDate.parse(model.from).plusDays(6).toString();
                load(1);
                return true;
              });
      toolbar
          .getMenu()
          .add("Chọn ngày")
          .setOnMenuItemClickListener(
              item -> {
                LinearLayout content = Ui.column(PlanweekActivity.this);
                Ui.Field day =
                    Ui.date(content, "Một ngày trong tuần", model.from, false, activity());
                new MaterialAlertDialogBuilder(PlanweekActivity.this)
                    .setTitle("Chuyển đến tuần")
                    .setView(content)
                    .setNegativeButton("Hủy", null)
                    .setPositiveButton(
                        "Mở",
                        (d, w) -> {
                          model.from =
                              LocalDate.parse(day.value())
                                  .with(java.time.DayOfWeek.MONDAY)
                                  .toString();
                          model.to = LocalDate.parse(model.from).plusDays(6).toString();
                          load(1);
                        })
                    .show();
                return true;
              });
    }
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(Ui.dp(PlanweekActivity.this, 20), 0, Ui.dp(PlanweekActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(PlanweekActivity.this, 52));
      search.addTextChangedListener(
          new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(Editable s) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {
              model.query = s.toString().trim();
              searchHandler.removeCallbacksAndMessages(null);
              searchHandler.postDelayed(() -> load(1), 350);
            }
          });
    }
    banner = findViewById(R.id.tvError);
    progress = findViewById(R.id.progressBar);
    empty = findViewById(R.id.tvEmpty);
    retry = findViewById(R.id.btnRetry);
    retry.setOnClickListener(v -> load(model.requestedPage));
    swipe = findViewById(R.id.swipeRefresh);
    RecyclerView list = findViewById(R.id.rvItems);
    adapter = new RowsAdapter();
    int widthDp = getResources().getConfiguration().screenWidthDp;
    boolean statsGrid = false;
    boolean recipeGrid = false;
    if (statsGrid || recipeGrid) {
      androidx.recyclerview.widget.GridLayoutManager grid =
          new androidx.recyclerview.widget.GridLayoutManager(PlanweekActivity.this, 2);
      grid.setSpanSizeLookup(
          new androidx.recyclerview.widget.GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
              if (position >= adapter.getCurrentList().size()) return 2;
              String key = adapter.getCurrentList().get(position).key;
              if (statsGrid) return key.equals("period") || key.startsWith("rank:") ? 2 : 1;
              return key.startsWith("recipe:") ? 1 : 2;
            }
          });
      list.setLayoutManager(grid);
    } else list.setLayoutManager(new LinearLayoutManager(PlanweekActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(PlanweekActivity.this, 16));
    swipe.setOnRefreshListener(() -> load(1));
    more = findViewById(R.id.btnLoadMore);
    more.setOnClickListener(v -> load(model.page + 1));
    ActivityNavigation.bind(this, screen);
    observeData();
  }

  private void observeData() {
    model
        .<Envelope>slot("mutation")
        .data()
        .observe(
            PlanweekActivity.this,
            result -> {
              adapter.setBusy(result.loading);
              if (result.loading) {
                banner.setText("Đang xử lý…");
                banner.setVisibility(View.VISIBLE);
                return;
              }
              if (result.error != null) {
                model.closeOnSuccess = false;
                model.logoutOnSuccess = false;
                showError(result.error);
                return;
              }
              if (result.data != null && model.mutationHandled != result.version) {
                model.mutationHandled = result.version;
                Toast.makeText(PlanweekActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      PlanweekActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(PlanweekActivity.this)
                      .setTitle("Mã mời gia đình · 7 ngày")
                      .setMessage(
                          code
                              + "\n\n"
                              + "Thành viên đăng nhập, mở Gia đình → Tham gia và nhập mã này. Tạo"
                              + " mã mới sẽ thu hồi mã cũ.")
                      .setPositiveButton(
                          "Chia sẻ",
                          (d, w) -> share("Mời tham gia gia đình trên Bếp Nhà. Mã mời: " + code))
                      .setNeutralButton(
                          "Sao chép",
                          (d, w) -> {
                            android.content.ClipboardManager clipboard =
                                (android.content.ClipboardManager)
                                    PlanweekActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  PlanweekActivity.this.finish();
                  return;
                }
                if (model.logoutOnSuccess) client.session.clear();
                else app.changed();
              }
            });
    long currentRevision = app.changes.getValue() == null ? 0 : app.changes.getValue();
    boolean changed = model.observedRevision != currentRevision;
    model.observedRevision = currentRevision;
    app.changes.observe(
        PlanweekActivity.this,
        revision -> {
          if (model.observedRevision != revision) {
            model.observedRevision = revision;
            load(1);
          }
        });
    model.initialized = true;
    if (!changed && !model.items.isEmpty()) {
      page(null);
      renderItems();
    } else load(1);
  }

  private boolean searchable() {
    return (((false)));
  }

  private String extraTitle() {

    return title();
  }

  private String title() {

    return "Thực đơn tuần";
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(PlanweekActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            PlanweekActivity.this,
            state -> {
              loading(state.loading);
              if (state.error != null) {
                showError(state.error);
                return;
              }
              if (state.loading && model.items.isEmpty()) {
                empty.setText("Đang tải dữ liệu…");
                empty.setVisibility(View.VISIBLE);
                return;
              }
              if (!state.loading && state.data != null && model.handledVersion != state.version) {
                model.handledVersion = state.version;
                if (model.requestedPage == 1) model.items.clear();
                model.items.addAll(state.data.values());
                model.page = model.requestedPage;
                model.total =
                    state.data.pagination == null
                        ? model.items.size()
                        : state.data.pagination.total;
                model.totalPages =
                    state.data.pagination == null ? 1 : state.data.pagination.totalPages;
              }
              renderItems();
            });
    if (call != null) model.run("list", call);
  }

  private void load(int page) {
    if (!(!isFinishing() && !isDestroyed()) || adapter == null) return;
    model.requestedPage = page;
    banner.setVisibility(View.GONE);
    retry.setVisibility(View.GONE);
    {
      page(api().plans(model.from, model.to, page, 100));
    }
  }

  private void loading(boolean value) {
    progress.setVisibility(value ? View.VISIBLE : View.GONE);
    more.setEnabled(!value);
    if (!value) swipe.setRefreshing(false);
  }

  private void showError(String message) {
    banner.setText(message);
    banner.setVisibility(View.VISIBLE);
    retry.setVisibility(View.VISIBLE);
    swipe.setRefreshing(false);
    if (model.items.isEmpty())
      empty.setText("Không tải được dữ liệu. Nội dung thật sẽ xuất hiện khi kết nối lại.");
  }

  private void rows(List<Row> rows) {
    adapter.submitList(rows);
    empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    if (rows.isEmpty()) empty.setText(emptyText());
    boolean special = (false);
    more.setVisibility(!special && model.page < model.totalPages ? View.VISIBLE : View.GONE);
  }

  private String emptyText() {
    return "Chưa có món trong tuần "
        + model.from
        + " — "
        + model.to
        + ". Bấm Thêm để lên thực đơn.";
  }

  private void perform(Call<Envelope> call, String message) {
    RequestModel.State<Envelope> state = model.<Envelope>slot("mutation").value();
    if (state != null && state.loading) return;
    model.mutationMessage = message;
    model.run("mutation", call);
  }

  private String amount(double value, String unit) {
    return Validation.number(value) + " " + (unit == null ? "" : unit);
  }

  private String meal(String meal) {
    return "BREAKFAST".equals(meal)
        ? "Bữa sáng"
        : "LUNCH".equals(meal) ? "Bữa trưa" : "DINNER".equals(meal) ? "Bữa tối" : "Bữa phụ";
  }

  private void renderItems() {
    List<Row> rows = new ArrayList<>();
    {
      renderPlans(rows);
      rows(rows);
      return;
    }
  }

  private void renderPlans(List<Row> rows) {
    rows.add(
        new Row("week", "Tuần của bạn", Formats.date(model.from) + " → " + Formats.date(model.to))
            .action(
                "Gom nguyên liệu cần mua",
                () -> {
                  JsonObject command = new JsonObject();
                  command.addProperty("from", model.from);
                  command.addProperty("to", model.to);
                  perform(api().planShopping(command), "Đã đồng bộ nhu cầu mua của tuần");
                }));
    String[] weekdays = {
      "Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật"
    };
    for (int offset = 0; offset < 7; offset++) {
      String day = LocalDate.parse(model.from).plusDays(offset).toString();
      Plan draft = new Plan();
      draft.plannedDate = day;
      draft.meal = "DINNER";
      draft.servings = 1;
      rows.add(
          new Row(
                  "day:" + day,
                  weekdays[offset] + (day.equals(LocalDate.now().toString()) ? " · Hôm nay" : ""),
                  Formats.date(day))
              .action(
                  "Soạn nhiều món / nhiều bữa",
                  () -> DayPlanActivity.open(PlanweekActivity.this, day, "LUNCH")));
      List<Plan> plans = new ArrayList<>();
      for (Object value : model.items) {
        Plan item = (Plan) value;
        if (day.equals(item.plannedDate)) plans.add(item);
      }
      plans.sort(
          Comparator.comparingInt(
              item ->
                  java.util.Arrays.asList("BREAKFAST", "LUNCH", "DINNER", "SNACK")
                      .indexOf(item.meal)));
      String lastMeal = null;
      for (Plan item : plans) {
        if (!item.meal.equals(lastMeal)) {
          lastMeal = item.meal;
          String currentMeal = item.meal;
          int count = 0;
          for (Plan value : plans) if (currentMeal.equals(value.meal)) count++;
          rows.add(
              new Row(
                      "meal:" + day + ":" + currentMeal,
                      meal(currentMeal) + " · " + count + " món",
                      null)
                  .action(
                      "Chọn nhiều món cho bữa này",
                      () -> DayPlanActivity.open(PlanweekActivity.this, day, currentMeal)));
        }
        Row row =
            new Row(
                    "plan:" + item.id,
                    item.recipeName,
                    DishTypes.label(item.dishType)
                        + " · "
                        + item.servings
                        + " phần cơ sở"
                        + (item.note == null ? "" : "\n" + item.note))
                .badge(
                    item.cookingSessionId == null
                        ? "Đã lên kế hoạch"
                        : "Đã nấu · Đã giải phóng giữ chỗ");
        if (item.recipeId != null)
          row.action(
              "Mở món / Nấu bữa này",
              () -> RecipeDetailActivity.openPlan(PlanweekActivity.this, item));
        row.action(
                "Chỉnh cả bữa", () -> DayPlanActivity.open(PlanweekActivity.this, day, item.meal))
            .action(
                "Xóa khỏi thực đơn",
                () ->
                    Ui.confirm(
                        PlanweekActivity.this,
                        "Xóa khỏi thực đơn?",
                        item.recipeName,
                        () -> perform(api().deletePlan(item.id), "Đã xóa khỏi thực đơn")));
        rows.add(row);
      }
    }
  }

  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void week(int days) {
    model.from = LocalDate.parse(model.from).plusDays(days).toString();
    model.to = LocalDate.parse(model.to).plusDays(days).toString();
    load(1);
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
