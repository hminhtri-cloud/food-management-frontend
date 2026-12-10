package vn.foodmanagement.app.features.workspace;

import vn.foodmanagement.app.core.state.ScreenModel;
import vn.foodmanagement.app.core.ui.Pickers;
import vn.foodmanagement.app.core.ui.Row;
import vn.foodmanagement.app.core.ui.RowsAdapter;
import vn.foodmanagement.app.core.ui.Ui;
import vn.foodmanagement.app.features.home.FeatureDirectory;
import vn.foodmanagement.app.features.planning.DayPlanActivity;
import vn.foodmanagement.app.features.recipes.RecipeActivity;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import vn.foodmanagement.app.FoodApp;
import vn.foodmanagement.app.R;
import vn.foodmanagement.app.core.network.Api;
import vn.foodmanagement.app.core.network.ApiClient;
import vn.foodmanagement.app.core.model.Models.*;
import vn.foodmanagement.app.core.state.RequestModel;
import vn.foodmanagement.app.core.util.Validation;
import vn.foodmanagement.app.core.util.Formats;
import vn.foodmanagement.app.core.catalog.DishTypes;
import vn.foodmanagement.app.core.notifications.Notifications;

public final class CollectionFragment extends Fragment {
    private ScreenModel model;
    private ApiClient client;
    private FoodApp app;
    private String screen;
    private long entityId;
    private RowsAdapter adapter;
    private ProgressBar progress;
    private TextView banner,empty;
    private MaterialButton retry,more,dishTypeButton;
    private SwipeRefreshLayout swipe;
    private Handler searchHandler;
    public static CollectionFragment create(String screen,long id) {
        CollectionFragment fragment=new CollectionFragment();Bundle args=new Bundle();args.putString("screen",screen);args.putLong("id",id);fragment.setArguments(args);return fragment;
    }
    private AppCompatActivity activity() { return (AppCompatActivity)requireActivity(); }
    private Api api() { return client.api(); }
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,@Nullable ViewGroup parent,@Nullable Bundle state) {
        app=(FoodApp)requireActivity().getApplication();client=app.client();screen=requireArguments().getString("screen","home");entityId=requireArguments().getLong("id");
        model=new ViewModelProvider(this).get(ScreenModel.class);searchHandler=new Handler(Looper.getMainLooper());
        LinearLayout root=Ui.column(requireContext());root.setBackgroundColor(Ui.color(requireContext(),R.color.surface));
        MaterialToolbar toolbar=Ui.toolbar(activity(),extraTitle(),requireActivity() instanceof FeatureActivity);root.addView(toolbar);
        toolbar.getMenu().add("Cập nhật").setOnMenuItemClickListener(item->{load(1);return true;});
        if(screen.equals("home")||screen.equals("account"))toolbar.getMenu().add("Tất cả").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS).setOnMenuItemClickListener(item->{FeatureActivity.open(requireActivity(),"features");return true;});
        if(screen.equals("favorites"))toolbar.getMenu().add("Lọc món").setOnMenuItemClickListener(item->{recipeFilters();return true;});
        if(screen.equals("fridge")||screen.equals("householdFridge"))toolbar.getMenu().add("Sắp xếp").setOnMenuItemClickListener(item->{Ui.choose(activity(),"Sắp xếp tủ lạnh",new String[]{"Hạn dùng gần nhất","Tên A–Z","Mới thêm trước"},model.sort.equals("name")?1:model.sort.equals("newest")?2:0,index->{model.sort=new String[]{"expiry","name","newest"}[index];renderItems();});return true;});
        if(screen.equals("fridge"))toolbar.getMenu().add("Nhận diện ảnh").setOnMenuItemClickListener(item->{IngredientRecognitionActivity.open(activity());return true;});
        if(screen.equals("shopping")){
            LinearLayout actions=Ui.column(requireContext());actions.setPadding(Ui.dp(requireContext(),16),0,Ui.dp(requireContext(),16),0);
            actions.addView(Ui.button(requireContext(),"Chọn nhiều mục → Đưa vào tủ",()->EditActivity.open(requireActivity(),"moveMany",null)),Ui.match());root.addView(actions);
            toolbar.getMenu().add("Chia sẻ danh sách").setOnMenuItemClickListener(item->{shareShopping();return true;});
        }
        if(screen.equals("households"))toolbar.getMenu().add("Tham gia").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM).setOnMenuItemClickListener(item->{edit("joinHousehold",null);return true;});
        if(screen.equals("householdFridge"))toolbar.getMenu().add("Thêm").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM).setOnMenuItemClickListener(item->{Ingredient draft=new Ingredient();draft.householdId=entityId;edit("householdFridge",draft);return true;});
        if(!client.session.admin()&&!screen.equals("shopping"))toolbar.getMenu().add("Mua sắm").setOnMenuItemClickListener(item->{FeatureActivity.open(requireActivity(),"shopping");return true;});
        if(screen.equals("recipes")){
            toolbar.getMenu().add("Yêu thích").setOnMenuItemClickListener(item->{FeatureActivity.open(requireActivity(),"favorites");return true;});
            toolbar.getMenu().add("Lọc món").setOnMenuItemClickListener(item->{recipeFilters();return true;});
        }
        if(screen.equals("fridge")||screen.equals("shopping")||screen.equals("adminUsers")||screen.equals("adminReviews"))toolbar.getMenu().add("Bộ lọc").setOnMenuItemClickListener(item->{filters();return true;});
        if(screen.equals("waste")||screen.equals("adjustments")||screen.equals("adminStats"))toolbar.getMenu().add("Khoảng ngày").setOnMenuItemClickListener(item->{period();return true;});
        String form=screen.equals("households")?"household":screen.equals("fridge")?"fridge":screen.equals("shopping")?"shopping":screen.equals("adminRecipes")?"adminRecipe":screen.equals("adminIngredients")?"adminIngredient":screen.equals("adminCategories")?"adminCategory":screen.equals("adminRegions")?"adminRegion":null;
        if(form!=null)toolbar.getMenu().add("Thêm").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM).setOnMenuItemClickListener(item->{EditActivity.open(requireActivity(),form,null);return true;});
        if(screen.equals("plans")){
            toolbar.getMenu().add("Soạn ngày").setShowAsActionFlags(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM).setOnMenuItemClickListener(item->{DayPlanActivity.open(requireActivity(),LocalDate.now().toString(),"LUNCH");return true;});
            LinearLayout weeks=Ui.row(requireContext());
            weeks.addView(Ui.outline(requireContext(),"‹ Tuần trước",()->week(-7)),new LinearLayout.LayoutParams(0,-2,1));
            weeks.addView(Ui.outline(requireContext(),"Tuần sau ›",()->week(7)),new LinearLayout.LayoutParams(0,-2,1));root.addView(weeks);
            toolbar.getMenu().add("Gom danh sách mua").setOnMenuItemClickListener(item->{JsonObject body=new JsonObject();body.addProperty("from",model.from);body.addProperty("to",model.to);perform(api().planShopping(body),"Đã đồng bộ nhu cầu mua cho tuần này");return true;});
            toolbar.getMenu().add("Tuần hiện tại").setOnMenuItemClickListener(item->{model.from=LocalDate.now().with(java.time.DayOfWeek.MONDAY).toString();model.to=LocalDate.parse(model.from).plusDays(6).toString();load(1);return true;});
            toolbar.getMenu().add("Chọn ngày").setOnMenuItemClickListener(item->{LinearLayout content=Ui.column(requireContext());Ui.Field day=Ui.date(content,"Một ngày trong tuần",model.from,false,activity());new MaterialAlertDialogBuilder(requireContext()).setTitle("Chuyển đến tuần").setView(content).setNegativeButton("Hủy",null).setPositiveButton("Mở",(d,w)->{model.from=LocalDate.parse(day.value()).with(java.time.DayOfWeek.MONDAY).toString();model.to=LocalDate.parse(model.from).plusDays(6).toString();load(1);}).show();return true;});
        }
        if(screen.equals("recipes")||screen.equals("favorites")||screen.equals("adminRecipes")){root.addView(Ui.cuisineTabs(requireContext(),model.cuisine,cuisine->{model.cuisine=cuisine;load(1);}));dishTypeButton=Ui.outline(requireContext(),"Loại món: "+(model.dishType==null?"Tất cả":DishTypes.label(model.dishType)),this::dishFilter);root.addView(dishTypeButton,Ui.match());}
        if(searchable()){
            EditText search=new EditText(requireContext());search.setHint("Tìm theo tên");search.setText(model.query);search.setSingleLine(true);search.setPadding(Ui.dp(requireContext(),20),0,Ui.dp(requireContext(),20),0);search.setMinHeight(Ui.dp(requireContext(),52));root.addView(search);
            search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable s){}public void onTextChanged(CharSequence s,int a,int b,int c){model.query=s.toString().trim();searchHandler.removeCallbacksAndMessages(null);if(screen.equals("fridge")||screen.equals("householdFridge")||screen.equals("reminders"))renderItems();else searchHandler.postDelayed(()->load(1),350);}});
        }
        banner=Ui.text(requireContext(),"",14,false);banner.setTextColor(Ui.color(requireContext(),R.color.danger));banner.setPadding(20,8,20,8);root.addView(banner);banner.setVisibility(View.GONE);
        progress=new ProgressBar(requireContext(),null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);root.addView(progress,Ui.match());progress.setVisibility(View.GONE);
        empty=Ui.text(requireContext(),"Đang tải dữ liệu…",17,false);empty.setPadding(24,24,24,24);root.addView(empty);
        retry=Ui.outline(requireContext(),"Thử lại",()->load(model.requestedPage));root.addView(retry,Ui.match());retry.setVisibility(View.GONE);
        swipe=new SwipeRefreshLayout(requireContext());RecyclerView list=new RecyclerView(requireContext());adapter=new RowsAdapter();
        int widthDp=getResources().getConfiguration().screenWidthDp;boolean statsGrid=screen.equals("adminStats")&&widthDp>=380&&getResources().getConfiguration().fontScale<=1.2f;
        boolean recipeGrid=(screen.equals("recipes")||screen.equals("favorites")||screen.equals("adminRecipes"))&&widthDp>=720;
        if(statsGrid||recipeGrid){androidx.recyclerview.widget.GridLayoutManager grid=new androidx.recyclerview.widget.GridLayoutManager(requireContext(),2);grid.setSpanSizeLookup(new androidx.recyclerview.widget.GridLayoutManager.SpanSizeLookup(){@Override public int getSpanSize(int position){if(position>=adapter.getCurrentList().size())return 2;String key=adapter.getCurrentList().get(position).key;if(statsGrid)return key.equals("period")||key.startsWith("rank:")?2:1;return key.startsWith("recipe:")?1:2;}});list.setLayoutManager(grid);}else list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);list.setClipToPadding(false);list.setPadding(0,0,0,Ui.dp(requireContext(),16));swipe.addView(list);root.addView(swipe,new LinearLayout.LayoutParams(-1,0,1));swipe.setOnRefreshListener(()->load(1));
        more=Ui.outline(requireContext(),"Tải thêm",()->load(model.page+1));LinearLayout.LayoutParams moreParams=Ui.match();moreParams.setMargins(Ui.dp(requireContext(),16),0,Ui.dp(requireContext(),16),Ui.dp(requireContext(),8));root.addView(more,moreParams);more.setVisibility(View.GONE);
        return root;
    }
    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle state) {
        model.<Envelope>slot("mutation").data().observe(getViewLifecycleOwner(),result->{
            adapter.setBusy(result.loading);
            if(result.loading){banner.setText("Đang xử lý…");banner.setVisibility(View.VISIBLE);return;}
            if(result.error!=null){model.closeOnSuccess=false;model.logoutOnSuccess=false;showError(result.error);return;}
            if(result.data!=null&&model.mutationHandled!=result.version){model.mutationHandled=result.version;Toast.makeText(requireContext(),model.mutationMessage,Toast.LENGTH_SHORT).show();
                if(result.data.warnings!=null&&!result.data.warnings.isEmpty())Ui.info(requireContext(),"Có mục cần nhập lượng thủ công","Chỉ gom phần có định lượng. "+result.data.warnings.size()+" mục chưa ghi đủ lượng; xem nguồn và kiểm tra danh sách mua trước khi đi chợ.");
                if(result.data.inviteCode!=null){String code=result.data.inviteCode;new MaterialAlertDialogBuilder(requireContext()).setTitle("Mã mời gia đình · 7 ngày").setMessage(code+"\n\nThành viên đăng nhập, mở Gia đình → Tham gia và nhập mã này. Tạo mã mới sẽ thu hồi mã cũ.").setPositiveButton("Chia sẻ",(d,w)->share("Mời tham gia gia đình trên Bếp Nhà. Mã mời: "+code)).setNeutralButton("Sao chép",(d,w)->{android.content.ClipboardManager clipboard=(android.content.ClipboardManager)requireContext().getSystemService(android.content.Context.CLIPBOARD_SERVICE);clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Mã mời Bếp Nhà",code));}).setNegativeButton("Đóng",null).show();}
                if(model.closeOnSuccess){app.changed();requireActivity().finish();return;}
                if(model.logoutOnSuccess)client.session.clear();else app.changed();}
        });
        long currentRevision=app.changes.getValue()==null?0:app.changes.getValue();
        boolean changed=model.observedRevision!=currentRevision;model.observedRevision=currentRevision;
        app.changes.observe(getViewLifecycleOwner(),revision->{if(model.observedRevision!=revision){model.observedRevision=revision;load(1);}});
        model.initialized=true;
        if(!changed&&!model.items.isEmpty()){page(null);renderItems();}else load(1);
    }
    private boolean searchable(){return screen.equals("householdFridge")||screen.equals("reminders")||screen.equals("fridge")||screen.equals("recipes")||screen.equals("favorites")||screen.equals("shopping")||screen.equals("history")||screen.startsWith("admin")&&!screen.equals("adminStats")&&!screen.equals("adminCatalog");}
    private String extraTitle(){switch(screen){case"features":return"Tất cả chức năng";case"households":return"Gia đình của tôi";case"household":return"Thành viên gia đình";case"householdFridge":return"Tủ lạnh gia đình";case"reminders":return"Nhắc hạn nguyên liệu";default:return title();}}
    private String title(){switch(screen){case"home":return"Bếp Nhà";case"fridge":return"Tủ lạnh của bạn";case"recipes":return"Hôm nay nấu gì?";case"plans":return"Thực đơn tuần";case"account":return"Tài khoản";case"favorites":return"Món yêu thích";case"shopping":return"Danh sách mua sắm";case"history":return"Lịch sử nấu ăn";case"adjustments":return"Lịch sử sử dụng & bỏ đi";case"waste":return"Giảm lãng phí";case"sessions":return"Thiết bị đăng nhập";case"reviews":return"Đánh giá món";case"adminStats":return"Tổng quan quản trị";case"adminCatalog":return"Quản lý danh mục";case"adminRecipes":return"Công thức";case"adminIngredients":return"Nguyên liệu chuẩn";case"adminCategories":return"Nhóm nguyên liệu";case"adminRegions":return"Vùng miền";case"adminUsers":return"Người dùng";case"adminReviews":return"Kiểm duyệt đánh giá";default:return"Bếp Nhà";}}
    private <T>T cached(String key){RequestModel.State<T> state=model.<T>slot(key).value();return state==null?null:state.data;}
    private <T>void single(String key,Call<T> call){model.<T>slot(key).data().removeObservers(getViewLifecycleOwner());model.<T>slot(key).data().observe(getViewLifecycleOwner(),state->{loading(state.loading);if(state.error!=null)showError(state.error);renderSpecial();});model.run(key,call);}
    private <T>void page(Call<Page<T>> call){
        model.<Page<T>>slot("list").data().removeObservers(getViewLifecycleOwner());model.<Page<T>>slot("list").data().observe(getViewLifecycleOwner(),state->{
            loading(state.loading);if(state.error!=null){showError(state.error);return;}
            if(state.loading&&model.items.isEmpty()){empty.setText("Đang tải dữ liệu…");empty.setVisibility(View.VISIBLE);return;}
            if(!state.loading&&state.data!=null&&model.handledVersion!=state.version){model.handledVersion=state.version;
                if(model.requestedPage==1)model.items.clear();model.items.addAll(state.data.values());model.page=model.requestedPage;
                model.total=state.data.pagination==null?model.items.size():state.data.pagination.total;model.totalPages=state.data.pagination==null?1:state.data.pagination.totalPages;}
            renderItems();
        });if(call!=null)model.run("list",call);
    }
    private void load(int page){if(!isAdded()||getView()==null)return;model.requestedPage=page;banner.setVisibility(View.GONE);retry.setVisibility(View.GONE);
        switch(screen){
            case"features":renderSpecial();break;
            case"households":page(api().households());break;
            case"household":single("household",api().household(entityId));break;
            case"householdFridge":page(api().householdFridge(entityId));break;
            case"reminders":page(api().fridge(null,null));break;
            case"home":single("summary",api().summary());single("suggestions",api().recommendationsByType("","all",1,true,null,"VIETNAMESE",1,4));break;
            case"account":if(!client.session.admin())single("profile",api().profile());else renderSpecial();break;
            case"fridge":page(api().fridge(model.categoryId,model.status));break;
            case"recipes":page(model.mode.equals("all")?api().recipesByType(model.query,model.regions(),model.servings,model.canCook,model.dishType,model.cuisine,page,20):api().recommendationsByType(model.query,model.regions(),model.servings,model.canCook,model.dishType,model.cuisine,page,20));break;
            case"favorites":page(api().favoritesByType(model.query,model.regions(),model.servings,model.canCook,model.dishType,model.cuisine,page,20));break;
            case"shopping":page(api().shopping(model.status==null?"OPEN":model.status,model.query,page,20));break;
            case"plans":page(api().plans(model.from,model.to,page,100));break;
            case"history":page(api().history(model.query,page,20));break;
            case"adjustments":page(api().adjustments(model.customPeriod?model.from:null,model.customPeriod?model.to:null,page,30));break;
            case"sessions":page(api().sessions());break;
            case"reviews":page(api().reviews(entityId,page,20));break;
            case"waste":single("waste",api().waste(model.customPeriod?model.from:null,model.customPeriod?model.to:null));break;
            case"adminCatalog":renderSpecial();break;
            case"adminStats":single("overview",api().overview(model.customPeriod?model.from:null,model.customPeriod?model.to:null));single("recipeStats",api().recipeStats(model.customPeriod?model.from:null,model.customPeriod?model.to:null,10));break;
            case"adminRecipes":page(api().adminRecipesByType(model.query,model.dishType,model.cuisine,page,20));break;
            case"adminIngredients":page(api().adminIngredients(model.query,page,30));break;
            case"adminCategories":page(api().adminNames("ingredient-categories",model.query,page,30));break;
            case"adminRegions":page(api().adminNames("regions",model.query,page,30));break;
            case"adminUsers":page(api().users(model.query,model.status,page,20));break;
            case"adminReviews":page(api().adminReviews(model.status==null?null:Boolean.valueOf(model.status),model.query,page,20));break;
            default:showError("Màn hình không hợp lệ");
        }
    }
    private void loading(boolean value){progress.setVisibility(value?View.VISIBLE:View.GONE);more.setEnabled(!value);if(!value)swipe.setRefreshing(false);}
    private void showError(String message){banner.setText(message);banner.setVisibility(View.VISIBLE);retry.setVisibility(View.VISIBLE);swipe.setRefreshing(false);if(model.items.isEmpty())empty.setText("Không tải được dữ liệu. Nội dung thật sẽ xuất hiện khi kết nối lại.");}
    private void rows(List<Row> rows){adapter.submitList(rows);empty.setVisibility(rows.isEmpty()?View.VISIBLE:View.GONE);if(rows.isEmpty())empty.setText(emptyText());boolean special=screen.equals("features")||screen.equals("household")||screen.equals("home")||screen.equals("account")||screen.equals("waste")||screen.equals("adminCatalog")||screen.equals("adminStats");more.setVisibility(!special&&model.page<model.totalPages?View.VISIBLE:View.GONE);}
    private String emptyText(){if(screen.equals("fridge"))return"Tủ lạnh đang trống hoặc chưa có nguyên liệu khớp bộ lọc. Bấm Thêm để bắt đầu.";if(screen.equals("shopping"))return"Danh sách này đang trống. Thêm thủ công hoặc lấy nguyên liệu thiếu từ món ăn.";if(screen.equals("plans"))return"Chưa có món trong tuần "+model.from+" — "+model.to+". Bấm Thêm để lên thực đơn.";return"Chưa có dữ liệu phù hợp. Bạn có thể đổi bộ lọc hoặc kéo xuống để cập nhật.";}
    private void perform(Call<Envelope> call,String message){RequestModel.State<Envelope> state=model.<Envelope>slot("mutation").value();if(state!=null&&state.loading)return;model.mutationMessage=message;model.run("mutation",call);}
    private void edit(String form,Object value){EditActivity.open(requireActivity(),form,value);}
    private void openRecipe(Recipe recipe){RecipeActivity.open(requireActivity(),recipe.id,model.servings);}
    private String amount(double value,String unit){return Validation.number(value)+" "+(unit==null?"":unit);}
    private String amount(Ingredient value){return value.quantity==null?"Chưa có định lượng":amount(value.quantity,value.unit);}
    private String meal(String meal){return"BREAKFAST".equals(meal)?"Bữa sáng":"LUNCH".equals(meal)?"Bữa trưa":"DINNER".equals(meal)?"Bữa tối":"Bữa phụ";}
    private Row recipeRow(Recipe recipe){Row row=new Row("recipe:"+recipe.id,recipe.name,DishTypes.label(recipe.dishType)+" · "+(recipe.regionName==null?"":recipe.regionName+" · ")+"Khớp "+recipe.matchPercentage+"% theo loại nguyên liệu\n"+(recipe.canCook?"Đủ định lượng cho "+model.servings+" phần cơ sở":"Cần kiểm tra định lượng còn thiếu")+(Boolean.FALSE.equals(recipe.matchesPreferences)?"\n⚠ Có nguyên liệu trùng danh sách kiêng / dị ứng":""))
        .image(client.imageUrl(recipe.imageUrl)).badge(recipe.shouldCookSoon?"Ưu tiên dùng đồ sắp hết hạn":recipe.canCook?"Có thể nấu":"Khám phá món mới").warning(recipe.shouldCookSoon).tap(()->openRecipe(recipe))
        .action(recipe.isFavorite?"♥ Bỏ yêu thích":"♡ Lưu yêu thích",()->perform(recipe.isFavorite?api().unfavorite(recipe.id):api().favorite(recipe.id),"Đã cập nhật yêu thích"));if(Boolean.FALSE.equals(recipe.matchesPreferences))row.danger();return row;}
    private void renderItems(){List<Row> rows=new ArrayList<>();
        if(screen.equals("plans")){renderPlans(rows);rows(rows);return;}
        if(screen.equals("reminders"))rows.add(new Row("reminder-info","Nhắc hạn từ tủ lạnh hiện tại","Lô sắp hết hạn trong 3 ngày và lô đã hết hạn. Kéo xuống để cập nhật.").action("Cài đặt nhắc hạn",()->edit("notifications",null)));
        List<Object> values=new ArrayList<>(model.items);
        if(screen.equals("fridge")||screen.equals("householdFridge")||screen.equals("reminders"))values.sort((left,right)->{
            Ingredient a=(Ingredient)left,b=(Ingredient)right;
            if(model.sort.equals("newest"))return Long.compare(b.id,a.id);
            if(model.sort.equals("name"))return java.text.Collator.getInstance(new Locale("vi")).compare(a.name,b.name);
            return Comparator.nullsLast(String::compareTo).compare(a.expiresAt,b.expiresAt);
        });
        if(screen.equals("plans"))rows.add(new Row("week","Tuần của bạn",model.from+" → "+model.to));
        if(screen.equals("plans")&&model.items.isEmpty())rows.add(new Row("empty-plan","Chưa có món trong tuần này","Lên kế hoạch để gom nguyên liệu cần mua cho nhiều bữa.").action("Thêm món vào thực đơn",()->edit("plan",null)));
        for(Object value:values){
            if(value instanceof Ingredient){Ingredient item=(Ingredient)value;
                if(screen.equals("householdFridge")){
                    if(item.name!=null&&!item.name.toLowerCase(Locale.ROOT).contains(model.query.toLowerCase(Locale.ROOT)))continue;
                    item.householdId=entityId;rows.add(new Row("shared:"+item.id,item.name,amount(item)+"\nHạn dùng: "+Formats.date(item.expiresAt)).badge("EXPIRED".equals(item.expiryStatus)?"Đã hết hạn":"EXPIRING_SOON".equals(item.expiryStatus)?"Sắp hết hạn":"Tủ chung").warning("EXPIRING_SOON".equals(item.expiryStatus)).action("Cập nhật số lượng / hạn dùng",()->edit("householdFridge",item)).action("Xóa lô",()->Ui.confirm(requireContext(),"Xóa lô trong tủ chung?","Mọi thành viên sẽ thấy thay đổi này.",()->perform(api().deleteHouseholdFridge(entityId,item.id),"Đã xóa lô tủ chung"))));
                }else if(screen.equals("fridge")||screen.equals("reminders")){
                    if(screen.equals("reminders")&&(!"EXPIRED".equals(item.expiryStatus)&&!"EXPIRING_SOON".equals(item.expiryStatus)||item.quantity==null||item.quantity<=0))continue;
                    if(item.name!=null&&!item.name.toLowerCase(Locale.ROOT).contains(model.query.toLowerCase(Locale.ROOT)))continue;
                    String status="EXPIRED".equals(item.expiryStatus)?"Đã hết hạn":"EXPIRING_SOON".equals(item.expiryStatus)?"Sắp hết hạn":"NO_EXPIRY".equals(item.expiryStatus)?"Không hạn dùng":"Còn hạn";
                    if(item.quantity!=null&&item.quantity<=0)status="Đã dùng hết";
                    Row row=new Row("fridge:"+item.id,item.name,amount(item)+" · "+(item.categoryName==null?"Chưa phân nhóm":item.categoryName)+"\nHạn dùng: "+Formats.date(item.expiresAt)+(item.reservedQuantity>0?"\nĐã dành cho thực đơn: "+amount(item.reservedQuantity,item.unit)+" · Còn tự do: "+amount(item.freeQuantity,item.unit):"\n"+(item.quantity!=null&&item.quantity<=0?"Không còn lượng sẵn có":"EXPIRED".equals(item.expiryStatus)?"Không dùng để tính gợi ý / giữ chỗ":"Sẵn có · Chưa dành cho thực đơn"))).badge(status+(item.reservedQuantity>0?" · Đã dành":"")).tap(()->edit("fridge",item));
                    if("EXPIRED".equals(item.expiryStatus))row.danger();row.warning("EXPIRING_SOON".equals(item.expiryStatus));row.action("Sửa số lượng / hạn dùng",()->edit("fridge",item)).action("Đã dùng / Bỏ đi",()->edit("adjust",item));
                    row.action("Xóa lô",()->Ui.confirm(requireContext(),"Xóa lô nguyên liệu?","Nếu bạn đã dùng hoặc bỏ đi, hãy chọn ghi nhận để giữ số liệu thống kê.",()->perform(api().deleteFridge(item.id),"Đã xóa lô")));rows.add(row);
                }else rows.add(new Row("ingredient:"+item.id,item.name,"Đơn vị gợi ý: "+(item.defaultUnit==null?"Chưa đặt":item.defaultUnit)).action("Chỉnh sửa",()->edit("adminIngredient",item)).action("Xóa",()->deleteCatalog("ingredients",item.id)));
            }else if(value instanceof Household){Household item=(Household)value;
                rows.add(new Row("household:"+item.id,item.name,item.memberCount+" thành viên").badge(item.ownerId==client.session.userId()?"Bạn là chủ gia đình":"Thành viên").action("Tủ lạnh chung",()->FeatureActivity.open(requireActivity(),"householdFridge",item.id)).action("Thành viên & quản lý",()->FeatureActivity.open(requireActivity(),"household",item.id)));
            }else if(value instanceof Recipe){Recipe item=(Recipe)value;
                if(screen.equals("adminRecipes"))rows.add(new Row("recipe:"+item.id,item.name,DishTypes.label(item.dishType)+" · Slug: "+item.slug).image(client.imageUrl(item.imageUrl)).action("Chỉnh sửa công thức",()->edit("adminRecipe",item)).action("Xóa",()->Ui.confirm(requireContext(),"Xóa công thức?","Liên kết nguyên liệu, yêu thích và lượt xem của món cũng bị xóa.",()->perform(api().deleteRecipe(item.id),"Đã xóa công thức"))));
                else rows.add(recipeRow(item));
            }else if(value instanceof Shopping){Shopping item=(Shopping)value;
                Row row=new Row("shopping:"+item.id,item.name,amount(item.quantity,item.unit)).badge(item.movedAt!=null?"Đã đưa vào tủ":item.purchased?"Đã mua":"Cần mua");
                if(item.movedAt==null){JsonObject toggle=new JsonObject();toggle.addProperty("purchased",!item.purchased);row.action(item.purchased?"Bỏ đánh dấu đã mua":"Đánh dấu đã mua",()->perform(api().editShopping(item.id,toggle),"Đã cập nhật mục mua"));row.action("Đưa vào tủ",()->edit("move",item)).action("Sửa",()->edit("shopping",item));}
                row.action("Xóa mục",()->Ui.confirm(requireContext(),"Xóa mục mua?","Thao tác này không xóa lô đã chuyển vào tủ.",()->perform(api().deleteShopping(item.id),"Đã xóa mục mua")));rows.add(row);
            }else if(value instanceof Plan){Plan item=(Plan)value;
                rows.add(new Row("plan:"+item.id,item.recipeName,Formats.date(item.plannedDate)+" · "+meal(item.meal)+" · "+item.servings+" phần cơ sở"+(item.note==null?"":"\n"+item.note)).badge(item.recipeId==null?"Công thức đã bị xóa":"Đã lên kế hoạch").action("Sửa thực đơn",()->edit("plan",item)).action("Xóa khỏi thực đơn",()->perform(api().deletePlan(item.id),"Đã xóa khỏi thực đơn")));
            }else if(value instanceof Cooking){Cooking item=(Cooking)value;rows.add(new Row("cooking:"+item.id,item.recipeName,Formats.moment(item.createdAt)+" · "+item.servings+" phần cơ sở"+(item.note==null?"":"\n"+item.note)).action("Xem lượng thực tế đã dùng",()->cookingDetail(item.id)));
            }else if(value instanceof Adjustment){Adjustment item=(Adjustment)value;rows.add(new Row("adjust:"+item.id,item.ingredientName,amount(item.quantity,item.unit)+" · "+reason(item.reason)+"\n"+Formats.moment(item.createdAt)+(item.note==null?"":"\n"+item.note)));
            }else if(value instanceof Session){Session item=(Session)value;
                Row row=new Row("session:"+item.id,item.deviceName==null?"Thiết bị đăng nhập":item.deviceName,(item.userAgent==null?"":item.userAgent+"\n")+"Đăng nhập: "+Formats.moment(item.createdAt)+"\nHết hạn: "+Formats.moment(item.expiresAt)).badge(item.current?"Thiết bị hiện tại":"Phiên đang hoạt động");
                row.action("Đăng xuất phiên này",()->Ui.confirm(requireContext(),"Thu hồi phiên?",item.current?"Bạn sẽ cần đăng nhập lại trên thiết bị này.":"Phiên sẽ không thể tiếp tục truy cập.",()->{model.logoutOnSuccess=item.current;perform(api().revoke(item.id),"Đã thu hồi phiên");}));rows.add(row);
            }else if(value instanceof Review){Review item=(Review)value;
                Row row=new Row("review:"+item.id,"★ "+item.rating+"/5 · "+(item.authorName==null?"Người dùng":item.authorName),(item.comment==null?"Không có nhận xét":item.comment)+"\n"+Formats.moment(item.createdAt));
                if(screen.equals("adminReviews")){row.badge(item.visible?"Đang hiển thị":"Đã ẩn");JsonObject body=new JsonObject();body.addProperty("visible",!item.visible);row.action(item.visible?"Ẩn đánh giá":"Hiện đánh giá",()->perform(api().visibility(item.id,body),"Đã cập nhật trạng thái đánh giá"));}
                else if(item.isMine){item.recipeId=entityId;row.action("Sửa đánh giá",()->edit("review",item)).action("Xóa đánh giá",()->perform(api().deleteReview(entityId),"Đã xóa đánh giá"));}
                rows.add(row);
            }else if(value instanceof Named){Named item=(Named)value;String resource=screen.equals("adminCategories")?"ingredient-categories":"regions";rows.add(new Row("named:"+item.id,item.name,null).action("Sửa",()->edit(screen.equals("adminCategories")?"adminCategory":"adminRegion",item)).action("Xóa",()->deleteCatalog(resource,item.id)));
            }else if(value instanceof User){User item=(User)value;
                Row row=new Row("user:"+item.id,item.fullName==null?"Tài khoản #"+item.id:item.fullName,(item.email==null?"":item.email)+(item.phone==null?"":"\n"+item.phone)+"\nVai trò: "+item.role).badge(item.status);
                if(!"DELETED".equals(item.status)&&item.id!=client.session.userId()){JsonObject body=new JsonObject();body.addProperty("status","LOCKED".equals(item.status)?"ACTIVE":"LOCKED");row.action("LOCKED".equals(item.status)?"Mở khóa":"Khóa tài khoản",()->Ui.confirm(requireContext(),"Cập nhật tài khoản?","Khóa sẽ thu hồi refresh token và chặn truy cập của tài khoản.",()->perform(api().status(item.id,body),"Đã cập nhật tài khoản")));}rows.add(row);
            }
        }
        if(screen.equals("reminders")&&rows.size()==1)rows.add(new Row("reminder-empty","Chưa có nguyên liệu cần nhắc","Không có lô còn số lượng đã hết hạn hoặc sắp hết hạn khớp tìm kiếm."));
        if(screen.equals("households")&&rows.isEmpty())rows.add(new Row("family-empty","Tạo gian bếp gia đình","Cùng quản lý thành viên và nguyên liệu trong tủ chung.").action("Tạo gia đình",()->edit("household",null)).action("Tham gia bằng mã mời",()->edit("joinHousehold",null)));
        rows(rows);
    }
    private String reason(String value){return"USED".equals(value)?"Đã sử dụng":"EXPIRED".equals(value)?"Bỏ vì hết hạn":"SPOILED".equals(value)?"Bị hỏng":"Bỏ đi vì lý do khác";}
    private void renderSpecial(){List<Row> rows=new ArrayList<>();model.totalPages=1;
        if(screen.equals("features")){
            for(FeatureDirectory.Entry entry:FeatureDirectory.entries(client.session.admin()))rows.add(new Row("feature:"+entry.target,entry.title,entry.description).action("Mở "+entry.title,()->{if(entry.form)edit(entry.target,null);else FeatureActivity.open(requireActivity(),entry.target);}));
        }else if(screen.equals("household")){
            Envelope data=cached("household");if(data!=null&&data.household!=null){Household group=data.household;boolean owner=group.ownerId==client.session.userId();
                rows.add(new Row("group",group.name,"Tủ chung được lưu riêng với tủ cá nhân. Thay đổi có hiệu lực với tất cả thành viên.").action("Mở tủ lạnh gia đình",()->FeatureActivity.open(requireActivity(),"householdFridge",entityId)));
                if(owner)rows.add(new Row("invite","Mời thành viên","Mã mời có hiệu lực 7 ngày. Bất kỳ người có mã đều có thể tham gia, tối đa 100 thành viên.").action("Tạo mã mời & chia sẻ",()->perform(api().invite(entityId,new JsonObject()),"Đã tạo mã mời mới")).action("Thu hồi mã mời",()->perform(api().revokeInvite(entityId),"Đã thu hồi mã mời")).action("Đổi tên gia đình",()->edit("household",group)));
                if(data.members!=null)for(User member:data.members){Row row=new Row("member:"+member.id,member.fullName==null?"Thành viên #"+member.id:member.fullName,"Trạng thái: "+member.status).image(client.imageUrl(member.avatarUrl)).badge(member.id==group.ownerId?"Chủ gia đình":member.id==client.session.userId()?"Bạn":"Thành viên");
                    if(owner&&member.id!=group.ownerId){if("ACTIVE".equals(member.status))row.action("Chuyển quyền chủ gia đình",()->Ui.confirm(requireContext(),"Chuyển quyền?","Bạn sẽ trở thành thành viên thường. Mã mời cũ sẽ bị thu hồi.",()->{JsonObject command=new JsonObject();command.addProperty("userId",member.id);perform(api().transfer(entityId,command),"Đã chuyển quyền");}));row.action("Xóa khỏi gia đình",()->Ui.confirm(requireContext(),"Xóa thành viên?","Thành viên sẽ mất quyền truy cập tủ chung.",()->perform(api().removeMember(entityId,member.id),"Đã xóa thành viên")));}rows.add(row);}
                rows.add(new Row("leave",owner?"Xóa gia đình":"Rời gia đình",owner?"Xóa toàn bộ thành viên và nguyên liệu của tủ chung. Tủ cá nhân vẫn giữ nguyên.":"Bạn sẽ không còn truy cập được tủ chung.").action(owner?"Xóa gia đình":"Rời gia đình",()->Ui.confirm(requireContext(),owner?"Xóa gia đình?":"Rời gia đình?","Xác nhận thao tác với gia đình này.",()->{model.closeOnSuccess=true;perform(owner?api().deleteHousehold(entityId):api().removeMember(entityId,client.session.userId()),"Đã cập nhật gia đình");})));
            }
        }else if(screen.equals("home")){
            rows.add(new Row("hello","Chào "+client.session.name()+"!","Một bữa ngon bắt đầu từ những gì bạn đang có."));Summary summary=cached("summary");
            if(summary!=null){rows.add(new Row("summary",summary.totalItems+" lô nguyên liệu trong tủ",summary.expiringSoonItems+" sắp hết hạn · "+summary.expiredItems+" đã hết hạn\n"+summary.freshItems+" còn hạn · "+summary.noExpiryItems+" không hạn dùng").action("Mở tủ lạnh",()->FeatureActivity.open(requireActivity(),"fridge")));}
            rows.add(new Row("quick-actions","Tiện ích gian bếp","Mở nhanh các chức năng của Bếp Nhà.").action("Tất cả chức năng",()->FeatureActivity.open(requireActivity(),"features")).action("Nhắc hạn nguyên liệu",()->FeatureActivity.open(requireActivity(),"reminders")).action("Món yêu thích",()->FeatureActivity.open(requireActivity(),"favorites")).action("Gia đình & tủ chung",()->FeatureActivity.open(requireActivity(),"households")));
            rows.add(new Row("shop","Mua đủ, dùng hết","Gom nguyên liệu thiếu từ món ăn và chuyển đồ đã mua vào tủ.").action("Danh sách mua sắm",()->FeatureActivity.open(requireActivity(),"shopping")));
            Page<Recipe> suggestions=cached("suggestions");if(suggestions!=null){rows.add(new Row("suggest-title","Món có thể nấu ngay","Đã kiểm tra định lượng của tủ lạnh hiện tại."));for(Recipe recipe:suggestions.values())rows.add(recipeRow(recipe));if(suggestions.values().isEmpty())rows.add(new Row("no-suggestions","Chưa có món đủ định lượng","Thêm nguyên liệu hoặc khám phá món để biết cần mua gì. Có nguyên liệu không đồng nghĩa đủ lượng."));}
            rows.add(new Row("week-action","Lên thực đơn tuần","Giảm những lần nghĩ xem hôm nay ăn gì.").action("Mở thực đơn",()->FeatureActivity.open(requireActivity(),"plans")));
        }else if(screen.equals("account")){
            Envelope profile=cached("profile");User user=profile==null?null:profile.user;
            rows.add(new Row("profile",user!=null&&user.fullName!=null?user.fullName:client.session.name(),user==null?client.session.identifier():(user.email==null?"":user.email)+(user.phone==null?"":"\n"+user.phone)).image(user==null?null:client.imageUrl(user.avatarUrl)).badge(client.session.admin()?"Quản trị viên":"Gian bếp cá nhân"));
            if(!client.session.admin()&&user!=null){rows.add(new Row("profile-edit","Thông tin cá nhân","Tên, ảnh đại diện và liên hệ.").action("Sửa tên / ảnh",()->edit("profile",user)).action("Đổi email",()->edit("email",user)).action("Đổi số điện thoại",()->edit("phone",user)));
                rows.add(new Row("verification","Xác minh liên hệ",(user.emailVerifiedAt==null?"Email chưa xác minh":"Email đã xác minh")+"\n"+(user.phoneVerifiedAt==null?"SĐT chưa xác minh":"SĐT đã xác minh")).action("Xác minh email / SĐT",()->edit("verification",null)));}
            if(!client.session.admin()){
                rows.add(new Row("family","Gia đình & tủ chung","Tạo gia đình, mời thành viên và quản lý nguyên liệu chung.").action("Quản lý gia đình",()->FeatureActivity.open(requireActivity(),"households")));
                rows.add(new Row("saved","Món yêu thích & nhắc hạn","Các món đã lưu và nguyên liệu cần dùng sớm.").action("Món yêu thích",()->FeatureActivity.open(requireActivity(),"favorites")).action("Nhắc hạn nguyên liệu",()->FeatureActivity.open(requireActivity(),"reminders")));
                rows.add(new Row("preferences","Khẩu vị & nguyên liệu kiêng","Dùng tên nguyên liệu/nhóm từ danh mục để bộ lọc nhận diện đúng.").action("Chỉnh khẩu vị",()->edit("preferences",null)));
                rows.add(new Row("notification","Nhắc hạn dùng","Chọn giờ nhắc và kiểm tra quyền thông báo trên thiết bị.").action("Cài đặt thông báo",()->edit("notifications",null)));
                rows.add(new Row("history","Lịch sử nấu & sử dụng","Theo dõi các bữa đã nấu và lượng nguyên liệu đã dùng.").action("Lịch sử nấu ăn",()->FeatureActivity.open(requireActivity(),"history")).action("Lịch sử điều chỉnh",()->FeatureActivity.open(requireActivity(),"adjustments")).action("Thống kê lãng phí",()->FeatureActivity.open(requireActivity(),"waste")));
            }
            rows.add(new Row("security","Bảo mật tài khoản","Phiên đăng nhập, mật khẩu và thiết bị.").action("Đổi mật khẩu",()->edit("password",null)).action("Thiết bị đăng nhập",()->FeatureActivity.open(requireActivity(),"sessions")).action("Đăng xuất tất cả",()->edit("logoutAll",null)));
            rows.add(new Row("appearance","Giao diện","Hỗ trợ chế độ sáng / tối / theo hệ thống.").action("Chọn giao diện",this::theme));
            Row logout=new Row("logout","Đăng xuất",null).action("Đăng xuất thiết bị này",()->Ui.confirm(requireContext(),"Đăng xuất?","Phiên trên thiết bị sẽ được xóa an toàn.",()->Notifications.logout(app)));
            if(!client.session.admin())logout.action("Xóa tài khoản",()->edit("deleteAccount",null));rows.add(logout);
        }else if(screen.equals("waste")){
            Waste waste=cached("waste");if(waste!=null){rows.add(new Row("waste-total",waste.discardEvents+" lần ghi nhận bỏ đi",(model.customPeriod?Formats.date(model.from)+" → "+Formats.date(model.to):"30 ngày gần nhất")+" · Số lượng được tách theo nhóm đơn vị, không cộng g với ml hoặc cái."));int i=0;if(waste.groups!=null)for(WasteGroup group:waste.groups)rows.add(new Row("waste:"+(i++),group.categoryName==null?"Chưa phân nhóm":group.categoryName,amount(group.quantity,group.unit)+" · "+reason(group.reason)+"\n"+Formats.date(group.date)+" · "+group.events+" lần"));}
        }else if(screen.equals("adminCatalog")){
            rows.add(new Row("ingredients","Nguyên liệu chuẩn","Tên, nhóm và đơn vị gợi ý.").action("Quản lý nguyên liệu",()->FeatureActivity.open(requireActivity(),"adminIngredients")));
            rows.add(new Row("categories","Nhóm nguyên liệu","Nhóm đang được nguyên liệu tham chiếu sẽ không thể xóa.").action("Quản lý nhóm",()->FeatureActivity.open(requireActivity(),"adminCategories")));
            rows.add(new Row("regions","Vùng miền","Tên vùng và liên kết công thức.").action("Quản lý vùng",()->FeatureActivity.open(requireActivity(),"adminRegions")));
            rows.add(new Row("moderation","Đánh giá món","Ẩn hoặc hiện các nhận xét của người dùng.").action("Kiểm duyệt đánh giá",()->FeatureActivity.open(requireActivity(),"adminReviews")));
        }else if(screen.equals("adminStats")){
            rows.add(new Row("period","Khoảng hoạt động",model.customPeriod?Formats.date(model.from)+" → "+Formats.date(model.to):"30 ngày gần nhất theo UTC"));
            Overview overview=cached("overview");if(overview!=null&&overview.statistics!=null){String window=model.customPeriod?"khoảng đã chọn":"30 ngày";String[] keys={"totalUsers","activeUsers","lockedUsers","totalRecipes","totalIngredients","totalRegions","totalFavorites","recipeViews","recipeRecommendations"};String[] labels={"Tổng tài khoản (gồm đã xóa)","Đang hoạt động","Đang khóa","Công thức","Nguyên liệu chuẩn","Vùng miền","Lượt yêu thích hiện tại","Lượt xem · "+window,"Lượt gợi ý · "+window};for(int i=0;i<keys.length;i++)rows.add(new Row(keys[i],String.valueOf(overview.statistics.get(keys[i])),labels[i]));}
            RecipeStats stats=cached("recipeStats");
            if(stats!=null&&stats.topViewed!=null&&!stats.topViewed.isEmpty()){rows.add(new Row("rank:view-header","Món được xem nhiều nhất",null));int max=1;for(Rank rank:stats.topViewed)max=Math.max(max,rank.views);for(Rank rank:stats.topViewed)rows.add(new Row("rank:view:"+rank.id,rank.name,rank.views+" lượt xem · "+rank.recommendations+" lượt gợi ý").progress((int)(100L*rank.views/max)));}
            if(stats!=null&&stats.topRecommended!=null&&!stats.topRecommended.isEmpty()){rows.add(new Row("rank:recommend-header","Món được gợi ý nhiều nhất",null));int max=1;for(Rank rank:stats.topRecommended)max=Math.max(max,rank.recommendations);for(Rank rank:stats.topRecommended)rows.add(new Row("rank:recommend:"+rank.id,rank.name,rank.recommendations+" lượt xuất hiện trong gợi ý").progress((int)(100L*rank.recommendations/max)));}
        }
        rows(rows);
    }
    private void theme(){Ui.choose(activity(),"Giao diện",new String[]{"Theo hệ thống","Sáng","Tối"},0,index->{int value=index==0?AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM:index==1?AppCompatDelegate.MODE_NIGHT_NO:AppCompatDelegate.MODE_NIGHT_YES;requireContext().getSharedPreferences("appearance",0).edit().putInt("theme",value).apply();AppCompatDelegate.setDefaultNightMode(value);});}
    private void renderPlans(List<Row> rows){
        rows.add(new Row("week","Tuần của bạn",Formats.date(model.from)+" → "+Formats.date(model.to)).action("Gom nguyên liệu cần mua",()->{JsonObject command=new JsonObject();command.addProperty("from",model.from);command.addProperty("to",model.to);perform(api().planShopping(command),"Đã đồng bộ nhu cầu mua của tuần");}));
        String[] weekdays={"Thứ hai","Thứ ba","Thứ tư","Thứ năm","Thứ sáu","Thứ bảy","Chủ nhật"};
        for(int offset=0;offset<7;offset++){String day=LocalDate.parse(model.from).plusDays(offset).toString();Plan draft=new Plan();draft.plannedDate=day;draft.meal="DINNER";draft.servings=1;
            rows.add(new Row("day:"+day,weekdays[offset]+(day.equals(LocalDate.now().toString())?" · Hôm nay":""),Formats.date(day)).action("Soạn nhiều món / nhiều bữa",()->DayPlanActivity.open(requireActivity(),day,"LUNCH")));
            List<Plan> plans=new ArrayList<>();for(Object value:model.items){Plan item=(Plan)value;if(day.equals(item.plannedDate))plans.add(item);}plans.sort(Comparator.comparingInt(item->java.util.Arrays.asList("BREAKFAST","LUNCH","DINNER","SNACK").indexOf(item.meal)));
            String lastMeal=null;for(Plan item:plans){if(!item.meal.equals(lastMeal)){lastMeal=item.meal;String currentMeal=item.meal;int count=0;for(Plan value:plans)if(currentMeal.equals(value.meal))count++;rows.add(new Row("meal:"+day+":"+currentMeal,meal(currentMeal)+" · "+count+" món",null).action("Chọn nhiều món cho bữa này",()->DayPlanActivity.open(requireActivity(),day,currentMeal)));}Row row=new Row("plan:"+item.id,item.recipeName,DishTypes.label(item.dishType)+" · "+item.servings+" phần cơ sở"+(item.note==null?"":"\n"+item.note)).badge(item.cookingSessionId==null?"Đã lên kế hoạch":"Đã nấu · Đã giải phóng giữ chỗ");if(item.recipeId!=null)row.action("Mở món / Nấu bữa này",()->RecipeActivity.openPlan(requireActivity(),item));row.action("Chỉnh cả bữa",()->DayPlanActivity.open(requireActivity(),day,item.meal)).action("Xóa khỏi thực đơn",()->Ui.confirm(requireContext(),"Xóa khỏi thực đơn?",item.recipeName,()->perform(api().deletePlan(item.id),"Đã xóa khỏi thực đơn")));rows.add(row);}
        }
    }
    private void share(String text){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Chia sẻ từ Bếp Nhà"));}
    private void shareShopping(){if(model.page<model.totalPages){Ui.info(requireContext(),"Chưa tải hết danh sách","Bấm Tải thêm để tải đầy đủ danh sách đang lọc trước khi chia sẻ.");return;}StringBuilder content=new StringBuilder("Danh sách mua sắm · Bếp Nhà\n");for(Object value:model.items){Shopping item=(Shopping)value;content.append(item.movedAt!=null?"[Trong tủ] ":item.purchased?"[Đã mua] ":"[Cần mua] ").append(item.name).append(" — ").append(amount(item.quantity,item.unit)).append('\n');}if(model.items.isEmpty()){Ui.info(requireContext(),"Danh sách trống","Thêm nguyên liệu cần mua trước khi chia sẻ.");return;}share(content.toString());}
    private void period(){LinearLayout content=Ui.column(requireContext());content.setPadding(24,8,24,8);LocalDate today=LocalDate.now(java.time.ZoneOffset.UTC);
        Ui.Field from=Ui.date(content,"Từ ngày (UTC)",model.customPeriod?model.from:today.minusDays(29).toString(),false,activity());Ui.Field to=Ui.date(content,"Đến ngày (UTC)",model.customPeriod?model.to:today.toString(),false,activity());
        androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(requireContext()).setTitle("Khoảng thống kê").setView(content).setNeutralButton("Tháng này",(d,w)->{model.from=today.withDayOfMonth(1).toString();model.to=today.toString();model.customPeriod=true;load(1);}).setNegativeButton("Hủy",null).setPositiveButton("Áp dụng",null).create();dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{try{String a=Validation.date(from.value(),false),b=Validation.date(to.value(),false);long days=java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(a),LocalDate.parse(b));if(days<0||days>365)throw new IllegalArgumentException("Khoảng ngày tối đa 366 ngày, ngày kết thúc không trước ngày bắt đầu");model.from=a;model.to=b;model.customPeriod=true;dialog.dismiss();load(1);}catch(IllegalArgumentException error){from.layout.setError(error.getMessage());}}));dialog.show();
    }
    private void deleteCatalog(String resource,long id){Ui.confirm(requireContext(),"Xóa danh mục?","Chỉ xóa được khi dữ liệu không còn được sử dụng.",()->perform(api().deleteCatalog(resource,id),"Đã xóa danh mục"));}
    private void cookingDetail(long id){
        long expected=model.<Envelope>slot("detail").value()==null?1:model.<Envelope>slot("detail").value().version+1;
        model.<Envelope>slot("detail").data().removeObservers(getViewLifecycleOwner());model.<Envelope>slot("detail").data().observe(getViewLifecycleOwner(),state->{if(state.version<expected||state.loading)return;if(state.error!=null){showError(state.error);return;}if(state.data!=null&&state.data.session!=null&&model.detailHandled!=state.version){model.detailHandled=state.version;Cooking session=state.data.session;StringBuilder lines=new StringBuilder();if(session.consumptions!=null)for(Consumption item:session.consumptions)lines.append(item.ingredientName).append(": ").append(amount(item.quantity,item.unit)).append('\n');Ui.info(requireContext(),session.recipeName,lines.toString());}});model.run("detail",api().cooking(id));
    }
    private void week(int days){model.from=LocalDate.parse(model.from).plusDays(days).toString();model.to=LocalDate.parse(model.to).plusDays(days).toString();load(1);}
    private void filters(){
        if(screen.equals("fridge"))new MaterialAlertDialogBuilder(requireContext()).setTitle("Lọc tủ lạnh").setItems(new String[]{"Tất cả lô","Còn hạn","Sắp hết hạn (3 ngày)","Đã hết hạn","Không hạn dùng","Chọn nhóm nguyên liệu","Bỏ lọc nhóm"},(dialog,index)->{
            if(index==5)Pickers.show(activity(),"Nhóm nguyên liệu",query->api().categories(),item->item.name,item->{model.categoryId=item.id;load(1);});
            else{if(index==6)model.categoryId=null;else model.status=new String[]{null,"FRESH","EXPIRING_SOON","EXPIRED","NO_EXPIRY"}[index];load(1);}}).show();
        else if(screen.equals("shopping"))Ui.choose(activity(),"Trạng thái mua sắm",new String[]{"Chưa chuyển vào tủ","Cần mua","Đã mua","Đã chuyển","Tất cả"},0,index->{model.status=new String[]{"OPEN","PENDING","PURCHASED","MOVED","ALL"}[index];load(1);});
        else if(screen.equals("adminUsers"))Ui.choose(activity(),"Trạng thái tài khoản",new String[]{"Tất cả","Đang hoạt động","Đang khóa","Đã xóa"},0,index->{model.status=new String[]{null,"ACTIVE","LOCKED","DELETED"}[index];load(1);});
        else Ui.choose(activity(),"Trạng thái đánh giá",new String[]{"Tất cả","Đang hiển thị","Đã ẩn"},0,index->{model.status=new String[]{null,"true","false"}[index];load(1);});
    }
    private void dishFilter(){String[] labels=new String[DishTypes.LABELS.length+1];labels[0]="Tất cả";System.arraycopy(DishTypes.LABELS,0,labels,1,DishTypes.LABELS.length);int selected=model.dishType==null?0:java.util.Arrays.asList(DishTypes.CODES).indexOf(model.dishType)+1;Ui.choose(activity(),"Phân loại món",labels,selected,index->{model.dishType=index==0?null:DishTypes.CODES[index-1];if(dishTypeButton!=null)dishTypeButton.setText("Loại món: "+labels[index]);load(1);});}
    private void recipeFilters(){
        LinearLayout body=Ui.column(requireContext());body.setPadding(24,8,24,8);
        body.addView(Ui.outline(requireContext(),"Loại món: "+(model.dishType==null?"Tất cả":DishTypes.label(model.dishType)),()->dishFilter()));
        Ui.Field servings=Ui.field(body,"Số phần cơ sở",android.text.InputType.TYPE_CLASS_NUMBER).value(String.valueOf(model.servings));
        MaterialCheckBox canCook=new MaterialCheckBox(requireContext());canCook.setText("Chỉ món đủ định lượng");canCook.setChecked(Boolean.TRUE.equals(model.canCook));body.addView(canCook);
        MaterialCheckBox all=new MaterialCheckBox(requireContext());all.setText("Xem toàn bộ công thức (không loại theo khẩu vị)");all.setChecked(model.mode.equals("all"));if(!screen.equals("favorites"))body.addView(all);
        body.addView(Ui.outline(requireContext(),"Chọn vùng miền",()->regionFilter()));
        body.addView(Ui.text(requireContext(),model.regionIds.isEmpty()?(model.useDefaultRegion?"Dùng vùng mặc định trong khẩu vị":"Đang chọn tất cả vùng"):"Đã chọn "+model.regionIds.size()+" vùng",13,false));
        body.addView(Ui.outline(requireContext(),"Dùng vùng mặc định trong khẩu vị",()->{model.regionIds.clear();model.useDefaultRegion=true;load(1);}));
        androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(requireContext()).setTitle("Tùy chỉnh món ăn").setView(body).setNegativeButton("Hủy",null).setPositiveButton("Áp dụng",null).create();dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{try{model.servings=Validation.integer(servings.value(),1,100,"Số phần");model.canCook=canCook.isChecked()?true:null;model.mode=all.isChecked()?"all":"recommendations";dialog.dismiss();load(1);}catch(IllegalArgumentException error){servings.layout.setError(error.getMessage());}}));dialog.show();
    }
    private void regionFilter(){
        Call<Page<Named>> call=api().regions();call.enqueue(new retrofit2.Callback<Page<Named>>(){public void onResponse(Call<Page<Named>> c,retrofit2.Response<Page<Named>> response){if(!isAdded()||getView()==null)return;if(!response.isSuccessful()||response.body()==null){showError(ApiClient.message(response));return;}List<Named> values=response.body().values();String[] labels=new String[values.size()];boolean[] checked=new boolean[values.size()];for(int i=0;i<values.size();i++){labels[i]=values.get(i).name;checked[i]=model.regionIds.contains(values.get(i).id);}
            new MaterialAlertDialogBuilder(requireContext()).setTitle("Chọn nhiều vùng").setMultiChoiceItems(labels,checked,(dialog,index,on)->checked[index]=on).setNeutralButton("Tất cả",(d,w)->{model.regionIds.clear();model.useDefaultRegion=false;load(1);}).setNegativeButton("Hủy",null).setPositiveButton("Chọn",(d,w)->{model.regionIds.clear();model.useDefaultRegion=false;for(int i=0;i<checked.length;i++)if(checked[i])model.regionIds.add(values.get(i).id);load(1);}).show();}
            public void onFailure(Call<Page<Named>> c,Throwable error){if(isAdded())showError("Không tải được vùng miền");}});
    }
    @Override public void onDestroyView(){if(searchHandler!=null)searchHandler.removeCallbacksAndMessages(null);super.onDestroyView();}
}
