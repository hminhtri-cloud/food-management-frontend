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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public final class IngredientHistoryActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "adjustments";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

  private AppCompatActivity activity() {
    return (AppCompatActivity) IngredientHistoryActivity.this;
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
    setContentView(R.layout.activity_ingredient_history);
    Ui.insets(findViewById(R.id.screen_root));
    model = new ViewModelProvider(this).get(ScreenModel.class);
    searchHandler = new Handler(Looper.getMainLooper());
    LinearLayout root = findViewById(R.id.screen_actions);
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
                ScreenNavigation.open(IngredientHistoryActivity.this, "shopping");
                return true;
              });
    toolbar
        .getMenu()
        .add("Khoảng ngày")
        .setOnMenuItemClickListener(
            item -> {
              period();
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
                FormNavigator.open(IngredientHistoryActivity.this, form, null);
                return true;
              });
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(
          Ui.dp(IngredientHistoryActivity.this, 20),
          0,
          Ui.dp(IngredientHistoryActivity.this, 20),
          0);
      search.setMinHeight(Ui.dp(IngredientHistoryActivity.this, 52));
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
          new androidx.recyclerview.widget.GridLayoutManager(IngredientHistoryActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(IngredientHistoryActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(IngredientHistoryActivity.this, 16));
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
            IngredientHistoryActivity.this,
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
                Toast.makeText(
                        IngredientHistoryActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      IngredientHistoryActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(IngredientHistoryActivity.this)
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
                                    IngredientHistoryActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  IngredientHistoryActivity.this.finish();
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
        IngredientHistoryActivity.this,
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

    return "Lịch sử sử dụng & bỏ đi";
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(IngredientHistoryActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            IngredientHistoryActivity.this,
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
      page(
          api()
              .adjustments(
                  model.customPeriod ? model.from : null,
                  model.customPeriod ? model.to : null,
                  page,
                  30));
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
    return "Chưa có dữ liệu phù hợp. Bạn có thể đổi bộ lọc hoặc kéo xuống để cập nhật.";
  }

  private String amount(double value, String unit) {
    return Validation.number(value) + " " + (unit == null ? "" : unit);
  }

  private String amount(Ingredient value) {
    return value.quantity == null ? "Chưa có định lượng" : amount(value.quantity, value.unit);
  }

  private void renderItems() {
    List<Row> rows = new ArrayList<>();
    List<Object> values = new ArrayList<>(model.items);
    for (Object value : values) {
      {
        Adjustment item = (Adjustment) value;
        rows.add(
            new Row(
                "adjust:" + item.id,
                item.ingredientName,
                amount(item.quantity, item.unit)
                    + " · "
                    + reason(item.reason)
                    + "\n"
                    + Formats.moment(item.createdAt)
                    + (item.note == null ? "" : "\n" + item.note)));
      }
    }
    rows(rows);
  }

  private String reason(String value) {
    return "USED".equals(value)
        ? "Đã sử dụng"
        : "EXPIRED".equals(value)
            ? "Bỏ vì hết hạn"
            : "SPOILED".equals(value) ? "Bị hỏng" : "Bỏ đi vì lý do khác";
  }

  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void period() {
    LinearLayout content = Ui.column(IngredientHistoryActivity.this);
    content.setPadding(24, 8, 24, 8);
    LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);
    Ui.Field from =
        Ui.date(
            content,
            "Từ ngày (UTC)",
            model.customPeriod ? model.from : today.minusDays(29).toString(),
            false,
            activity());
    Ui.Field to =
        Ui.date(
            content,
            "Đến ngày (UTC)",
            model.customPeriod ? model.to : today.toString(),
            false,
            activity());
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(IngredientHistoryActivity.this)
            .setTitle("Khoảng thống kê")
            .setView(content)
            .setNeutralButton(
                "Tháng này",
                (d, w) -> {
                  model.from = today.withDayOfMonth(1).toString();
                  model.to = today.toString();
                  model.customPeriod = true;
                  load(1);
                })
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Áp dụng", null)
            .create();
    dialog.setOnShowListener(
        ignored ->
            dialog
                .getButton(-1)
                .setOnClickListener(
                    v -> {
                      try {
                        String a = Validation.date(from.value(), false),
                            b = Validation.date(to.value(), false);
                        long days =
                            java.time.temporal.ChronoUnit.DAYS.between(
                                LocalDate.parse(a), LocalDate.parse(b));
                        if (days < 0 || days > 365)
                          throw new IllegalArgumentException(
                              "Khoảng ngày tối đa 366 ngày, ngày kết thúc không trước ngày bắt"
                                  + " đầu");
                        model.from = a;
                        model.to = b;
                        model.customPeriod = true;
                        dialog.dismiss();
                        load(1);
                      } catch (IllegalArgumentException error) {
                        from.layout.setError(error.getMessage());
                      }
                    }));
    dialog.show();
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
