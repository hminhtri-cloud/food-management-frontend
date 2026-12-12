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

public final class HouseholdMembersActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "household";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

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
    setContentView(R.layout.activity_household_members);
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
                ScreenNavigation.open(HouseholdMembersActivity.this, "shopping");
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
                FormNavigator.open(HouseholdMembersActivity.this, form, null);
                return true;
              });
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(
          Ui.dp(HouseholdMembersActivity.this, 20), 0, Ui.dp(HouseholdMembersActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(HouseholdMembersActivity.this, 52));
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
          new androidx.recyclerview.widget.GridLayoutManager(HouseholdMembersActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(HouseholdMembersActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(HouseholdMembersActivity.this, 16));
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
            HouseholdMembersActivity.this,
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
                        HouseholdMembersActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      HouseholdMembersActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(HouseholdMembersActivity.this)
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
                                    HouseholdMembersActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  HouseholdMembersActivity.this.finish();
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
        HouseholdMembersActivity.this,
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

    return "Thành viên gia đình";
  }

  private <T> T cached(String key) {
    RequestModel.State<T> state = model.<T>slot(key).value();
    return state == null ? null : state.data;
  }

  private <T> void single(String key, Call<T> call) {
    model.<T>slot(key).data().removeObservers(HouseholdMembersActivity.this);
    model
        .<T>slot(key)
        .data()
        .observe(
            HouseholdMembersActivity.this,
            state -> {
              loading(state.loading);
              if (state.error != null) showError(state.error);
              renderSpecial();
            });
    model.run(key, call);
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(HouseholdMembersActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            HouseholdMembersActivity.this,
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
      single("household", api().household(entityId));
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
    boolean special = ((((((true))))));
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
    FormNavigator.open(HouseholdMembersActivity.this, form, value);
  }

  private void openRecipe(Recipe recipe) {
    RecipeDetailActivity.open(HouseholdMembersActivity.this, recipe.id, model.servings);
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
                    () ->
                        ScreenNavigation.open(
                            HouseholdMembersActivity.this, "householdFridge", item.id))
                .action(
                    "Thành viên & quản lý",
                    () ->
                        ScreenNavigation.open(
                            HouseholdMembersActivity.this, "household", item.id)));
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
                    HouseholdMembersActivity.this,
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
                    HouseholdMembersActivity.this,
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
                      HouseholdMembersActivity.this,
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
      Envelope data = cached("household");
      if (data != null && data.household != null) {
        Household group = data.household;
        boolean owner = group.ownerId == client.session.userId();
        rows.add(
            new Row(
                    "group",
                    group.name,
                    "Tủ chung được lưu riêng với tủ cá nhân. Thay đổi có hiệu lực với tất cả thành"
                        + " viên.")
                .action(
                    "Mở tủ lạnh gia đình",
                    () ->
                        ScreenNavigation.open(
                            HouseholdMembersActivity.this, "householdFridge", entityId)));
        if (owner)
          rows.add(
              new Row(
                      "invite",
                      "Mời thành viên",
                      "Mã mời có hiệu lực 7 ngày. Bất kỳ người có mã đều có thể tham gia, tối đa"
                          + " 100 thành viên.")
                  .action(
                      "Tạo mã mời & chia sẻ",
                      () -> perform(api().invite(entityId, new JsonObject()), "Đã tạo mã mời mới"))
                  .action(
                      "Thu hồi mã mời",
                      () -> perform(api().revokeInvite(entityId), "Đã thu hồi mã mời"))
                  .action("Đổi tên gia đình", () -> edit("household", group)));
        if (data.members != null)
          for (User member : data.members) {
            Row row =
                new Row(
                        "member:" + member.id,
                        member.fullName == null ? "Thành viên #" + member.id : member.fullName,
                        "Trạng thái: " + member.status)
                    .image(client.imageUrl(member.avatarUrl))
                    .badge(
                        member.id == group.ownerId
                            ? "Chủ gia đình"
                            : member.id == client.session.userId() ? "Bạn" : "Thành viên");
            if (owner && member.id != group.ownerId) {
              if ("ACTIVE".equals(member.status))
                row.action(
                    "Chuyển quyền chủ gia đình",
                    () ->
                        Ui.confirm(
                            HouseholdMembersActivity.this,
                            "Chuyển quyền?",
                            "Bạn sẽ trở thành thành viên thường. Mã mời cũ sẽ bị thu hồi.",
                            () -> {
                              JsonObject command = new JsonObject();
                              command.addProperty("userId", member.id);
                              perform(api().transfer(entityId, command), "Đã chuyển quyền");
                            }));
              row.action(
                  "Xóa khỏi gia đình",
                  () ->
                      Ui.confirm(
                          HouseholdMembersActivity.this,
                          "Xóa thành viên?",
                          "Thành viên sẽ mất quyền truy cập tủ chung.",
                          () ->
                              perform(
                                  api().removeMember(entityId, member.id), "Đã xóa thành viên")));
            }
            rows.add(row);
          }
        rows.add(
            new Row(
                    "leave",
                    owner ? "Xóa gia đình" : "Rời gia đình",
                    owner
                        ? "Xóa toàn bộ thành viên và nguyên liệu của tủ chung. Tủ cá nhân vẫn giữ"
                            + " nguyên."
                        : "Bạn sẽ không còn truy cập được tủ chung.")
                .action(
                    owner ? "Xóa gia đình" : "Rời gia đình",
                    () ->
                        Ui.confirm(
                            HouseholdMembersActivity.this,
                            owner ? "Xóa gia đình?" : "Rời gia đình?",
                            "Xác nhận thao tác với gia đình này.",
                            () -> {
                              model.closeOnSuccess = true;
                              perform(
                                  owner
                                      ? api().deleteHousehold(entityId)
                                      : api().removeMember(entityId, client.session.userId()),
                                  "Đã cập nhật gia đình");
                            })));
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

  private void deleteCatalog(String resource, long id) {
    Ui.confirm(
        HouseholdMembersActivity.this,
        "Xóa danh mục?",
        "Chỉ xóa được khi dữ liệu không còn được sử dụng.",
        () -> perform(api().deleteCatalog(resource, id), "Đã xóa danh mục"));
  }

  private void cookingDetail(long id) {
    long expected =
        model.<Envelope>slot("detail").value() == null
            ? 1
            : model.<Envelope>slot("detail").value().version + 1;
    model.<Envelope>slot("detail").data().removeObservers(HouseholdMembersActivity.this);
    model
        .<Envelope>slot("detail")
        .data()
        .observe(
            HouseholdMembersActivity.this,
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
                Ui.info(HouseholdMembersActivity.this, session.recipeName, lines.toString());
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
