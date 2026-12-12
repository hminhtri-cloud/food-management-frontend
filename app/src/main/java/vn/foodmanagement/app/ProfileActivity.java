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
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public final class ProfileActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "account";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

  private AppCompatActivity activity() {
    return (AppCompatActivity) ProfileActivity.this;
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
    setContentView(R.layout.activity_profile);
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
    toolbar
        .getMenu()
        .add("Tất cả")
        .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
        .setOnMenuItemClickListener(
            item -> {
              ScreenNavigation.open(ProfileActivity.this, "features");
              return true;
            });
    if ((!client.session.admin()))
      toolbar
          .getMenu()
          .add("Mua sắm")
          .setOnMenuItemClickListener(
              item -> {
                ScreenNavigation.open(ProfileActivity.this, "shopping");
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
                FormNavigator.open(ProfileActivity.this, form, null);
                return true;
              });
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(Ui.dp(ProfileActivity.this, 20), 0, Ui.dp(ProfileActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(ProfileActivity.this, 52));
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
          new androidx.recyclerview.widget.GridLayoutManager(ProfileActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(ProfileActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(ProfileActivity.this, 16));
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
            ProfileActivity.this,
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
                Toast.makeText(ProfileActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      ProfileActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(ProfileActivity.this)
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
                                    ProfileActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  ProfileActivity.this.finish();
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
        ProfileActivity.this,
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

    return "Tài khoản";
  }

  private <T> T cached(String key) {
    RequestModel.State<T> state = model.<T>slot(key).value();
    return state == null ? null : state.data;
  }

  private <T> void single(String key, Call<T> call) {
    model.<T>slot(key).data().removeObservers(ProfileActivity.this);
    model
        .<T>slot(key)
        .data()
        .observe(
            ProfileActivity.this,
            state -> {
              loading(state.loading);
              if (state.error != null) showError(state.error);
              renderSpecial();
            });
    model.run(key, call);
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(ProfileActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            ProfileActivity.this,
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
      if (!client.session.admin()) single("profile", api().profile());
      else renderSpecial();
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
    boolean special = ((((true))));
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

  private void edit(String form, Object value) {
    FormNavigator.open(ProfileActivity.this, form, value);
  }

  private void openRecipe(Recipe recipe) {
    RecipeDetailActivity.open(ProfileActivity.this, recipe.id, model.servings);
  }

  private String amount(double value, String unit) {
    return Validation.number(value) + " " + (unit == null ? "" : unit);
  }

  private String amount(Ingredient value) {
    return value.quantity == null ? "Chưa có định lượng" : amount(value.quantity, value.unit);
  }

  private String meal(String meal) {
    return "BREAKFAST".equals(meal)
        ? "Bữa sáng"
        : "LUNCH".equals(meal) ? "Bữa trưa" : "DINNER".equals(meal) ? "Bữa tối" : "Bữa phụ";
  }

  private Row recipeRow(Recipe recipe) {
    Row row =
        new Row(
                "recipe:" + recipe.id,
                recipe.name,
                DishTypes.label(recipe.dishType)
                    + " · "
                    + (recipe.regionName == null ? "" : recipe.regionName + " · ")
                    + "Khớp "
                    + recipe.matchPercentage
                    + "% theo loại nguyên liệu\n"
                    + (recipe.canCook
                        ? "Đủ định lượng cho " + model.servings + " phần cơ sở"
                        : "Cần kiểm tra định lượng còn thiếu")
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
      if (value instanceof Ingredient) {
        Ingredient item = (Ingredient) value;
        rows.add(
            new Row(
                    "ingredient:" + item.id,
                    item.name,
                    "Đơn vị gợi ý: " + (item.defaultUnit == null ? "Chưa đặt" : item.defaultUnit))
                .action("Chỉnh sửa", () -> edit("adminIngredient", item))
                .action("Xóa", () -> deleteCatalog("ingredients", item.id)));
      } else if (value instanceof Household) {
        Household item = (Household) value;
        rows.add(
            new Row("household:" + item.id, item.name, item.memberCount + " thành viên")
                .badge(
                    item.ownerId == client.session.userId() ? "Bạn là chủ gia đình" : "Thành viên")
                .action(
                    "Tủ lạnh chung",
                    () -> ScreenNavigation.open(ProfileActivity.this, "householdFridge", item.id))
                .action(
                    "Thành viên & quản lý",
                    () -> ScreenNavigation.open(ProfileActivity.this, "household", item.id)));
      } else if (value instanceof Recipe) {
        Recipe item = (Recipe) value;
        rows.add(recipeRow(item));
      } else if (value instanceof Shopping) {
        Shopping item = (Shopping) value;
        Row row =
            new Row("shopping:" + item.id, item.name, amount(item.quantity, item.unit))
                .badge(
                    item.movedAt != null ? "Đã đưa vào tủ" : item.purchased ? "Đã mua" : "Cần mua");
        if (item.movedAt == null) {
          JsonObject toggle = new JsonObject();
          toggle.addProperty("purchased", !item.purchased);
          row.action(
              item.purchased ? "Bỏ đánh dấu đã mua" : "Đánh dấu đã mua",
              () -> perform(api().editShopping(item.id, toggle), "Đã cập nhật mục mua"));
          row.action("Đưa vào tủ", () -> edit("move", item))
              .action("Sửa", () -> edit("shopping", item));
        }
        row.action(
            "Xóa mục",
            () ->
                Ui.confirm(
                    ProfileActivity.this,
                    "Xóa mục mua?",
                    "Thao tác này không xóa lô đã chuyển vào tủ.",
                    () -> perform(api().deleteShopping(item.id), "Đã xóa mục mua")));
        rows.add(row);
      } else if (value instanceof Plan) {
        Plan item = (Plan) value;
        rows.add(
            new Row(
                    "plan:" + item.id,
                    item.recipeName,
                    Formats.date(item.plannedDate)
                        + " · "
                        + meal(item.meal)
                        + " · "
                        + item.servings
                        + " phần cơ sở"
                        + (item.note == null ? "" : "\n" + item.note))
                .badge(item.recipeId == null ? "Công thức đã bị xóa" : "Đã lên kế hoạch")
                .action("Sửa thực đơn", () -> edit("plan", item))
                .action(
                    "Xóa khỏi thực đơn",
                    () -> perform(api().deletePlan(item.id), "Đã xóa khỏi thực đơn")));
      } else if (value instanceof Cooking) {
        Cooking item = (Cooking) value;
        rows.add(
            new Row(
                    "cooking:" + item.id,
                    item.recipeName,
                    Formats.moment(item.createdAt)
                        + " · "
                        + item.servings
                        + " phần cơ sở"
                        + (item.note == null ? "" : "\n" + item.note))
                .action("Xem lượng thực tế đã dùng", () -> cookingDetail(item.id)));
      } else if (value instanceof Adjustment) {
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
      } else if (value instanceof Session) {
        Session item = (Session) value;
        Row row =
            new Row(
                    "session:" + item.id,
                    item.deviceName == null ? "Thiết bị đăng nhập" : item.deviceName,
                    (item.userAgent == null ? "" : item.userAgent + "\n")
                        + "Đăng nhập: "
                        + Formats.moment(item.createdAt)
                        + "\nHết hạn: "
                        + Formats.moment(item.expiresAt))
                .badge(item.current ? "Thiết bị hiện tại" : "Phiên đang hoạt động");
        row.action(
            "Đăng xuất phiên này",
            () ->
                Ui.confirm(
                    ProfileActivity.this,
                    "Thu hồi phiên?",
                    item.current
                        ? "Bạn sẽ cần đăng nhập lại trên thiết bị này."
                        : "Phiên sẽ không thể tiếp tục truy cập.",
                    () -> {
                      model.logoutOnSuccess = item.current;
                      perform(api().revoke(item.id), "Đã thu hồi phiên");
                    }));
        rows.add(row);
      } else if (value instanceof Review) {
        Review item = (Review) value;
        Row row =
            new Row(
                "review:" + item.id,
                "★ "
                    + item.rating
                    + "/5 · "
                    + (item.authorName == null ? "Người dùng" : item.authorName),
                (item.comment == null ? "Không có nhận xét" : item.comment)
                    + "\n"
                    + Formats.moment(item.createdAt));
        if (item.isMine) {
          item.recipeId = entityId;
          row.action("Sửa đánh giá", () -> edit("review", item))
              .action(
                  "Xóa đánh giá", () -> perform(api().deleteReview(entityId), "Đã xóa đánh giá"));
        }
        rows.add(row);
      } else if (value instanceof Named) {
        Named item = (Named) value;
        String resource = "regions";
        rows.add(
            new Row("named:" + item.id, item.name, null)
                .action("Sửa", () -> edit("adminRegion", item))
                .action("Xóa", () -> deleteCatalog(resource, item.id)));
      } else if (value instanceof User) {
        User item = (User) value;
        Row row =
            new Row(
                    "user:" + item.id,
                    item.fullName == null ? "Tài khoản #" + item.id : item.fullName,
                    (item.email == null ? "" : item.email)
                        + (item.phone == null ? "" : "\n" + item.phone)
                        + "\nVai trò: "
                        + item.role)
                .badge(item.status);
        if (!"DELETED".equals(item.status) && item.id != client.session.userId()) {
          JsonObject body = new JsonObject();
          body.addProperty("status", "LOCKED".equals(item.status) ? "ACTIVE" : "LOCKED");
          row.action(
              "LOCKED".equals(item.status) ? "Mở khóa" : "Khóa tài khoản",
              () ->
                  Ui.confirm(
                      ProfileActivity.this,
                      "Cập nhật tài khoản?",
                      "Khóa sẽ thu hồi refresh token và chặn truy cập của tài khoản.",
                      () -> perform(api().status(item.id, body), "Đã cập nhật tài khoản")));
        }
        rows.add(row);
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

  private void renderSpecial() {
    List<Row> rows = new ArrayList<>();
    model.totalPages = 1;
    {
      Envelope profile = cached("profile");
      User user = profile == null ? null : profile.user;
      rows.add(
          new Row(
                  "profile",
                  user != null && user.fullName != null ? user.fullName : client.session.name(),
                  user == null
                      ? client.session.identifier()
                      : (user.email == null ? "" : user.email)
                          + (user.phone == null ? "" : "\n" + user.phone))
              .image(user == null ? null : client.imageUrl(user.avatarUrl))
              .badge(client.session.admin() ? "Quản trị viên" : "Gian bếp cá nhân"));
      if (!client.session.admin() && user != null) {
        rows.add(
            new Row("profile-edit", "Thông tin cá nhân", "Tên, ảnh đại diện và liên hệ.")
                .action("Sửa tên / ảnh", () -> edit("profile", user))
                .action("Đổi email", () -> edit("email", user))
                .action("Đổi số điện thoại", () -> edit("phone", user)));
        rows.add(
            new Row(
                    "verification",
                    "Xác minh liên hệ",
                    (user.emailVerifiedAt == null ? "Email chưa xác minh" : "Email đã xác minh")
                        + "\n"
                        + (user.phoneVerifiedAt == null ? "SĐT chưa xác minh" : "SĐT đã xác minh"))
                .action("Xác minh email / SĐT", () -> edit("verification", null)));
      }
      if (!client.session.admin()) {
        rows.add(
            new Row(
                    "family",
                    "Gia đình & tủ chung",
                    "Tạo gia đình, mời thành viên và quản lý nguyên liệu chung.")
                .action(
                    "Quản lý gia đình",
                    () -> ScreenNavigation.open(ProfileActivity.this, "households")));
        rows.add(
            new Row(
                    "saved",
                    "Món yêu thích & nhắc hạn",
                    "Các món đã lưu và nguyên liệu cần dùng sớm.")
                .action(
                    "Món yêu thích", () -> ScreenNavigation.open(ProfileActivity.this, "favorites"))
                .action(
                    "Nhắc hạn nguyên liệu",
                    () -> ScreenNavigation.open(ProfileActivity.this, "reminders")));
        rows.add(
            new Row(
                    "preferences",
                    "Khẩu vị & nguyên liệu kiêng",
                    "Dùng tên nguyên liệu/nhóm từ danh mục để bộ lọc nhận diện đúng.")
                .action("Chỉnh khẩu vị", () -> edit("preferences", null)));
        rows.add(
            new Row(
                    "notification",
                    "Nhắc hạn dùng",
                    "Chọn giờ nhắc và kiểm tra quyền thông báo trên thiết bị.")
                .action("Cài đặt thông báo", () -> edit("notifications", null)));
        rows.add(
            new Row(
                    "history",
                    "Lịch sử nấu & sử dụng",
                    "Theo dõi các bữa đã nấu và lượng nguyên liệu đã dùng.")
                .action(
                    "Lịch sử nấu ăn", () -> ScreenNavigation.open(ProfileActivity.this, "history"))
                .action(
                    "Lịch sử điều chỉnh",
                    () -> ScreenNavigation.open(ProfileActivity.this, "adjustments"))
                .action(
                    "Thống kê lãng phí",
                    () -> ScreenNavigation.open(ProfileActivity.this, "waste")));
      }
      rows.add(
          new Row("security", "Bảo mật tài khoản", "Phiên đăng nhập, mật khẩu và thiết bị.")
              .action("Đổi mật khẩu", () -> edit("password", null))
              .action(
                  "Thiết bị đăng nhập",
                  () -> ScreenNavigation.open(ProfileActivity.this, "sessions"))
              .action("Đăng xuất tất cả", () -> edit("logoutAll", null)));
      rows.add(
          new Row("appearance", "Giao diện", "Hỗ trợ chế độ sáng / tối / theo hệ thống.")
              .action("Chọn giao diện", this::theme));
      Row logout =
          new Row("logout", "Đăng xuất", null)
              .action(
                  "Đăng xuất thiết bị này",
                  () ->
                      Ui.confirm(
                          ProfileActivity.this,
                          "Đăng xuất?",
                          "Phiên trên thiết bị sẽ được xóa an toàn.",
                          () -> Notifications.logout(app)));
      if (!client.session.admin())
        logout.action("Xóa tài khoản", () -> edit("deleteAccount", null));
      rows.add(logout);
    }
    rows(rows);
  }

  private void theme() {
    Ui.choose(
        activity(),
        "Giao diện",
        new String[] {"Theo hệ thống", "Sáng", "Tối"},
        0,
        index -> {
          int value =
              index == 0
                  ? AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                  : index == 1 ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES;
          ProfileActivity.this
              .getSharedPreferences("appearance", 0)
              .edit()
              .putInt("theme", value)
              .apply();
          AppCompatDelegate.setDefaultNightMode(value);
        });
  }

  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void deleteCatalog(String resource, long id) {
    Ui.confirm(
        ProfileActivity.this,
        "Xóa danh mục?",
        "Chỉ xóa được khi dữ liệu không còn được sử dụng.",
        () -> perform(api().deleteCatalog(resource, id), "Đã xóa danh mục"));
  }

  private void cookingDetail(long id) {
    long expected =
        model.<Envelope>slot("detail").value() == null
            ? 1
            : model.<Envelope>slot("detail").value().version + 1;
    model.<Envelope>slot("detail").data().removeObservers(ProfileActivity.this);
    model
        .<Envelope>slot("detail")
        .data()
        .observe(
            ProfileActivity.this,
            state -> {
              if (state.version < expected || state.loading) return;
              if (state.error != null) {
                showError(state.error);
                return;
              }
              if (state.data != null
                  && state.data.session != null
                  && model.detailHandled != state.version) {
                model.detailHandled = state.version;
                Cooking session = state.data.session;
                StringBuilder lines = new StringBuilder();
                if (session.consumptions != null)
                  for (Consumption item : session.consumptions)
                    lines
                        .append(item.ingredientName)
                        .append(": ")
                        .append(amount(item.quantity, item.unit))
                        .append('\n');
                Ui.info(ProfileActivity.this, session.recipeName, lines.toString());
              }
            });
    model.run("detail", api().cooking(id));
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
