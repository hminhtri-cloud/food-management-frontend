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
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public final class MealsActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "recipes";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

  private AppCompatActivity activity() {
    return (AppCompatActivity) MealsActivity.this;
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
    setContentView(R.layout.activity_meals);
    Ui.insets(findViewById(R.id.screen_root));
    model = new ViewModelProvider(this).get(ScreenModel.class);
    if(!model.initialized)model.mode="all";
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
                ScreenNavigation.open(MealsActivity.this, "shopping");
                return true;
              });
    {
      toolbar
          .getMenu()
          .add("Yêu thích")
          .setOnMenuItemClickListener(
              item -> {
                ScreenNavigation.open(MealsActivity.this, "favorites");
                return true;
              });
      toolbar
          .getMenu()
          .add("Lọc món")
          .setOnMenuItemClickListener(
              item -> {
                recipeFilters();
                return true;
              });
    }
    String form = null;
    if (form != null)
      toolbar
          .getMenu()
          .add("Thêm")
          .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM)
          .setOnMenuItemClickListener(
              item -> {
                FormNavigator.open(MealsActivity.this, form, null);
                return true;
              });
    {
      root.addView(
          Ui.cuisineTabs(
              MealsActivity.this,
              model.cuisine,
              cuisine -> {
                model.cuisine = cuisine;
                load(1);
              }));
      dishTypeButton =
          Ui.outline(
              MealsActivity.this,
              model.dishType == null ? "Tất cả món" : DishTypes.label(model.dishType),
              this::dishFilter);
      LinearLayout controls=Ui.row(this);controls.addView(dishTypeButton,new LinearLayout.LayoutParams(0,-2,1));
      MaterialButton order=Ui.outline(this,"frequent".equals(model.sort)?"Hay nấu":"Tên món",()->{});
      order.setOnClickListener(v->Ui.choose(this,"Sắp xếp món",new String[]{"Tên món","Hay nấu","Theo đồ trong tủ"},"frequent".equals(model.sort)?1:"recommendations".equals(model.mode)?2:0,index->{
        model.sort=index==1?"frequent":"name";model.mode=index==2?"recommendations":"all";order.setText(new String[]{"Tên món","Hay nấu","Theo tủ"}[index]);load(1);
      }));controls.addView(order,new LinearLayout.LayoutParams(0,-2,1));root.addView(controls,Ui.match());
    }
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(Ui.dp(MealsActivity.this, 20), 0, Ui.dp(MealsActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(MealsActivity.this, 52));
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
    boolean recipeGrid = (widthDp >= 720);
    if (statsGrid || recipeGrid) {
      androidx.recyclerview.widget.GridLayoutManager grid =
          new androidx.recyclerview.widget.GridLayoutManager(MealsActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(MealsActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(MealsActivity.this, 16));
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
            MealsActivity.this,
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
                Toast.makeText(MealsActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      MealsActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(MealsActivity.this)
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
                                    MealsActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  MealsActivity.this.finish();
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
        MealsActivity.this,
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
    return (((((true)))));
  }

  private String extraTitle() {

    return title();
  }

  private String title() {

    return "Hôm nay nấu gì?";
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(MealsActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            MealsActivity.this,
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
          "frequent".equals(model.sort)?api().recipesSorted(model.query,model.regions(),model.servings,model.canCook,model.dishType,model.cuisine,"frequent",page,20):model.mode.equals("all")
              ? api()
                  .recipesByType(
                      model.query,
                      model.regions(),
                      model.servings,
                      model.canCook,
                      model.dishType,
                      model.cuisine,
                      page,
                      20)
              : api()
                  .recommendationsByType(
                      model.query,
                      model.regions(),
                      model.servings,
                      model.canCook,
                      model.dishType,
                      model.cuisine,
                      page,
                      20));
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

  private void perform(Call<Envelope> call, String message) {
    RequestModel.State<Envelope> state = model.<Envelope>slot("mutation").value();
    if (state != null && state.loading) return;
    model.mutationMessage = message;
    model.run("mutation", call);
  }

  private void openRecipe(Recipe recipe) {
    RecipeDetailActivity.open(MealsActivity.this, recipe.id, model.servings);
  }

  private String amount(double value, String unit) {
    return Validation.number(value) + " " + (unit == null ? "" : unit);
  }

  private Row recipeRow(Recipe recipe) {
    Row row =
        new Row(
                "recipe:" + recipe.id,
                recipe.name,
                DishTypes.label(recipe.dishType)+" · "+(recipe.canCook?"Tủ đã đủ nguyên liệu":"Xem đồ cần mua")
                    +(recipe.cookedCount>0?" · Đã nấu "+recipe.cookedCount+" lần":"")
                    + (Boolean.FALSE.equals(recipe.matchesPreferences)
                        ? "\n⚠ Có nguyên liệu trùng danh sách kiêng / dị ứng"
                        : ""))
            .image(client.imageUrl(recipe.imageUrl))
            .badge(
                recipe.shouldCookSoon
                    ? "Ưu tiên dùng đồ sắp hết hạn"
                    : recipe.canCook ? "Có thể nấu" : "Khám phá món mới")
            .warning(recipe.shouldCookSoon)
            .tap(() -> openRecipe(recipe))
            .action(
                recipe.isFavorite ? "♥ Bỏ yêu thích" : "♡ Lưu yêu thích",
                () ->
                    perform(
                        recipe.isFavorite ? api().unfavorite(recipe.id) : api().favorite(recipe.id),
                        "Đã cập nhật yêu thích"));
    if (Boolean.FALSE.equals(recipe.matchesPreferences)) row.danger();
    return row;
  }

  private void renderItems() {
    List<Row> rows = new ArrayList<>();
    List<Object> values = new ArrayList<>(model.items);
    for (Object value : values) {
      {
        Recipe item = (Recipe) value;
        rows.add(recipeRow(item));
      }
    }
    rows(rows);
  }

  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void dishFilter() {
    String[] labels = new String[DishTypes.LABELS.length + 1];
    labels[0] = "Tất cả";
    System.arraycopy(DishTypes.LABELS, 0, labels, 1, DishTypes.LABELS.length);
    int selected =
        model.dishType == null
            ? 0
            : java.util.Arrays.asList(DishTypes.CODES).indexOf(model.dishType) + 1;
    Ui.choose(
        activity(),
        "Phân loại món",
        labels,
        selected,
        index -> {
          model.dishType = index == 0 ? null : DishTypes.CODES[index - 1];
          if (dishTypeButton != null) dishTypeButton.setText("Loại món: " + labels[index]);
          load(1);
        });
  }

  private void recipeFilters() {
    LinearLayout body = Ui.column(MealsActivity.this);
    body.setPadding(24, 8, 24, 8);
    body.addView(
        Ui.outline(
            MealsActivity.this,
            "Loại món: " + (model.dishType == null ? "Tất cả" : DishTypes.label(model.dishType)),
            () -> dishFilter()));
    Ui.Field servings =
        Ui.field(body, "Số phần cơ sở", android.text.InputType.TYPE_CLASS_NUMBER)
            .value(String.valueOf(model.servings));
    MaterialCheckBox canCook = new MaterialCheckBox(MealsActivity.this);
    canCook.setText("Chỉ món đủ định lượng");
    canCook.setChecked(Boolean.TRUE.equals(model.canCook));
    body.addView(canCook);
    MaterialCheckBox all = new MaterialCheckBox(MealsActivity.this);
    all.setText("Xem toàn bộ công thức (không loại theo khẩu vị)");
    all.setChecked(model.mode.equals("all"));
    body.addView(all);
    body.addView(Ui.outline(MealsActivity.this, "Chọn vùng miền", () -> regionFilter()));
    body.addView(
        Ui.text(
            MealsActivity.this,
            model.regionIds.isEmpty()
                ? (model.useDefaultRegion
                    ? "Dùng vùng mặc định trong khẩu vị"
                    : "Đang chọn tất cả vùng")
                : "Đã chọn " + model.regionIds.size() + " vùng",
            13,
            false));
    body.addView(
        Ui.outline(
            MealsActivity.this,
            "Dùng vùng mặc định trong khẩu vị",
            () -> {
              model.regionIds.clear();
              model.useDefaultRegion = true;
              load(1);
            }));
    androidx.appcompat.app.AlertDialog dialog =
        new MaterialAlertDialogBuilder(MealsActivity.this)
            .setTitle("Tùy chỉnh món ăn")
            .setView(body)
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
                        model.servings = Validation.integer(servings.value(), 1, 100, "Số phần");
                        model.canCook = canCook.isChecked() ? true : null;
                        model.mode = all.isChecked() ? "all" : "recommendations";
                        dialog.dismiss();
                        load(1);
                      } catch (IllegalArgumentException error) {
                        servings.layout.setError(error.getMessage());
                      }
                    }));
    dialog.show();
  }

  private void regionFilter() {
    Call<Page<Named>> call = api().regions();
    call.enqueue(
        new retrofit2.Callback<Page<Named>>() {
          public void onResponse(Call<Page<Named>> c, retrofit2.Response<Page<Named>> response) {
            if (!(!isFinishing() && !isDestroyed()) || adapter == null) return;
            if (!response.isSuccessful() || response.body() == null) {
              showError(RetrofitClient.message(response));
              return;
            }
            List<Named> values = response.body().values();
            String[] labels = new String[values.size()];
            boolean[] checked = new boolean[values.size()];
            for (int i = 0; i < values.size(); i++) {
              labels[i] = values.get(i).name;
              checked[i] = model.regionIds.contains(values.get(i).id);
            }
            new MaterialAlertDialogBuilder(MealsActivity.this)
                .setTitle("Chọn nhiều vùng")
                .setMultiChoiceItems(labels, checked, (dialog, index, on) -> checked[index] = on)
                .setNeutralButton(
                    "Tất cả",
                    (d, w) -> {
                      model.regionIds.clear();
                      model.useDefaultRegion = false;
                      load(1);
                    })
                .setNegativeButton("Hủy", null)
                .setPositiveButton(
                    "Chọn",
                    (d, w) -> {
                      model.regionIds.clear();
                      model.useDefaultRegion = false;
                      for (int i = 0; i < checked.length; i++)
                        if (checked[i]) model.regionIds.add(values.get(i).id);
                      load(1);
                    })
                .show();
          }

          public void onFailure(Call<Page<Named>> c, Throwable error) {
            if ((!isFinishing() && !isDestroyed())) showError("Không tải được vùng miền");
          }
        });
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
