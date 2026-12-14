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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;

public final class FridgeActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "fridge";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private MaterialButton clearButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;

  private AppCompatActivity activity() {
    return (AppCompatActivity) FridgeActivity.this;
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
    setContentView(R.layout.activity_fridge);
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
        .add("Sắp xếp")
        .setOnMenuItemClickListener(
            item -> {
              Ui.choose(
                  activity(),
                  "Sắp xếp tủ lạnh",
                  new String[] {"Hạn dùng gần nhất", "Tên A–Z", "Mới thêm trước"},
                  model.sort.equals("name") ? 1 : model.sort.equals("newest") ? 2 : 0,
                  index -> {
                    model.sort = new String[] {"expiry", "name", "newest"}[index];
                    renderItems();
                  });
              return true;
            });
    addGroupChips(root);
    clearButton=Ui.outline(this,"Dọn hết tủ lạnh",this::clearVisible);
    root.addView(clearButton,Ui.match());
    toolbar.getMenu().add("Nhập tay").setOnMenuItemClickListener(item->{FormNavigator.open(this,"fridge",null);return true;});
    toolbar.getMenu().add("Gạo, gia vị có sẵn").setOnMenuItemClickListener(item->{pantrySettings();return true;});
    if ((!client.session.admin()))
      toolbar
          .getMenu()
          .add("Mua sắm")
          .setOnMenuItemClickListener(
              item -> {
                ScreenNavigation.open(FridgeActivity.this, "shopping");
                return true;
              });
    toolbar
        .getMenu()
        .add("Bộ lọc")
        .setOnMenuItemClickListener(
            item -> {
              filters();
              return true;
            });
    String form = "fridge";
    if (form != null)
      toolbar
          .getMenu()
          .add("Thêm")
          .setIcon(R.drawable.ic_camera)
          .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS|android.view.MenuItem.SHOW_AS_ACTION_WITH_TEXT)
          .setOnMenuItemClickListener(
              item -> {
                startActivity(new Intent(this,IngredientRecognitionActivity.class).putExtra("camera",true));
                return true;
              });
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(Ui.dp(FridgeActivity.this, 20), 0, Ui.dp(FridgeActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(FridgeActivity.this, 52));
      search.addTextChangedListener(
          new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            public void afterTextChanged(Editable s) {}

            public void onTextChanged(CharSequence s, int a, int b, int c) {
              model.query = s.toString().trim();
              searchHandler.removeCallbacksAndMessages(null);
              renderItems();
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
          new androidx.recyclerview.widget.GridLayoutManager(FridgeActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(FridgeActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(FridgeActivity.this, 16));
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
            FridgeActivity.this,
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
                model.removalKeys.clear();model.removalBodies.clear();
                Toast.makeText(FridgeActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      FridgeActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(FridgeActivity.this)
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
                                    FridgeActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  FridgeActivity.this.finish();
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
        FridgeActivity.this,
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
    return ((((((true))))));
  }

  private String extraTitle() {

    return title();
  }

  private String title() {

    return "Tủ lạnh của bạn";
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(FridgeActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            FridgeActivity.this,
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
      page(api().fridge(model.categoryId, model.status));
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
    return "Chưa có nguyên liệu. Bấm camera để thêm vào tủ.";
  }

  private void perform(Call<Envelope> call, String message) {
    RequestModel.State<Envelope> state = model.<Envelope>slot("mutation").value();
    if (state != null && state.loading) return;
    model.mutationMessage = message;
    model.run("mutation", call);
  }

  private void edit(String form, Object value) {
    FormNavigator.open(FridgeActivity.this, form, value);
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
    values.sort(
        (left, right) -> {
          Ingredient a = (Ingredient) left, b = (Ingredient) right;
          if (model.sort.equals("newest")) return Long.compare(b.id, a.id);
          if (model.sort.equals("name"))
            return java.text.Collator.getInstance(new Locale("vi")).compare(a.name, b.name);
          return Comparator.nullsLast(String::compareTo).compare(a.expiresAt, b.expiresAt);
        });
    for (Object value : values) {
      {
        Ingredient item = (Ingredient) value;
        {
          if(!FridgeSelection.includes(item,model.ingredientGroup,model.query))continue;
          String status =
              "EXPIRED".equals(item.expiryStatus)
                  ? "Đã hết hạn"
                  : "EXPIRING_SOON".equals(item.expiryStatus)
                      ? "Sắp hết hạn"
                      : "NO_EXPIRY".equals(item.expiryStatus) ? "Không hạn dùng" : "Còn hạn";
          if (item.quantity != null && item.quantity <= 0) status = "Đã dùng hết";
          String shortExpiry=item.expiresAt==null?"": " · "+("EXPIRED".equals(item.expiryStatus)?"Hết hạn":"Hạn "+Formats.date(item.expiresAt));
          Row row=new Row("fridge:"+item.id,item.name,amount(item)+shortExpiry+(item.reservedQuantity>0?" · Đã dành "+amount(item.reservedQuantity,item.unit):"")).compact().tap(()->ingredientActions(item));
          if ("EXPIRED".equals(item.expiryStatus)) row.danger();
          row.warning("EXPIRING_SOON".equals(item.expiryStatus));
          rows.add(row);
        }
      }
    }
    rows(rows);
    if(clearButton!=null){clearButton.setText(clearTitle());clearButton.setEnabled(!rows.isEmpty());}
  }
  private String clearTitle(){return "ALL".equals(model.ingredientGroup)?"Dọn hết tủ lạnh":"Dọn nhóm "+FridgeSelection.label(model.ingredientGroup);}
  private void clearVisible(){
    com.google.gson.JsonArray selected=new com.google.gson.JsonArray();
    for(Object value:model.items){Ingredient item=(Ingredient)value;if(!FridgeSelection.includes(item,model.ingredientGroup,model.query))continue;
      com.google.gson.JsonObject row=new com.google.gson.JsonObject();row.addProperty("id",item.id);row.addProperty("quantity",item.quantity);row.addProperty("unit",item.unit);
      if(item.expiresAt==null)row.add("expiresAt",com.google.gson.JsonNull.INSTANCE);else row.addProperty("expiresAt",item.expiresAt);
      selected.add(row);
    }
    if(selected.size()==0){Ui.info(this,"Không có nguyên liệu","Phạm vi đang xem không có lô để dọn.");return;}
    String scope=FridgeSelection.label(model.ingredientGroup),query=model.query;
    com.google.gson.JsonObject command=new com.google.gson.JsonObject();command.add("items",selected);
    LinearLayout body=Ui.column(this);body.setPadding(Ui.dp(this,20),0,Ui.dp(this,20),0);
    body.addView(Ui.text(this,"Xóa "+selected.size()+" lô đang hiển thị · "+scope+(query.isEmpty()?"":" · Tìm: "+query)+". Nhóm khác, lô bị bộ lọc ẩn và lô mới thêm được giữ nguyên. Không xóa lịch nấu, thực đơn hoặc tủ chung.",14,false));
    Ui.Field confirmation=Ui.field(body,"Gõ XÓA để xác nhận",android.text.InputType.TYPE_CLASS_TEXT);
    androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(this).setTitle(clearTitle()).setView(body).setNegativeButton("Giữ lại",null).setPositiveButton("Xóa các lô này",null).create();
    dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{
      if(!"XÓA".equals(confirmation.value())){confirmation.layout.setError("Gõ XÓA để xác nhận.");return;}
      dialog.dismiss();perform(api().clearFridge(command),"Đã dọn các lô đã xác nhận");
    }));dialog.show();
  }
  private String searchKey(String value){return java.text.Normalizer.normalize(value==null?"":value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').replace('Đ','D').toLowerCase(Locale.ROOT);}
  private void pantrySettings(){
    api().pantrySettings().enqueue(new retrofit2.Callback<com.google.gson.JsonObject>(){
      public void onResponse(Call<com.google.gson.JsonObject> call,retrofit2.Response<com.google.gson.JsonObject> response){
        if(isFinishing()||isDestroyed())return;
        if(!response.isSuccessful()||response.body()==null){showError(RetrofitClient.message(response));return;}
        android.widget.CheckBox enabled=new android.widget.CheckBox(FridgeActivity.this);
        enabled.setText("Xem gạo, gia vị, tỏi, hành, tiêu, ớt là có sẵn");enabled.setChecked(response.body().get("pantryEnabled").getAsBoolean());
        enabled.setPadding(Ui.dp(FridgeActivity.this,20),Ui.dp(FridgeActivity.this,12),Ui.dp(FridgeActivity.this,20),Ui.dp(FridgeActivity.this,12));
        new MaterialAlertDialogBuilder(FridgeActivity.this).setTitle("Đồ bếp luôn có").setMessage("Bếp không bắt nhập lượng hoặc nhắc mua các món cơ bản này. Tắt nếu muốn theo dõi từng lượng thật.").setView(enabled).setNegativeButton("Đóng",null).setPositiveButton("Lưu",(d,w)->{
          com.google.gson.JsonObject body=new com.google.gson.JsonObject();body.addProperty("pantryEnabled",enabled.isChecked());perform(api().pantrySettings(body),"Đã lưu cách tính đồ bếp");
        }).show();
      }
      public void onFailure(Call<com.google.gson.JsonObject> call,Throwable error){if(!isFinishing()&&!isDestroyed())showError("Chưa kết nối được. Thử lại nhé.");}
    });
  }
  private String groupOf(Ingredient item){
    if(item.displayGroup!=null&&!"OTHER".equals(item.displayGroup))return item.displayGroup;
    String category=searchKey(item.categoryName);
    if(category.contains("trai cay"))return "FRUIT";if(category.equals("rau"))return "VEGETABLE";
    if(category.contains("hai san"))return "SEAFOOD";if(category.equals("thit"))return "MEAT";
    if(category.contains("sua")||category.equals("trung"))return "DAIRY";
    if(category.contains("gia vi")||category.contains("tinh bot")||category.contains("hat"))return "STAPLE";
    return "OTHER";
  }
  private void addGroupChips(LinearLayout root){
    android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
    com.google.android.material.chip.ChipGroup chips=new com.google.android.material.chip.ChipGroup(this);chips.setSingleLine(true);chips.setSingleSelection(true);chips.setSelectionRequired(true);chips.setPadding(Ui.dp(this,16),0,Ui.dp(this,16),0);
    String[] labels={"Tất cả","Trái cây","Rau củ","Thịt","Hải sản","Trứng, sữa","Đồ khô, gia vị","Khác"};
    String[] codes={"ALL","FRUIT","VEGETABLE","MEAT","SEAFOOD","DAIRY","STAPLE","OTHER"};
    for(int i=0;i<labels.length;i++){final String code=codes[i];com.google.android.material.chip.Chip chip=new com.google.android.material.chip.Chip(this);chip.setText(labels[i]);chip.setCheckable(true);chip.setChecked(code.equals(model.ingredientGroup));chip.setOnCheckedChangeListener((b,checked)->{if(checked){model.ingredientGroup=code;if(adapter!=null)renderItems();}});chips.addView(chip);}
    scroll.addView(chips);root.addView(scroll);
  }
  private void ingredientActions(Ingredient item){
    String[] actions=item.selectionTip==null?new String[]{"Sửa lượng hoặc hạn dùng","Đã dùng một phần","Không còn trong tủ"}:new String[]{"Sửa lượng hoặc hạn dùng","Đã dùng một phần","Không còn trong tủ","Mẹo chọn khi mua"};
    new MaterialAlertDialogBuilder(this).setTitle(item.name+" · "+amount(item)).setItems(actions,(d,index)->{
      if(index==0)edit("fridge",item);
      else if(index==1)edit("adjust",item);
      else if(index==3)Ui.info(this,"Mẹo chọn "+item.name,item.selectionTip);
      else new MaterialAlertDialogBuilder(this).setTitle("Không còn "+item.name+" trong tủ").setItems(new String[]{"Đã dùng","Hết hạn","Bị hỏng","Bỏ khỏi tủ / lý do khác"},(choice,reason)->{
        com.google.gson.JsonObject body=new com.google.gson.JsonObject();body.addProperty("quantity",item.quantity);body.addProperty("reason",new String[]{"USED","EXPIRED","SPOILED","OTHER"}[reason]);
        String previous=model.removalBodies.putIfAbsent(item.id,body.toString());
        if(previous!=null&&!previous.equals(body.toString())){Ui.info(this,"Cần kiểm tra kết quả","Lần gửi trước chưa rõ kết quả. Giữ nguyên lý do/lượng để thử lại hoặc tải lại tủ trước khi đổi.");return;}
        String key=model.removalKeys.computeIfAbsent(item.id,ignored->java.util.UUID.randomUUID().toString());
        perform(api().adjust(item.id,key,body),"Đã bỏ khỏi tủ");
      }).setNegativeButton("Giữ lại",null).show();
    }).setNegativeButton("Đóng",null).show();
  }

  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void filters() {
    new MaterialAlertDialogBuilder(FridgeActivity.this)
        .setTitle("Lọc tủ lạnh")
        .setItems(
            new String[] {
              "Tất cả lô",
              "Còn hạn",
              "Sắp hết hạn (3 ngày)",
              "Đã hết hạn",
              "Không hạn dùng",
              "Chọn nhóm nguyên liệu",
              "Bỏ lọc nhóm"
            },
            (dialog, index) -> {
              if (index == 5)
                Pickers.show(
                    activity(),
                    "Nhóm nguyên liệu",
                    query -> api().categories(),
                    item -> item.name,
                    item -> {
                      model.categoryId = item.id;
                      load(1);
                    });
              else {
                if (index == 6) model.categoryId = null;
                else
                  model.status =
                      new String[] {null, "FRESH", "EXPIRING_SOON", "EXPIRED", "NO_EXPIRY"}[index];
                load(1);
              }
            })
        .show();
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
