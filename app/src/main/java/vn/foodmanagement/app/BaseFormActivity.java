package vn.foodmanagement.app;

import vn.foodmanagement.app.FormModel;
import vn.foodmanagement.app.Pickers;
import vn.foodmanagement.app.SessionActivity;
import vn.foodmanagement.app.Ui;
import vn.foodmanagement.app.DayPlanActivity;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import vn.foodmanagement.app.R;
import vn.foodmanagement.app.Validation;
import vn.foodmanagement.app.Notifications;

/** A small form host: numeric JSON is built as numbers, never from display strings. */
/** Shared validation/submission. Named form Activities select their form and XML layout. */
public class BaseFormActivity extends SessionActivity {
    protected String defaultForm() { return null; }
    protected int layoutResource() { return R.layout.activity_form; }
    private FormModel model;
    private String kind;
    private final Gson gson=new Gson();
    private LinearLayout root,body;
    private TextView error;
    private ProgressBar progress;
    private MaterialButton save;
    private final List<View> controls=new ArrayList<>();
    private final ActivityResultLauncher<String[]> photo=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)upload(uri);});
    private final ActivityResultLauncher<String> permission=registerForActivityResult(new ActivityResultContracts.RequestPermission(),granted->{if(granted){Notifications.register(app);render();}else showError("Quyền thông báo chưa được cấp. Bạn có thể bật lại trong cài đặt Android.");});
    public static void open(Activity activity,String kind,Object value) {
        if(kind.equals("plan")){Plan plan=value instanceof Plan?(Plan)value:null;Recipe recipe=null;if(plan!=null&&plan.id==0&&plan.recipeId!=null){recipe=new Recipe();recipe.id=plan.recipeId;recipe.name=plan.recipeName;recipe.dishType=plan.dishType;recipe.servings=plan.servings;}DayPlanActivity.open(activity,plan==null||plan.plannedDate==null?LocalDate.now().toString():plan.plannedDate,plan==null?"LUNCH":plan.meal,recipe);return;}
        Intent intent=new Intent(activity,ScreenNavigator.form(kind,value)).putExtra("kind",kind);
        if(value!=null)intent.putExtra("value",new Gson().toJson(value));activity.startActivity(intent);
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);if(!client.session.loggedIn())return;
        kind=getIntent().getStringExtra("kind");if(kind==null)kind=defaultForm();if(kind==null){finish();return;}
        model=new ViewModelProvider(this).get(FormModel.class);
        if(state!=null&&state.containsKey("requestKey"))model.key=state.getString("requestKey");
        if(!model.initialized){model.initialized=true;seedIntent();}
        render();
        model.<Envelope>slot("save").data().observe(this,result->{
            busy(result.loading);if(result.error!=null){if(result.httpCode==400||result.httpCode==404){model.frozenCommand=null;model.key=java.util.UUID.randomUUID().toString();}showError(result.error);return;}
            if(!result.loading&&result.data!=null&&model.handled!=result.version){model.handled=result.version;
                cleanupOldImage();
                app.changed();
                if(Arrays.asList("password","logoutAll","deleteAccount").contains(kind)){client.session.clear();return;}
                if(kind.equals("notifications")){Notifications.register(app);Toast.makeText(this,"Đã lưu cài đặt. Kiểm tra trạng thái FCM trên thiết bị.",Toast.LENGTH_LONG).show();render();return;}
                Toast.makeText(this,result.data.replayed||result.data.alreadyMoved?"Yêu cầu đã được xử lý trước đó, không tạo trùng":"Đã lưu thay đổi",Toast.LENGTH_LONG).show();finish();
            }
        });
        model.<Envelope>slot("upload").data().observe(this,result->{
            busy(result.loading);if(result.error!=null){showError(result.error);return;}
            if(!result.loading&&result.data!=null&&result.data.image!=null&&model.uploadHandled!=result.version){model.uploadHandled=result.version;model.fields.put("imageUrl",result.data.image.url);render();Toast.makeText(this,"Ảnh đã tải lên. Bấm Lưu để áp dụng.",Toast.LENGTH_SHORT).show();}
        });
        model.<Envelope>slot("verificationRequest").data().observe(this,result->{
            busy(result.loading);if(result.error!=null)showError(result.error);
            else if(!result.loading&&result.data!=null){showError("Nếu có thể gửi, mã đã được gửi. Chờ 60 giây trước khi yêu cầu lại.");}
        });
        observeSeed();
        if(kind.equals("notifications"))app.changes.observe(this,revision->{if(model.ready)render();});
        if(!model.ready)loadSeed();
    }
    private String text(String name){return model.fields.getOrDefault(name,"");}
    private void put(String name,String value){if(!model.fields.containsKey(name))model.fields.put(name,value==null?"":value);}
    private void seedIntent(){String raw=getIntent().getStringExtra("value");
        if(kind.equals("fridge")||kind.equals("householdFridge")||kind.equals("adjust")||kind.equals("adminIngredient")){
            Ingredient item=raw==null?null:gson.fromJson(raw,Ingredient.class);
            if(item!=null){model.recordId=item.id;put("name",item.name);put("quantity",item.quantity==null?"":Validation.number(item.quantity));put("unit",item.unit==null?item.defaultUnit:item.unit);put("expiresAt",item.expiresAt);model.ids.put("ingredientId",item.ingredientKey());if(item.categoryId!=null)model.ids.put("categoryId",item.categoryId);put("categoryName",item.categoryName);}
            if(item!=null&&kind.equals("householdFridge"))model.ids.put("householdId",item.householdId);
        }else if(kind.equals("household")){
            Household household=raw==null?null:gson.fromJson(raw,Household.class);if(household!=null){model.recordId=household.id;put("name",household.name);}
        }else if(kind.equals("shopping")||kind.equals("move")){
            Shopping item=raw==null?null:gson.fromJson(raw,Shopping.class);if(item!=null){model.recordId=item.id;model.ids.put("ingredientId",item.ingredientId);put("name",item.name);put("quantity",Validation.number(item.quantity));put("unit",item.unit);put("purchased",String.valueOf(item.purchased));}
        }else if(kind.equals("plan")){
            Plan plan=raw==null?null:gson.fromJson(raw,Plan.class);if(plan!=null){model.recordId=plan.id;if(plan.recipeId!=null)model.ids.put("recipeId",plan.recipeId);put("recipeName",plan.recipeName);put("plannedDate",plan.plannedDate);put("meal",plan.meal);put("servings",String.valueOf(plan.servings));put("note",plan.note);}
        }else if(Arrays.asList("profile","email","phone").contains(kind)){
            User user=raw==null?null:gson.fromJson(raw,User.class);if(user!=null){put("fullName",user.fullName);put("imageUrl",user.avatarUrl);put("originalImageUrl",user.avatarUrl);put("email",user.email);put("phone",user.phone);}
            else if(kind.equals("profile"))model.ready=false;
        }else if(kind.equals("review")){
            Review review=raw==null?null:gson.fromJson(raw,Review.class);if(review!=null){if(review.recipeId!=null)model.ids.put("recipeId",review.recipeId);put("rating",String.valueOf(review.rating==0?5:review.rating));put("comment",review.comment);}
        }else if(kind.equals("cook")){
            Recipe recipe=raw==null?null:gson.fromJson(raw,Recipe.class);if(recipe!=null){model.recordId=recipe.id;model.selections.put("recipe",recipe);put("name",recipe.name);put("servings",String.valueOf(recipe.servings<1?1:recipe.servings));if(recipe.planId!=null)model.ids.put("planId",recipe.planId);if("UNSPECIFIED".equals(recipe.quantityCheckStatus))put("manual","true");}
        }else if(kind.equals("adminRecipe")){
            Recipe recipe=raw==null?null:gson.fromJson(raw,Recipe.class);if(recipe!=null){model.recordId=recipe.id;model.ready=false;}
        }else if(kind.equals("adminCategory")||kind.equals("adminRegion")){
            Named item=raw==null?null:gson.fromJson(raw,Named.class);if(item!=null){model.recordId=item.id;put("name",item.name);}
        }
        if(kind.equals("preferences")||kind.equals("notifications")||kind.equals("moveMany")||kind.equals("review"))model.ready=false;
        put("servings","1");put("meal","DINNER");put("plannedDate",LocalDate.now().toString());put("reason","USED");put("rating","5");put("channel","EMAIL");
    }
    private void observeSeed(){
        model.<Page<Shopping>>slot("bulkSeed").data().observe(this,result->{
            busy(result.loading);if(result.error!=null){showError(result.error);return;}
            if(!result.loading&&result.data!=null&&model.bulkHandled!=result.version){model.bulkHandled=result.version;
                List<Shopping> items=bulkItems();for(Shopping item:result.data.values()){boolean known=false;for(Shopping existing:items)if(existing.id==item.id)known=true;if(!known)items.add(item);put("selected:"+item.id,String.valueOf(item.purchased));put("quantity:"+item.id,Validation.number(item.quantity));}
                model.bulkPage=result.data.pagination==null?1:result.data.pagination.page;model.bulkPages=result.data.pagination==null?1:result.data.pagination.totalPages;model.ready=true;render();}
        });
        model.<Envelope>slot("seed").data().observe(this,result->{
            busy(result.loading);if(result.error!=null){showError(result.error);return;}
            if(!result.loading&&result.data!=null&&!model.ready){
                if(kind.equals("review")&&result.data.review!=null){Review review=result.data.review;model.recordId=review.id;model.fields.put("rating",String.valueOf(review.rating));model.fields.put("comment",review.comment==null?"":review.comment);put("reviewVisible",String.valueOf(review.visible));}
                else if(kind.equals("notifications")&&result.data.settings!=null){NotificationSettings settings=result.data.settings;put("enabled",String.valueOf(settings.enabled));put("reminderTime",settings.reminderTime);put("timezone",settings.timezone);put("daysBefore",String.valueOf(settings.daysBefore));}
                else if(kind.equals("profile")&&result.data.user!=null){put("fullName",result.data.user.fullName);put("imageUrl",result.data.user.avatarUrl);put("originalImageUrl",result.data.user.avatarUrl);}
                else if(kind.equals("adminRecipe")&&result.data.recipe!=null){Recipe recipe=result.data.recipe;put("name",recipe.name);put("cuisine",recipe.cuisine);put("quantityNotes",recipe.quantityNotes);put("dishType",recipe.dishType);put("slug",recipe.slug);put("imageUrl",recipe.imageUrl);put("originalImageUrl",recipe.imageUrl);put("sourceUrl",recipe.sourceUrl);model.ids.put("regionId",recipe.regionId);List<Ingredient> ingredients=new ArrayList<>();if(recipe.ingredients!=null)ingredients.addAll(recipe.ingredients);model.selections.put("recipeIngredients",ingredients);}
                model.ready=true;render();
            }
        });
        model.<Preferences>slot("preferencesSeed").data().observe(this,result->{
            busy(result.loading);if(result.error!=null){showError(result.error);return;}
            if(!result.loading&&result.data!=null&&!model.ready){put("defaultRegion",result.data.defaultRegion);put("excludedIngredients",join(result.data.excludedIngredients));put("allergies",join(result.data.allergies));model.ready=true;render();}
        });
    }
    private void loadSeed(){
        if(kind.equals("review"))model.run("seed",client.api().myReview(selected("recipeId","món ăn")));
        else if(kind.equals("moveMany"))model.run("bulkSeed",client.api().shopping("OPEN","",model.bulkPage+1,100));
        else if(kind.equals("preferences"))model.run("preferencesSeed",client.api().preferences());
        else if(kind.equals("notifications"))model.run("seed",client.api().notifications());
        else if(kind.equals("adminRecipe"))model.run("seed",client.api().adminRecipe(model.recordId));
        else model.run("seed",client.api().profile());
    }
    private void render(){
        controls.clear();root=Ui.screen(this,layoutResource());root.addView(Ui.toolbar(this,kind.equals("household")?"Gia đình":kind.equals("joinHousehold")?"Tham gia gia đình":kind.equals("householdFridge")?"Nguyên liệu tủ chung":kind.equals("moveMany")?"Đưa đồ mua vào tủ":title(),true));body=Ui.form(this,root);
        error=Ui.text(this,"",14,false);error.setTextColor(Ui.color(this,R.color.danger));error.setVisibility(View.GONE);body.addView(error);
        progress=new ProgressBar(this);progress.setVisibility(View.GONE);body.addView(progress);
        if(!model.ready){body.addView(Ui.text(this,"Đang tải dữ liệu hiện tại để tránh ghi đè nhầm…",16,false));body.addView(Ui.outline(this,"Tải lại",this::loadSeed));return;}
        switch(kind){
            case"household":field("name","Tên gia đình",InputType.TYPE_CLASS_TEXT);break;
            case"joinHousehold":field("inviteCode","Mã mời gia đình (24 ký tự)",InputType.TYPE_CLASS_TEXT).help("Nhận mã từ chủ gia đình. Mã có hiệu lực 7 ngày.");break;
            case"moveMany":bulkFields();break;
            case"householdFridge":case"fridge":case"shopping":
                if(model.recordId==0)ingredientPicker(false);else body.addView(Ui.text(this,text("name"),23,true));
                quantityField("Số lượng");unitField();
                if(!kind.equals("shopping"))date("expiresAt","Hạn sử dụng",true);else if(model.recordId!=0)check("purchased","Đã mua");break;
            case"move":body.addView(Ui.text(this,text("name"),23,true));body.addView(Ui.text(this,"Đơn vị: "+text("unit")+". Nhập lượng thực tế đã mua; thao tác tạo một lô mới và không chuyển lặp.",14,false));quantityField("Lượng thực tế đã mua");date("expiresAt","Hạn sử dụng",true);break;
            case"adjust":body.addView(Ui.text(this,text("name"),23,true));body.addView(Ui.text(this,"Số lượng theo đơn vị của lô: "+text("unit")+". Ghi nhận sẽ giảm tồn kho và lưu lịch sử.",14,false));field("quantity","Lượng đã dùng / bỏ đi",decimal());choice("reason","Lý do",new String[]{"Đã sử dụng","Bỏ vì hết hạn","Bị hỏng","Bỏ vì lý do khác"},new String[]{"USED","EXPIRED","SPOILED","OTHER"});field("note","Ghi chú (không bắt buộc)",multi());body.addView(Ui.outline(this,"Kiểm tra lịch sử nếu lần gửi trước bị gián đoạn",()->FeatureActivity.open(this,"adjustments")),Ui.match());break;
            case"plan":recipePicker();date("plannedDate","Ngày nấu",false);choice("meal","Bữa ăn",new String[]{"Bữa sáng","Bữa trưa","Bữa tối","Bữa phụ"},new String[]{"BREAKFAST","LUNCH","DINNER","SNACK"});field("servings","Số phần cơ sở",InputType.TYPE_CLASS_NUMBER);field("note","Ghi chú",multi());break;
            case"cook":cookFields();break;
            case"review":
                android.widget.RatingBar rating=new android.widget.RatingBar(this);rating.setNumStars(5);rating.setStepSize(1);rating.setRating(Float.parseFloat(text("rating")));rating.setContentDescription("Chấm điểm từ 1 đến 5 sao");rating.setOnRatingBarChangeListener((bar,value,user)->model.fields.put("rating",String.valueOf((int)value)));body.addView(rating,new LinearLayout.LayoutParams(-2,-2));
                field("comment","Cảm nhận về món (không bắt buộc)",multi());if(model.recordId>0){if(text("reviewVisible").equals("false"))body.addView(Ui.text(this,"Đánh giá đang được quản trị viên ẩn. Sửa nội dung không tự hiển thị lại.",14,false));body.addView(Ui.outline(this,"Xóa đánh giá của tôi",()->Ui.confirm(this,"Xóa đánh giá?","Bạn có thể viết đánh giá mới sau khi xóa.",()->model.run("save",client.api().deleteReview(selected("recipeId","món ăn"))))),Ui.match());}break;
            case"profile":field("fullName","Họ và tên",InputType.TYPE_CLASS_TEXT);imageFields();break;
            case"email":field("email","Email mới",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);password("currentPassword","Mật khẩu hiện tại");break;
            case"phone":field("phone","Số điện thoại mới",InputType.TYPE_CLASS_PHONE);password("currentPassword","Mật khẩu hiện tại");break;
            case"password":password("currentPassword","Mật khẩu hiện tại");password("newPassword","Mật khẩu mới");password("confirm","Nhập lại mật khẩu mới");body.addView(Ui.text(this,"Sau khi đổi mật khẩu, bạn cần đăng nhập lại trên các thiết bị.",14,false));break;
            case"logoutAll":password("currentPassword","Mật khẩu hiện tại");body.addView(Ui.text(this,"Tất cả phiên, bao gồm thiết bị hiện tại, sẽ bị thu hồi.",14,false));break;
            case"deleteAccount":body.addView(Ui.text(this,"Tài khoản sẽ ngừng hoạt động. Hãy kiểm tra dữ liệu trước khi xác nhận.",16,true));password("password","Mật khẩu xác nhận");check("deleteConfirmed","Tôi xác nhận muốn xóa tài khoản");break;
            case"preferences":preferencesFields();break;
            case"notifications":notificationFields();break;
            case"verification":verificationFields();break;
            case"adminRecipe":adminRecipeFields();break;
            case"adminIngredient":field("name","Tên nguyên liệu",InputType.TYPE_CLASS_TEXT);categoryPicker();field("unit","Đơn vị gợi ý (có thể bỏ trống)",InputType.TYPE_CLASS_TEXT);break;
            case"adminCategory":case"adminRegion":field("name","Tên danh mục",InputType.TYPE_CLASS_TEXT);break;
            default:showError("Chức năng không hợp lệ");return;
        }
        Ui.space(body,16);save=Ui.button(this,kind.equals("moveMany")?"Chuyển các mục đã chọn":kind.equals("joinHousehold")?"Tham gia gia đình":kind.equals("cook")?"Xác nhận đã nấu":kind.equals("verification")?"Xác minh mã":kind.equals("deleteAccount")?"Xóa tài khoản":"Lưu thay đổi",this::submit);body.addView(save,Ui.match());
        body.addView(Ui.outline(this,"Hủy",this::finish),Ui.match());
        busy(false);
    }
    private String title(){switch(kind){case"fridge":return model.recordId==0?"Thêm nguyên liệu":"Sửa lô nguyên liệu";case"shopping":return"Mục mua sắm";case"move":return"Đưa đồ mua vào tủ";case"adjust":return"Ghi nhận sử dụng / bỏ đi";case"plan":return"Lên thực đơn";case"cook":return"Ghi nhận đã nấu";case"review":return"Đánh giá món";case"profile":return"Hồ sơ cá nhân";case"email":return"Đổi email";case"phone":return"Đổi số điện thoại";case"password":return"Đổi mật khẩu";case"logoutAll":return"Đăng xuất tất cả";case"deleteAccount":return"Xóa tài khoản";case"preferences":return"Khẩu vị & nguyên liệu kiêng";case"notifications":return"Nhắc hạn dùng";case"verification":return"Xác minh liên hệ";case"adminRecipe":return"Biên tập công thức";case"adminIngredient":return"Nguyên liệu chuẩn";default:return"Biên tập danh mục";}}
    private int decimal(){return InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;}
    private int multi(){return InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE;}
    private void quantityField(String label){Ui.Field field=field("quantity",label,decimal());LinearLayout stepper=Ui.row(this);
        for(int direction:new int[]{-1,1})stepper.addView(Ui.outline(this,direction<0?"− Giảm":"+ Tăng",()->{try{java.math.BigDecimal amount=new java.math.BigDecimal(text("quantity").isEmpty()?"0":text("quantity").replace(',','.'));String unit=text("unit").trim().toLowerCase(Locale.ROOT);java.math.BigDecimal step=new java.math.BigDecimal(unit.equals("kg")||unit.equals("l")?"0.1":"1");java.math.BigDecimal next=amount.add(step.multiply(java.math.BigDecimal.valueOf(direction))).max(java.math.BigDecimal.ZERO);if(next.compareTo(new java.math.BigDecimal("99999999.99"))>0)return;field.value(next.stripTrailingZeros().toPlainString());}catch(Exception error){field.layout.setError("Nhập số lượng hợp lệ trước khi điều chỉnh");}}),new LinearLayout.LayoutParams(0,-2,1));body.addView(stepper);Ui.space(body,8);}
    private Ui.Field password(String key,String label){return field(key,label,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);}
    private Ui.Field field(String key,String label,int type){Ui.Field field=Ui.field(body,label,type).value(text(key));field.edit.setSaveEnabled(false);controls.add(field.edit);
        if(key.equals("quantity"))field.edit.setId(R.id.form_quantity);if(key.equals("unit"))field.edit.setId(R.id.form_unit);
        field.edit.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable s){}public void onTextChanged(CharSequence s,int a,int b,int c){model.fields.put(key,s.toString());field.layout.setError(null);}});return field;
    }
    private void date(String key,String label,boolean nullable){Ui.Field date=Ui.date(body,label,text(key),nullable,this);controls.add(date.edit);date.edit.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable s){}public void onTextChanged(CharSequence s,int a,int b,int c){model.fields.put(key,s.toString());}});}
    private void check(String key,String label){MaterialCheckBox box=new MaterialCheckBox(this);box.setText(label);box.setChecked(Boolean.parseBoolean(text(key)));box.setOnCheckedChangeListener((button,on)->model.fields.put(key,String.valueOf(on)));body.addView(box);controls.add(box);}
    private void choice(String key,String label,String[] labels,String[] values){int current=Math.max(0,Arrays.asList(values).indexOf(text(key)));body.addView(Ui.outline(this,label+": "+labels[current],()->Ui.choose(this,label,labels,current,index->{model.fields.put(key,values[index]);render();})),Ui.match());}
    private void ingredientPicker(boolean admin){
        body.addView(Ui.outline(this,text("name").isEmpty()?"Chọn nguyên liệu từ danh mục":text("name"),()->Pickers.showPaged(this,"Nguyên liệu chuẩn",(query,page)->admin?client.api().adminIngredients(query,page,100):client.api().ingredients(query),item->item.name+(item.defaultUnit==null?"":" · "+item.defaultUnit),item->{model.ids.put("ingredientId",item.id);model.fields.put("name",item.name);if(text("unit").isEmpty()&&item.defaultUnit!=null)model.fields.put("unit",item.defaultUnit);render();})),Ui.match());
    }
    private void unitField(){field("unit","Đơn vị",InputType.TYPE_CLASS_TEXT).help("Dùng g/kg, ml/l hoặc đơn vị đếm. Không tự quy đổi bó sang kg.");
        body.addView(Ui.outline(this,"Chọn đơn vị chuẩn",()->{
            Call<Units> call=client.api().units();model.<Units>slot("units").data().removeObservers(this);long version=model.<Units>slot("units").value()==null?1:model.<Units>slot("units").value().version+1;
            model.<Units>slot("units").data().observe(this,result->{if(result.version<version||result.loading)return;if(result.error!=null){showError(result.error);return;}if(result.data!=null&&result.data.units!=null){List<Unit> values=result.data.units;String[] labels=new String[values.size()];for(int i=0;i<values.size();i++)labels[i]=values.get(i).toString();Ui.choose(this,"Đơn vị",labels,-1,index->{model.fields.put("unit",values.get(index).code);render();});}});model.run("units",call);
        }),Ui.match());
    }
    private void recipePicker(){body.addView(Ui.outline(this,text("recipeName").isEmpty()?"Chọn món ăn":text("recipeName"),()->Pickers.showPaged(this,"Chọn công thức",(query,page)->client.api().recipes(query,"all",1,null,page,100),item->item.name,item->{model.ids.put("recipeId",item.id);model.fields.put("recipeName",item.name);render();})),Ui.match());}
    private void categoryPicker(){body.addView(Ui.outline(this,model.ids.containsKey("categoryId")?(text("categoryName").isEmpty()?"Đổi nhóm nguyên liệu":text("categoryName")):"Chọn nhóm (không bắt buộc)",()->Pickers.showPaged(this,"Nhóm nguyên liệu",(query,page)->client.api().adminNames("ingredient-categories",query,page,100),item->item.name,item->{model.ids.put("categoryId",item.id);model.fields.put("categoryName",item.name);render();})),Ui.match());body.addView(Ui.outline(this,"Không phân nhóm",()->{model.ids.remove("categoryId");model.fields.put("categoryName","");render();}),Ui.match());}
    private void imageFields(){body.addView(Ui.text(this,text("imageUrl").isEmpty()?"Chưa chọn ảnh":"Đã có ảnh. Ảnh mới sẽ áp dụng sau khi lưu.",14,false));
        if(!text("imageUrl").isEmpty()){android.widget.ImageView image=new android.widget.ImageView(this);image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);image.setContentDescription("Ảnh đã chọn");body.addView(image,new LinearLayout.LayoutParams(-1,Ui.dp(this,180)));com.bumptech.glide.Glide.with(this).load(client.imageUrl(text("imageUrl"))).placeholder(R.drawable.ic_meal).error(R.drawable.ic_meal).into(image);}
        body.addView(Ui.outline(this,"Chọn ảnh từ thiết bị (tối đa 5 MB)",()->photo.launch(new String[]{"image/jpeg","image/png","image/webp"})),Ui.match());
        body.addView(Ui.outline(this,"Gỡ ảnh hiện tại",()->{model.fields.put("imageUrl","");render();}),Ui.match());}
    private void preferencesFields(){
        body.addView(Ui.outline(this,text("defaultRegion").isEmpty()?"Chọn vùng mặc định":text("defaultRegion"),()->Pickers.show(this,"Vùng mặc định",q->client.api().regions(),item->item.name,item->{model.fields.put("defaultRegion",item.name);render();})),Ui.match());
        body.addView(Ui.outline(this,"Không đặt vùng mặc định",()->{model.fields.put("defaultRegion","");render();}),Ui.match());
        field("excludedIngredients","Nguyên liệu / nhóm không ăn",multi()).help("Các tên cách nhau bằng dấu phẩy; chọn từ danh mục để khớp chính xác.");
        field("allergies","Nguyên liệu / nhóm dị ứng",multi());
        for(String key:new String[]{"excludedIngredients","allergies"}){
            body.addView(Ui.outline(this,"Thêm nguyên liệu vào "+(key.equals("allergies")?"dị ứng":"danh sách kiêng"),()->Pickers.show(this,"Chọn nguyên liệu",q->client.api().ingredients(q),item->item.name,item->{append(key,item.name);render();})),Ui.match());
            body.addView(Ui.outline(this,"Thêm nhóm vào "+(key.equals("allergies")?"dị ứng":"danh sách kiêng"),()->Pickers.show(this,"Chọn nhóm",q->client.api().categories(),item->item.name,item->{append(key,item.name);render();})),Ui.match());
        }
        body.addView(Ui.text(this,"Ứng dụng lọc theo tên và nhóm chuẩn, không suy luận toàn bộ chất gây dị ứng trong mọi món ăn.",13,false));
    }
    private void append(String key,String name){LinkedHashSet<String> values=new LinkedHashSet<>(split(text(key)));values.add(name);model.fields.put(key,String.join(", ",values));}
    private List<String> split(String text){List<String> values=new ArrayList<>();for(String s:text.split(","))if(!s.trim().isEmpty()&&!values.contains(s.trim()))values.add(s.trim());return values;}
    private String join(List<String> values){return values==null?"":String.join(", ",values);}
    private void notificationFields(){
        body.addView(Ui.text(this,Notifications.status(app),14,false));Ui.space(body,12);check("enabled","Nhận nhắc nguyên liệu sắp hết hạn");
        Ui.Field time=field("reminderTime","Giờ nhắc (HH:mm)",InputType.TYPE_CLASS_TEXT);time.edit.setKeyListener(null);time.edit.setOnClickListener(v->{int hour=9,minute=0;try{String[] p=text("reminderTime").split(":");hour=Integer.parseInt(p[0]);minute=Integer.parseInt(p[1]);}catch(Exception ignored){}new TimePickerDialog(this,(picker,h,m)->{model.fields.put("reminderTime",String.format(Locale.ROOT,"%02d:%02d",h,m));render();},hour,minute,true).show();});
        field("timezone","Múi giờ IANA",InputType.TYPE_CLASS_TEXT).help("Ví dụ Asia/Ho_Chi_Minh");body.addView(Ui.outline(this,"Dùng múi giờ thiết bị",()->{String zone=ZoneId.systemDefault().getId();model.fields.put("timezone",zone.startsWith("GMT")?"Asia/Ho_Chi_Minh":zone);render();}),Ui.match());
        field("daysBefore","Nhắc trước bao nhiêu ngày (0–30)",InputType.TYPE_CLASS_NUMBER);
        body.addView(Ui.outline(this,"Cấp quyền / đăng ký lại thiết bị",()->{if(android.os.Build.VERSION.SDK_INT>=33&&!Notifications.allowed(this))permission.launch(android.Manifest.permission.POST_NOTIFICATIONS);else{Notifications.register(app);showError(Notifications.status(app));}}),Ui.match());
        body.addView(Ui.outline(this,"Mở cài đặt thông báo Android",()->Notifications.openSettings(this)),Ui.match());
        body.addView(Ui.text(this,"Cần Firebase được cấu hình ở Android và backend, cùng worker đang chạy. Lưu cài đặt không đồng nghĩa đã gửi push thành công.",13,false));
    }
    private void verificationFields(){choice("channel","Kênh xác minh",new String[]{"Email","SMS"},new String[]{"EMAIL","SMS"});
        body.addView(Ui.outline(this,"Gửi mã xác minh",()->{if(System.currentTimeMillis()<model.cooldownUntil){showError("Vui lòng đợi đủ 60 giây trước khi yêu cầu lại.");return;}JsonObject body=new JsonObject();body.addProperty("channel",text("channel"));model.cooldownUntil=System.currentTimeMillis()+60000;model.run("verificationRequest",client.api().requestVerification(body));}),Ui.match());
        field("otp","OTP 6 chữ số",InputType.TYPE_CLASS_NUMBER).help("Mã có hiệu lực 5 phút; SMS cần dịch vụ được cấu hình.");}
    @SuppressWarnings("unchecked") private List<Ingredient> recipeIngredients(){return(List<Ingredient>)model.selections.computeIfAbsent("recipeIngredients",key->new ArrayList<Ingredient>());}
    private void adminRecipeFields(){
        if(text("cuisine").isEmpty())put("cuisine","VIETNAMESE");choice("cuisine","Ẩm thực",new String[]{"Món Việt","Món nước ngoài"},new String[]{"VIETNAMESE","INTERNATIONAL"});
        if(text("dishType").isEmpty())put("dishType","OTHER");choice("dishType","Loại món",vn.foodmanagement.app.DishTypes.LABELS,vn.foodmanagement.app.DishTypes.CODES);
        field("name","Tên món",InputType.TYPE_CLASS_TEXT);field("slug","Slug (tự tạo nếu để trống)",InputType.TYPE_CLASS_TEXT).help("Chữ thường không dấu, số và dấu gạch ngang.");
        body.addView(Ui.outline(this,text("regionName").isEmpty()?"Chọn / đổi vùng miền":text("regionName"),()->Pickers.showPaged(this,"Vùng miền",(q,page)->client.api().adminNames("regions",q,page,100),item->item.name,item->{model.ids.put("regionId",item.id);model.fields.put("regionName",item.name);render();})),Ui.match());
        field("sourceUrl","Link bài hướng dẫn HTTP/HTTPS",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);imageFields();Ui.space(body,12);body.addView(Ui.text(this,"Nguyên liệu cho một mẻ cơ sở",19,true));
        field("quantityNotes","Ghi chú định lượng nguồn (không bắt buộc)",multi());
        for(Ingredient item:new ArrayList<>(recipeIngredients()))body.addView(Ui.outline(this,item.name+" · "+(item.quantity==null?"Theo nguồn: "+item.measureText:Validation.number(item.quantity)+" "+item.unit),()->editRecipeIngredient(item)),Ui.match());
        body.addView(Ui.outline(this,"Thêm nguyên liệu công thức",()->Pickers.showPaged(this,"Nguyên liệu chuẩn",(q,page)->client.api().adminIngredients(q,page,100),item->item.name,item->{Ingredient draft=new Ingredient();draft.ingredientId=item.id;draft.name=item.name;draft.unit=item.defaultUnit==null?"g":item.defaultUnit;draft.quantity=1d;for(Ingredient existing:recipeIngredients())if(existing.ingredientKey()==item.id){editRecipeIngredient(existing);return;}editRecipeIngredient(draft);})),Ui.match());
    }
    private void editRecipeIngredient(Ingredient ingredient){LinearLayout layout=Ui.column(this);layout.setPadding(24,8,24,8);Ui.Field quantity=Ui.field(layout,"Số lượng",decimal()).value(ingredient.quantity==null?"":Validation.number(ingredient.quantity));if(ingredient.measureText!=null)quantity.help("Nguồn: "+ingredient.measureText+". Để trống nếu chưa xác định được lượng.");Ui.Field unit=Ui.field(layout,"Đơn vị",InputType.TYPE_CLASS_TEXT).value(ingredient.unit);
        androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(this).setTitle(ingredient.name).setView(layout).setNegativeButton("Hủy",null).setNeutralButton("Bỏ nguyên liệu",(d,w)->{recipeIngredients().remove(ingredient);render();}).setPositiveButton("Lưu",null).create();dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{try{ingredient.quantity=quantity.value().trim().isEmpty()&&ingredient.measureText!=null?null:Validation.quantity(quantity.value(),false);ingredient.unit=Validation.required(unit.value(),"đơn vị");if(!recipeIngredients().contains(ingredient))recipeIngredients().add(ingredient);dialog.dismiss();render();}catch(IllegalArgumentException error){quantity.layout.setError(error.getMessage());}}));dialog.show();}
    public static class Used { public long fridgeItemId; public String name,unit; public double quantity,available; }
    @SuppressWarnings("unchecked") private List<Used> used(){return(List<Used>)model.selections.computeIfAbsent("used",key->new ArrayList<Used>());}
    private void cookFields(){body.addView(Ui.text(this,text("name"),23,true));field("servings","Số phần cơ sở",InputType.TYPE_CLASS_NUMBER);field("note","Ghi chú",multi());
        MaterialCheckBox manual=new MaterialCheckBox(this);manual.setText("Tự xác nhận lô và lượng thực tế đã dùng");manual.setChecked(Boolean.parseBoolean(text("manual")));manual.setOnCheckedChangeListener((button,on)->{model.fields.put("manual",String.valueOf(on));render();});body.addView(manual);
        if(manual.isChecked()){
            body.addView(Ui.text(this,"Lượng nhập theo đơn vị của từng lô; chỉ trừ các lô bạn xác nhận, có thể khác định lượng công thức.",14,false));
            for(Used item:new ArrayList<>(used()))body.addView(Ui.outline(this,item.name+" · "+Validation.number(item.quantity)+" "+item.unit,()->editUsed(item)),Ui.match());
            body.addView(Ui.outline(this,"Chọn lô đã dùng",()->{
                Recipe recipe=(Recipe)model.selections.get("recipe");
                Pickers.show(this,"Lô trong tủ của bạn",q->client.api().fridge(null,null),item->item.name+" · "+(item.quantity==null?"":Validation.number(item.quantity))+" "+item.unit+("EXPIRED".equals(item.expiryStatus)?" · ĐÃ HẾT HẠN":""),item->{
                    boolean allowed=false;if(recipe!=null&&recipe.ingredients!=null)for(Ingredient ingredient:recipe.ingredients)if(ingredient.ingredientKey()==item.ingredientKey())allowed=true;
                    if(!allowed||"EXPIRED".equals(item.expiryStatus)||item.quantity==null||item.quantity<=0){showError("Chọn lô còn hạn, còn số lượng và thuộc nguyên liệu của công thức.");return;}
                    for(Used existing:used())if(existing.fridgeItemId==item.id){editUsed(existing);return;}
                    Used draft=new Used();draft.fridgeItemId=item.id;draft.name=item.name;draft.unit=item.unit;draft.quantity=item.quantity;draft.available=item.quantity;editUsed(draft);
                });
            }),Ui.match());
        }else body.addView(Ui.text(this,"Tự trừ lô gần hết hạn trước, không lấy đồ hết hạn. Nếu không đủ hoặc không thể trừ chính xác theo đơn vị lô, hệ thống sẽ từ chối toàn bộ.",14,false));
        body.addView(Ui.outline(this,"Kiểm tra lịch sử nếu lần gửi trước bị gián đoạn",()->FeatureActivity.open(this,"history")),Ui.match());
    }
    private void editUsed(Used item){LinearLayout layout=Ui.column(this);layout.setPadding(24,8,24,8);Ui.Field quantity=Ui.field(layout,"Lượng đã dùng ("+item.unit+")",decimal()).value(Validation.number(item.quantity));
        androidx.appcompat.app.AlertDialog dialog=new MaterialAlertDialogBuilder(this).setTitle(item.name).setView(layout).setNegativeButton("Hủy",null).setNeutralButton("Bỏ lô",(d,w)->{used().remove(item);render();}).setPositiveButton("Chọn",null).create();dialog.setOnShowListener(ignored->dialog.getButton(-1).setOnClickListener(v->{try{double value=Validation.quantity(quantity.value(),false);if(value>item.available)throw new IllegalArgumentException("Lượng dùng không được lớn hơn tồn kho");item.quantity=value;if(!used().contains(item))used().add(item);dialog.dismiss();render();}catch(IllegalArgumentException error){quantity.layout.setError(error.getMessage());}}));dialog.show();}
    private long selected(String key,String label){Long id=model.ids.get(key);if(id==null||id<=0)throw new IllegalArgumentException("Vui lòng chọn "+label+" từ danh mục");return id;}
    private JsonObject command(){JsonObject b=new JsonObject();
        switch(kind){
            case"household":b.addProperty("name",Validation.required(text("name"),"tên gia đình"));break;
            case"joinHousehold":String code=Validation.required(text("inviteCode"),"mã mời").toLowerCase(Locale.ROOT);if(!code.matches("[a-f0-9]{24}"))throw new IllegalArgumentException("Mã mời gồm 24 ký tự, hãy sao chép đầy đủ từ chủ gia đình");b.addProperty("inviteCode",code);break;
            case"moveMany":JsonArray entries=new JsonArray();for(Shopping item:bulkItems())if(Boolean.parseBoolean(text("selected:"+item.id))){JsonObject value=new JsonObject();value.addProperty("id",item.id);value.addProperty("quantity",Validation.quantity(text("quantity:"+item.id),false));nullable(value,"expiresAt",Validation.date(text("expires:"+item.id),true));entries.add(value);}if(entries.isEmpty()||entries.size()>100)throw new IllegalArgumentException("Chọn từ 1 đến 100 mục để chuyển");b.add("items",entries);break;
            case"householdFridge":selected("householdId","gia đình");if(model.recordId==0)b.addProperty("ingredientId",selected("ingredientId","nguyên liệu"));b.addProperty("quantity",Validation.quantity(text("quantity"),model.recordId>0));b.addProperty("unit",Validation.required(text("unit"),"đơn vị"));nullable(b,"expiresAt",Validation.date(text("expiresAt"),true));break;
            case"fridge":if(model.recordId==0)b.addProperty("ingredientId",selected("ingredientId","nguyên liệu"));b.addProperty("quantity",Validation.quantity(text("quantity"),model.recordId>0));b.addProperty("unit",Validation.required(text("unit"),"đơn vị"));nullable(b,"expiresAt",Validation.date(text("expiresAt"),true));break;
            case"shopping":if(model.recordId==0)b.addProperty("ingredientId",selected("ingredientId","nguyên liệu"));b.addProperty("quantity",Validation.quantity(text("quantity"),false));b.addProperty("unit",Validation.required(text("unit"),"đơn vị"));if(model.recordId>0)b.addProperty("purchased",Boolean.parseBoolean(text("purchased")));break;
            case"move":b.addProperty("quantity",Validation.quantity(text("quantity"),false));nullable(b,"expiresAt",Validation.date(text("expiresAt"),true));break;
            case"adjust":b.addProperty("quantity",Validation.quantity(text("quantity"),false));b.addProperty("reason",text("reason"));nullable(b,"note",optional("note"));break;
            case"plan":b.addProperty("recipeId",selected("recipeId","món ăn"));b.addProperty("plannedDate",Validation.date(text("plannedDate"),false));b.addProperty("meal",text("meal"));b.addProperty("servings",Validation.integer(text("servings"),1,100,"Số phần"));nullable(b,"note",optional("note"));break;
            case"cook":if(model.recordId<=0)throw new IllegalArgumentException("Chưa chọn công thức");b.addProperty("recipeId",model.recordId);b.addProperty("servings",Validation.integer(text("servings"),1,100,"Số phần"));nullable(b,"note",optional("note"));if(Boolean.parseBoolean(text("manual"))){if(used().isEmpty())throw new IllegalArgumentException("Chọn ít nhất một lô thực tế đã dùng");JsonArray values=new JsonArray();for(Used item:used()){JsonObject row=new JsonObject();row.addProperty("fridgeItemId",item.fridgeItemId);row.addProperty("quantity",item.quantity);values.add(row);}b.add("consumptions",values);}break;
            case"profile":b.addProperty("fullName",Validation.required(text("fullName"),"họ tên"));nullable(b,"avatarUrl",optional("imageUrl"));break;
            case"email":case"phone":String identifier=Validation.identifier(text(kind));if(kind.equals("email")!=identifier.contains("@"))throw new IllegalArgumentException("Liên hệ không đúng định dạng");b.addProperty(kind,identifier);b.addProperty("currentPassword",currentPassword("currentPassword"));break;
            case"password":b.addProperty("currentPassword",currentPassword("currentPassword"));String password=Validation.password(text("newPassword"));if(!password.equals(text("confirm")))throw new IllegalArgumentException("Mật khẩu xác nhận không khớp");b.addProperty("newPassword",password);break;
            case"logoutAll":b.addProperty("currentPassword",currentPassword("currentPassword"));break;
            case"deleteAccount":if(!Boolean.parseBoolean(text("deleteConfirmed")))throw new IllegalArgumentException("Cần xác nhận xóa tài khoản");b.addProperty("password",currentPassword("password"));break;
            case"review":b.addProperty("rating",Validation.integer(text("rating"),1,5,"Điểm"));nullable(b,"comment",optional("comment"));selected("recipeId","món ăn");break;
            case"preferences":nullable(b,"defaultRegion",optional("defaultRegion"));b.add("excludedIngredients",gson.toJsonTree(split(text("excludedIngredients"))));b.add("allergies",gson.toJsonTree(split(text("allergies"))));break;
            case"notifications":b.addProperty("enabled",Boolean.parseBoolean(text("enabled")));if(!text("reminderTime").matches("([01]\\d|2[0-3]):[0-5]\\d"))throw new IllegalArgumentException("Giờ cần định dạng HH:mm");b.addProperty("reminderTime",text("reminderTime"));String zone=Validation.required(text("timezone"),"múi giờ");try{ZoneId.of(zone);}catch(Exception error){throw new IllegalArgumentException("Múi giờ IANA không hợp lệ");}b.addProperty("timezone",zone);b.addProperty("daysBefore",Validation.integer(text("daysBefore"),0,30,"Số ngày"));break;
            case"verification":if(!text("otp").matches("\\d{6}"))throw new IllegalArgumentException("OTP cần đúng 6 chữ số");b.addProperty("channel",text("channel"));b.addProperty("otp",text("otp"));break;
            case"adminCategory":case"adminRegion":b.addProperty("name",Validation.required(text("name"),"tên danh mục"));break;
            case"adminIngredient":b.addProperty("name",Validation.required(text("name"),"tên nguyên liệu"));if(model.ids.containsKey("categoryId"))b.addProperty("categoryId",model.ids.get("categoryId"));else b.add("categoryId",JsonNull.INSTANCE);nullable(b,"defaultUnit",optional("unit"));break;
            case"adminRecipe":b.addProperty("name",Validation.required(text("name"),"tên món"));String slug=text("slug").trim();if(slug.isEmpty())slug=Normalizer.normalize(text("name"),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('đ','d').replace('Đ','D').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$","");if(!slug.matches("[a-z0-9]+(-[a-z0-9]+)*")||slug.length()>150)throw new IllegalArgumentException("Slug cần chữ thường không dấu, số và gạch ngang, tối đa 150 ký tự");b.addProperty("slug",slug);b.addProperty("regionId",selected("regionId","vùng miền"));String source=Validation.required(text("sourceUrl"),"link hướng dẫn");try{URI uri=URI.create(source);if(!Arrays.asList("http","https").contains(uri.getScheme())||uri.getHost()==null)throw new IllegalArgumentException();}catch(Exception error){throw new IllegalArgumentException("Link hướng dẫn cần HTTP/HTTPS hợp lệ");}b.addProperty("sourceUrl",source);nullable(b,"imageUrl",optional("imageUrl"));if(recipeIngredients().isEmpty())throw new IllegalArgumentException("Công thức cần ít nhất một nguyên liệu");JsonArray values=new JsonArray();for(Ingredient ingredient:recipeIngredients()){JsonObject row=new JsonObject();row.addProperty("ingredientId",ingredient.ingredientKey());row.addProperty("quantity",ingredient.quantity);row.addProperty("unit",ingredient.unit);values.add(row);}b.add("ingredients",values);break;
        }if(kind.equals("adminRecipe")){b.addProperty("dishType",text("dishType"));b.addProperty("cuisine",text("cuisine"));nullable(b,"quantityNotes",optional("quantityNotes"));com.google.gson.JsonArray rows=b.getAsJsonArray("ingredients");for(int i=0;i<recipeIngredients().size();i++)if(recipeIngredients().get(i).measureText!=null)rows.get(i).getAsJsonObject().addProperty("measureText",recipeIngredients().get(i).measureText);}if(kind.equals("cook")&&model.ids.containsKey("planId"))b.addProperty("planId",model.ids.get("planId"));return b;
    }
    private String optional(String name){String value=text(name).trim();return value.isEmpty()?null:value;}
    @SuppressWarnings("unchecked") private List<Shopping> bulkItems(){return(List<Shopping>)model.selections.computeIfAbsent("bulkItems",key->new ArrayList<Shopping>());}
    private void bulkFields(){
        body.addView(Ui.text(this,"Chọn các mục cần chuyển. Mục đã mua được chọn sẵn; kiểm tra lượng thực tế và hạn dùng riêng của từng mục. Tất cả được lưu cùng một lần, gửi lại không chuyển trùng.",15,false));
        LinearLayout actions=Ui.row(this);for(boolean selected:new boolean[]{true,false})actions.addView(Ui.outline(this,selected?"Chọn tất cả":"Bỏ chọn",()->{for(Shopping item:bulkItems())model.fields.put("selected:"+item.id,String.valueOf(selected));render();}),new LinearLayout.LayoutParams(0,-2,1));body.addView(actions);
        if(bulkItems().isEmpty())body.addView(Ui.text(this,"Không có mục chưa chuyển vào tủ. Thêm vào danh sách mua trước.",16,true));
        for(Shopping item:bulkItems()){
            MaterialCheckBox select=new MaterialCheckBox(this);select.setText(item.name+" · "+Validation.number(item.quantity)+" "+item.unit+(item.purchased?" · Đã mua":" · Chưa mua"));select.setChecked(Boolean.parseBoolean(text("selected:"+item.id)));select.setOnCheckedChangeListener((button,on)->{model.fields.put("selected:"+item.id,String.valueOf(on));render();});body.addView(select);
            if(select.isChecked()){field("quantity:"+item.id,"Lượng thực tế ("+item.unit+")",decimal());date("expires:"+item.id,"Hạn dùng · "+item.name,true);}
        }
        if(model.bulkPage<model.bulkPages)body.addView(Ui.outline(this,"Tải thêm mục mua",this::loadSeed),Ui.match());
    }
    private void nullable(JsonObject body,String key,String value){if(value==null)body.add(key,JsonNull.INSTANCE);else body.addProperty(key,value);}
    private String currentPassword(String key){String value=text(key);if(value.isEmpty()||value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalArgumentException("Mật khẩu không được trống hoặc dài quá 72 byte");return value;}
    private void submit(){if(!model.ready||model.readingImage||running("save")||running("upload"))return;try{JsonObject b=command();
        if(kind.equals("adjust")||kind.equals("cook")){if(model.frozenCommand!=null&&!model.frozenCommand.equals(b))throw new IllegalArgumentException("Yêu cầu trước có thể đã được xử lý. Gửi lại cùng nội dung hoặc kiểm tra lịch sử trước khi tạo lần mới.");model.frozenCommand=b.deepCopy();}
        Call<Envelope> call;
        if(kind.equals("household")){model.run("save",model.recordId==0?client.api().addHousehold(b):client.api().editHousehold(model.recordId,b));return;}
        if(kind.equals("joinHousehold")){model.run("save",client.api().joinHousehold(b));return;}
        if(kind.equals("householdFridge")){long household=selected("householdId","gia đình");model.run("save",model.recordId==0?client.api().addHouseholdFridge(household,b):client.api().editHouseholdFridge(household,model.recordId,b));return;}
        if(kind.equals("moveMany")){model.run("save",client.api().moveMany(b));return;}
        switch(kind){case"fridge":call=model.recordId==0?client.api().addFridge(b):client.api().editFridge(model.recordId,b);break;case"shopping":call=model.recordId==0?client.api().addShopping(b):client.api().editShopping(model.recordId,b);break;case"move":call=client.api().move(model.recordId,b);break;case"adjust":call=client.api().adjust(model.recordId,model.key,b);break;case"plan":call=model.recordId==0?client.api().addPlan(b):client.api().editPlan(model.recordId,b);break;case"cook":call=client.api().cook(model.key,b);break;case"review":call=client.api().review(selected("recipeId","món ăn"),b);break;case"profile":call=client.api().profile(b);break;case"email":call=client.api().email(b);break;case"phone":call=client.api().phone(b);break;case"password":call=client.api().changePassword(b);break;case"logoutAll":call=client.api().logoutAll(b);break;case"deleteAccount":call=client.api().deleteAccount(b);break;case"preferences":call=client.api().preferences(b);break;case"notifications":call=client.api().notifications(b);break;case"verification":call=client.api().verify(b);break;case"adminRecipe":call=model.recordId==0?client.api().addRecipe(b):client.api().editRecipe(model.recordId,b);break;default:String resource=kind.equals("adminIngredient")?"ingredients":kind.equals("adminCategory")?"ingredient-categories":"regions";call=model.recordId==0?client.api().addCatalog(resource,b):client.api().editCatalog(resource,model.recordId,b);}
        model.run("save",call);
    }catch(IllegalArgumentException error){showError(error.getMessage());}}
    private void upload(Uri uri){
        // ContentResolver streams are read off the UI thread; no raw file paths or broad storage permissions.
        model.readingImage=true;busy(true);android.content.ContentResolver resolver=getApplicationContext().getContentResolver();new Thread(()->{try(InputStream stream=resolver.openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(stream==null)throw new IllegalArgumentException("Không thể đọc ảnh");byte[] buffer=new byte[8192];int count,total=0;while((count=stream.read(buffer))!=-1){total+=count;if(total>5*1024*1024)throw new IllegalArgumentException("Ảnh tối đa 5 MB");out.write(buffer,0,count);}byte[] bytes=out.toByteArray();
            MultipartBody.Part part=MultipartBody.Part.createFormData("image","upload.jpg",RequestBody.create(bytes,MediaType.get("application/octet-stream")));
            runOnUiThread(()->{model.readingImage=false;model.run("upload",client.api().upload(part));});
        }catch(Exception error){runOnUiThread(()->{model.readingImage=false;if(!isFinishing()&&!isDestroyed()){busy(false);showError(error.getMessage());}});}},"image-reader").start();
    }
    private boolean running(String key){vn.foodmanagement.app.RequestModel.State<Envelope> state=model.<Envelope>slot(key).value();return state!=null&&state.loading;}
    private void cleanupOldImage(){if(!kind.equals("profile")&&!kind.equals("adminRecipe"))return;String old=text("originalImageUrl");if(old.equals(text("imageUrl")))return;
        java.util.regex.Matcher match=java.util.regex.Pattern.compile("/uploads/([a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12})$",java.util.regex.Pattern.CASE_INSENSITIVE).matcher(old);
        if(match.find())client.api().deleteImage(match.group(1)).enqueue(new retrofit2.Callback<Envelope>(){public void onResponse(Call<Envelope> call,retrofit2.Response<Envelope> response){}public void onFailure(Call<Envelope> call,Throwable error){}});
    }
    private void busy(boolean loading){boolean active=loading||model.readingImage||running("save")||running("upload");if(progress!=null)progress.setVisibility(active?View.VISIBLE:View.GONE);if(body!=null)enable(body,!active);}
    private void enable(android.view.ViewGroup group,boolean value){for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);child.setEnabled(value);if(child instanceof android.view.ViewGroup)enable((android.view.ViewGroup)child,value);}}
    private void showError(String message){if(error!=null){error.setText(message);error.setVisibility(View.VISIBLE);}}
    @Override protected void onSaveInstanceState(Bundle out){if(model!=null)out.putString("requestKey",model.key);super.onSaveInstanceState(out);}
    @Override protected void onResume(){super.onResume();if(model!=null&&model.ready&&"notifications".equals(kind))render();}
}
