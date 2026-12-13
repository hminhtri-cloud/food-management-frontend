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
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;

public final class ShoppingListActivity extends SessionActivity {
  private ScreenModel model;
  private RetrofitClient client;
  private FoodApp app;
  private final String screen = "shopping";
  private long entityId;
  private RowsAdapter adapter;
  private ProgressBar progress;
  private TextView banner, empty;
  private MaterialButton retry, more, dishTypeButton;
  private SwipeRefreshLayout swipe;
  private Handler searchHandler;
  private boolean collecting;

  private AppCompatActivity activity() {
    return (AppCompatActivity) ShoppingListActivity.this;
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
    setContentView(R.layout.activity_shopping_list);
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
    {
      LinearLayout actions = Ui.column(ShoppingListActivity.this);
      actions.setPadding(
          Ui.dp(ShoppingListActivity.this, 16), 0, Ui.dp(ShoppingListActivity.this, 16), 0);
      actions.addView(
          Ui.button(
              ShoppingListActivity.this,
              "Đã mua đủ — thêm vào tủ",
              this::completeShopping),
          Ui.match());
      root.addView(actions);
      toolbar.getMenu().add("Chọn một vài mục").setOnMenuItemClickListener(item->{FormNavigator.open(this,"moveMany",null);return true;});
      toolbar
          .getMenu()
          .add("Chia sẻ danh sách")
          .setOnMenuItemClickListener(
              item -> {
                shareShopping();
                return true;
              });
    }
    toolbar
        .getMenu()
        .add("Bộ lọc")
        .setOnMenuItemClickListener(
            item -> {
              filters();
              return true;
            });
    String form = "shopping";
    if (form != null)
      toolbar
          .getMenu()
          .add("Thêm")
          .setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM)
          .setOnMenuItemClickListener(
              item -> {
                FormNavigator.open(ShoppingListActivity.this, form, null);
                return true;
              });
    if (searchable()) {
      EditText search = findViewById(R.id.edtSearch);
      search.setVisibility(View.VISIBLE);
      search.setHint("Tìm theo tên");
      search.setText(model.query);
      search.setSingleLine(true);
      search.setPadding(
          Ui.dp(ShoppingListActivity.this, 20), 0, Ui.dp(ShoppingListActivity.this, 20), 0);
      search.setMinHeight(Ui.dp(ShoppingListActivity.this, 52));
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
          new androidx.recyclerview.widget.GridLayoutManager(ShoppingListActivity.this, 2);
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
    } else list.setLayoutManager(new LinearLayoutManager(ShoppingListActivity.this));
    list.setAdapter(adapter);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, Ui.dp(ShoppingListActivity.this, 16));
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
            ShoppingListActivity.this,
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
                if("Đã mua đủ và thêm vào tủ".equals(model.mutationMessage))model.checkoutBody=null;
                Toast.makeText(ShoppingListActivity.this, model.mutationMessage, Toast.LENGTH_SHORT)
                    .show();
                if (result.data.warnings != null && !result.data.warnings.isEmpty())
                  Ui.info(
                      ShoppingListActivity.this,
                      "Có mục cần nhập lượng thủ công",
                      "Chỉ gom phần có định lượng. "
                          + result.data.warnings.size()
                          + " mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi"
                          + " đi chợ.");
                if (result.data.inviteCode != null) {
                  String code = result.data.inviteCode;
                  new MaterialAlertDialogBuilder(ShoppingListActivity.this)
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
                                    ShoppingListActivity.this.getSystemService(
                                        android.content.Context.CLIPBOARD_SERVICE);
                            clipboard.setPrimaryClip(
                                android.content.ClipData.newPlainText("Mã mời Bếp Nhà", code));
                          })
                      .setNegativeButton("Đóng", null)
                      .show();
                }
                if (model.closeOnSuccess) {
                  app.changed();
                  ShoppingListActivity.this.finish();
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
        ShoppingListActivity.this,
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
    return (((true)));
  }

  private String extraTitle() {

    return title();
  }

  private String title() {

    return "Danh sách mua sắm";
  }

  private <T> void page(Call<Page<T>> call) {
    model.<Page<T>>slot("list").data().removeObservers(ShoppingListActivity.this);
    model
        .<Page<T>>slot("list")
        .data()
        .observe(
            ShoppingListActivity.this,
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
      page(api().shopping(model.status == null ? "OPEN" : model.status, model.query, page, 20));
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
    return "Danh sách này đang trống. Thêm thủ công hoặc lấy nguyên liệu thiếu từ món ăn.";
  }

  private void perform(Call<Envelope> call, String message) {
    RequestModel.State<Envelope> state = model.<Envelope>slot("mutation").value();
    if (state != null && state.loading) return;
    model.mutationMessage = message;
    model.run("mutation", call);
  }

  private void edit(String form, Object value) {
    FormNavigator.open(ShoppingListActivity.this, form, value);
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
        Shopping item = (Shopping) value;
        Row row =new Row("shopping:"+item.id,item.name,amount(item.quantity,item.unit)+(item.movedAt!=null?" · Đã vào tủ":item.purchased?" · Đã mua":"")).compact().tap(()->shoppingActions(item));
        rows.add(row);
      }
    }
    rows(rows);
  }

  private void shoppingActions(Shopping item){
    String[] labels=item.movedAt==null?new String[]{item.purchased?"Bỏ đánh dấu đã mua":"Đánh dấu đã mua","Đưa vào tủ","Sửa","Xóa mục"}:new String[]{"Xóa mục"};
    new MaterialAlertDialogBuilder(this).setTitle(item.name+" · "+amount(item.quantity,item.unit)).setItems(labels,(d,index)->{
      if(item.movedAt!=null||index==3)Ui.confirm(this,"Xóa khỏi danh sách mua?","Đồ đã vào tủ vẫn được giữ lại.",()->perform(api().deleteShopping(item.id),"Đã xóa mục mua"));
      else if(index==0){JsonObject body=new JsonObject();body.addProperty("purchased",!item.purchased);perform(api().editShopping(item.id,body),"Đã cập nhật");}
      else if(index==1)edit("move",item);else edit("shopping",item);
    }).setNegativeButton("Đóng",null).show();
  }
  private void completeShopping(){
    if(collecting)return;
    RequestModel.State<?> mutation=model.slot("mutation").value();if(mutation!=null&&mutation.loading)return;
    if(model.checkoutBody!=null){
      Ui.confirm(this,"Kiểm tra lần thêm trước?","Gửi lại cùng danh sách để xác nhận. Những mục đã vào tủ sẽ không được thêm lần nữa.",()->perform(api().moveMany(com.google.gson.JsonParser.parseString(model.checkoutBody).getAsJsonObject()),"Đã mua đủ và thêm vào tủ"));return;
    }
    collecting=true;progress.setVisibility(View.VISIBLE);
    ApiService source=api();new Thread(()->{
      try{
        java.util.LinkedHashMap<Long,Shopping> snapshot=new java.util.LinkedHashMap<>();
        for(int index=1;index<=5;index++){
          retrofit2.Response<Page<Shopping>> response=source.shopping("OPEN",null,index,100).execute();
          if(!response.isSuccessful()||response.body()==null)throw new IllegalArgumentException(RetrofitClient.message(response));
          Page<Shopping> data=response.body();
          if(data.pagination!=null&&data.pagination.total>500)throw new IllegalArgumentException("Danh sách hơn 500 mục. Chọn một vài mục để thêm trước.");
          for(Shopping item:data.values())snapshot.put(item.id,item);
          if(data.pagination==null||index>=data.pagination.totalPages)break;
        }
        List<Shopping> items=new ArrayList<>(snapshot.values());
        com.google.gson.JsonArray entries=new com.google.gson.JsonArray();StringBuilder summary=new StringBuilder();
        for(Shopping item:items){JsonObject entry=new JsonObject();entry.addProperty("id",item.id);entry.addProperty("quantity",item.quantity);entries.add(entry);summary.append(item.name).append(": ").append(amount(item.quantity,item.unit)).append('\n');}
        JsonObject body=new JsonObject();body.add("items",entries);
        runOnUiThread(()->{
          collecting=false;if(isFinishing()||isDestroyed())return;progress.setVisibility(View.GONE);
          if(items.isEmpty()){Ui.info(this,"Đã đủ đồ","Không còn mục nào cần đưa vào tủ.");return;}
          TextView text=Ui.text(this,summary.toString()+"\nXác nhận đã mua đúng các lượng trên. Hạn dùng để trống; có thể thêm sau.",14,false);
          text.setPadding(Ui.dp(this,22),Ui.dp(this,8),Ui.dp(this,22),Ui.dp(this,8));android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(text);
          new MaterialAlertDialogBuilder(this).setTitle("Thêm "+items.size()+" mục vào tủ?").setView(scroll).setNegativeButton("Chưa mua đủ",null).setPositiveButton("Đã mua đủ",(dialog,which)->{
            model.checkoutBody=body.toString();perform(api().moveMany(body),"Đã mua đủ và thêm vào tủ");
          }).show();
        });
      }catch(Exception failure){runOnUiThread(()->{collecting=false;if(!isFinishing()&&!isDestroyed()){progress.setVisibility(View.GONE);showError(failure.getMessage());}});}
    },"shopping-checkout-preview").start();
  }
  private void share(String text) {
    startActivity(
        Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
            "Chia sẻ từ Bếp Nhà"));
  }

  private void shareShopping() {
    if (model.page < model.totalPages) {
      Ui.info(
          ShoppingListActivity.this,
          "Chưa tải hết danh sách",
          "Bấm Tải thêm để tải đầy đủ danh sách đang lọc trước khi chia sẻ.");
      return;
    }
    StringBuilder content = new StringBuilder("Danh sách mua sắm · Bếp Nhà\n");
    for (Object value : model.items) {
      Shopping item = (Shopping) value;
      content
          .append(
              item.movedAt != null ? "[Trong tủ] " : item.purchased ? "[Đã mua] " : "[Cần mua] ")
          .append(item.name)
          .append(" — ")
          .append(amount(item.quantity, item.unit))
          .append('\n');
    }
    if (model.items.isEmpty()) {
      Ui.info(
          ShoppingListActivity.this,
          "Danh sách trống",
          "Thêm nguyên liệu cần mua trước khi chia sẻ.");
      return;
    }
    share(content.toString());
  }

  private void filters() {
    Ui.choose(
        activity(),
        "Trạng thái mua sắm",
        new String[] {"Chưa chuyển vào tủ", "Cần mua", "Đã mua", "Đã chuyển", "Tất cả"},
        0,
        index -> {
          model.status = new String[] {"OPEN", "PENDING", "PURCHASED", "MOVED", "ALL"}[index];
          load(1);
        });
  }

  @Override
  public void onDestroy() {
    if (searchHandler != null) searchHandler.removeCallbacksAndMessages(null);
    super.onDestroy();
  }
}
