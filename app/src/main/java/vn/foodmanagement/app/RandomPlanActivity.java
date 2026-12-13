package vn.foodmanagement.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

/** Explicit preview -> atomic confirmation; no plan/shopping writes until the final tap. */
public final class RandomPlanActivity extends SessionActivity {
    private RandomPlanModel model;
    private LinearLayout settings,preview;
    private TextView error;
    private ProgressBar progress;
    private MaterialButton generate,confirm;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);if(!client.session.loggedIn())return;
        model=new ViewModelProvider(this).get(RandomPlanModel.class);
        LinearLayout root=Ui.column(this);setContentView(root);Ui.insets(root);root.addView(Ui.toolbar(this,"Bếp xếp thực đơn",true));
        LinearLayout body=Ui.form(this,root);settings=Ui.column(this);body.addView(settings);
        Ui.Field start=Ui.field(settings,"Bắt đầu từ ngày",InputType.TYPE_CLASS_TEXT).value(model.start);
        Ui.date(settings,start,"Bắt đầu từ ngày",model.start,false,this);watch(start,value->{if(!value.equals(model.start)){model.start=value;invalidatePreview();}});
        Ui.Field days=Ui.field(settings,"Xếp mấy ngày? (1–14)",InputType.TYPE_CLASS_NUMBER).value(model.days);watch(days,value->{if(!value.equals(model.days)){model.days=value;invalidatePreview();}});
        settings.addView(Ui.text(this,"Những bữa cần xếp",15,true));
        LinearLayout mealsRow=Ui.row(this);settings.addView(mealsRow);
        String[] codes={"BREAKFAST","LUNCH","DINNER","SNACK"},labels={"Sáng","Trưa","Tối","Bữa phụ"};
        for(int i=0;i<codes.length;i++){final String code=codes[i];CheckBox box=new CheckBox(this);box.setText(labels[i]);box.setChecked(model.meals.contains(code));box.setOnCheckedChangeListener((button,checked)->{if(checked)model.meals.add(code);else model.meals.remove(code);invalidatePreview();});mealsRow.addView(box);}
        android.widget.RadioGroup mode=new android.widget.RadioGroup(this);settings.addView(mode);
        android.widget.RadioButton any=new android.widget.RadioButton(this);any.setId(View.generateViewId());any.setText("Chọn món tự do — mua thêm nếu thiếu");
        android.widget.RadioButton fridge=new android.widget.RadioButton(this);fridge.setId(View.generateViewId());fridge.setText("Chỉ dùng đồ đang có trong tủ");
        mode.addView(any);mode.addView(fridge);mode.check("FRIDGE".equals(model.mode)?fridge.getId():any.getId());
        mode.setOnCheckedChangeListener((group,id)->{model.mode=id==fridge.getId()?"FRIDGE":"ANY";invalidatePreview();});
        CheckBox dessert=new CheckBox(this);dessert.setText("Thêm trái cây / món tráng miệng");dessert.setChecked(model.dessert);dessert.setOnCheckedChangeListener((b,checked)->{model.dessert=checked;invalidatePreview();});settings.addView(dessert);
        settings.addView(Ui.text(this,"Ngày đã có thực đơn sẽ được giữ lại. Gạo và gia vị được xem là có sẵn; có thể đổi trong cài đặt tủ lạnh.",12,false));
        progress=new ProgressBar(this);body.addView(progress);
        error=Ui.text(this,"",14,false);error.setTextColor(Ui.color(this,R.color.danger));body.addView(error);
        generate=Ui.button(this,"Gợi ý thực đơn",this::generate);body.addView(generate,Ui.match());
        preview=Ui.column(this);body.addView(preview);
        confirm=Ui.button(this,"Dùng thực đơn này & xem đồ cần mua",this::confirm);body.addView(confirm,Ui.match());
        model.<JsonObject>slot("generate").data().observe(this,result->{
            if(result.error!=null)error.setText(result.error);
            if(!result.loading&&result.error==null&&result.data!=null&&model.generated!=result.version){model.generated=result.version;model.preview=result.data;model.confirmBody=null;model.key=java.util.UUID.randomUUID().toString();renderPreview();}
            busy();
        });
        model.<JsonObject>slot("confirm").data().observe(this,result->{
            if(result.error!=null){
                error.setText(result.error);
                if(result.httpCode==400||result.httpCode==404||result.httpCode==409){model.confirmBody=null;model.preview=null;model.key=java.util.UUID.randomUUID().toString();renderPreview();}
            }
            if(!result.loading&&result.error==null&&result.data!=null&&model.confirmed!=result.version){
                model.confirmed=result.version;app.changed();
                android.widget.Toast.makeText(this,"Đã xếp xong. Đây là những gì cần mua.",android.widget.Toast.LENGTH_LONG).show();
                startActivity(new Intent(this,ShoppingListActivity.class));finish();return;
            }
            busy();
        });
        renderPreview();busy();
    }
    private void generate(){
        if(model.confirmBody!=null){error.setText("Kết quả lưu chưa rõ. Bấm xác nhận lại để kiểm tra, không xếp mới.");return;}
        try{
            int days=Integer.parseInt(model.days);if(days<1||days>14)throw new IllegalArgumentException("Chọn từ 1 đến 14 ngày.");
            String day=Validation.date(model.start,false);if(model.meals.isEmpty())throw new IllegalArgumentException("Chọn ít nhất một bữa.");
            JsonObject body=new JsonObject();body.addProperty("startDate",day);body.addProperty("days",days);body.addProperty("mode",model.mode);body.addProperty("includeDessert",model.dessert);body.addProperty("servings",1);
            JsonArray meals=new JsonArray();for(String meal:model.meals)meals.add(meal);body.add("meals",meals);error.setText("");model.run("generate",client.api().generatePlan(body));
        }catch(IllegalArgumentException exception){error.setText(exception.getMessage()==null?"Số ngày chưa đúng.":exception.getMessage());}
    }
    private void confirm(){
        if(model.preview==null)return;
        if(model.confirmBody==null){model.confirmBody=new JsonObject();model.confirmBody.add("days",model.preview.get("days").deepCopy());model.confirmBody.add("mode",model.preview.get("mode").deepCopy());}
        error.setText("");model.run("confirm",client.api().confirmGeneratedPlan(model.key,model.confirmBody));
    }
    private void renderPreview(){
        preview.removeAllViews();confirm.setVisibility(model.preview==null?View.GONE:View.VISIBLE);
        if(model.preview==null)return;
        Ui.space(preview,16);preview.addView(Ui.text(this,"Thực đơn gợi ý",18,true));
        for(JsonElement element:model.preview.getAsJsonArray("days")){
            JsonObject day=element.getAsJsonObject();String date=day.get("date").getAsString();
            preview.addView(Ui.text(this,Formats.date(date)+(day.get("retained").getAsBoolean()?" · Giữ thực đơn đã có":""),15,true));
            JsonArray plans=day.getAsJsonArray("plans");
            for(String meal:new String[]{"BREAKFAST","LUNCH","DINNER","SNACK"}){
                java.util.List<String> names=new java.util.ArrayList<>();
                for(JsonElement value:plans){JsonObject plan=value.getAsJsonObject();if(meal.equals(plan.get("meal").getAsString()))names.add(plan.get("recipeName").getAsString());}
                if(!names.isEmpty())preview.addView(Ui.text(this,mealName(meal)+": "+android.text.TextUtils.join(" · ",names),14,false));
            }
            if(plans.size()==0)preview.addView(Ui.text(this,"Tủ chưa đủ cho ngày này.",13,false));Ui.space(preview,12);
        }
        int warnings=model.preview.has("warnings")?model.preview.getAsJsonArray("warnings").size():0;
        if(warnings>0)preview.addView(Ui.text(this,"Một số bữa chưa xếp đủ vì thiếu nguyên liệu hoặc món phù hợp. Có thể chọn tự do hoặc xếp lại.",13,false));
    }
    private String mealName(String meal){return "BREAKFAST".equals(meal)?"Sáng":"LUNCH".equals(meal)?"Trưa":"DINNER".equals(meal)?"Tối":"Bữa phụ";}
    private void invalidatePreview(){if(preview==null)return;if(model.confirmBody!=null)return;model.preview=null;renderPreview();}
    private void watch(Ui.Field field,java.util.function.Consumer<String> update){field.edit.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){update.accept(s.toString());}public void afterTextChanged(Editable s){}});}
    private boolean loading(String key){RequestModel.State<?> state=model.slot(key).value();return state!=null&&state.loading;}
    private void busy(){boolean active=loading("generate")||loading("confirm");progress.setVisibility(active?View.VISIBLE:View.GONE);generate.setEnabled(!active&&model.confirmBody==null);confirm.setEnabled(!active);enable(settings,!active&&model.confirmBody==null);}
    private void enable(android.view.ViewGroup group,boolean value){for(int i=0;i<group.getChildCount();i++){View view=group.getChildAt(i);view.setEnabled(value);if(view instanceof android.view.ViewGroup)enable((android.view.ViewGroup)view,value);}}
}
