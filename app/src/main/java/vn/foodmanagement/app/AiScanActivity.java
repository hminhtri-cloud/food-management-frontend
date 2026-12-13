package vn.foodmanagement.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.UUID;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/** A bounded, user-confirmed scan workflow. No AI result is trusted as a stock write. */
public abstract class AiScanActivity extends SessionActivity {
    protected abstract boolean receiptMode();
    private AiScanModel model;
    private LinearLayout results;
    private TextView error;
    private ProgressBar progress;
    private MaterialButton choose,camera,save;
    private final ActivityResultLauncher<String[]> picker=registerForActivityResult(
        new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)upload(uri);});
    private final ActivityResultLauncher<Uri> capture=registerForActivityResult(
        new ActivityResultContracts.TakePicture(),ok->{
            if(ok&&model.cameraUri!=null)upload(Uri.parse(model.cameraUri));
        });
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(!client.session.loggedIn())return;
        model=new ViewModelProvider(this).get(AiScanModel.class);
        if(state!=null&&model.cameraUri==null)model.cameraUri=state.getString("cameraUri");
        if(state!=null&&model.drafts.isEmpty()&&state.getString("drafts")!=null){
            try{
                AiScanModel.Draft[] restored=new com.google.gson.Gson().fromJson(state.getString("drafts"),AiScanModel.Draft[].class);
                if(restored!=null)java.util.Collections.addAll(model.drafts,restored);
                model.importKey=state.getString("importKey",model.importKey);
                model.importBody=state.getString("importBody");
                model.submitted=state.getBoolean("submitted",false);
            }catch(RuntimeException ignored){ /* Malformed state is never submitted automatically. */ }
        }
        LinearLayout root=Ui.column(this);setContentView(root);Ui.insets(root);
        root.addView(Ui.toolbar(this,receiptMode()?"Scan hóa đơn":"Nhận diện nguyên liệu",true));
        LinearLayout body=Ui.form(this,root);
        body.addView(Ui.text(this,"Chụp nguyên liệu hoặc chọn ảnh. Kiểm tra các dòng trước khi thêm vào tủ.",14,false));
        choose=Ui.button(this,"Chọn ảnh",()->consent(()->picker.launch(new String[]{"image/jpeg","image/png","image/webp"})));
        camera=Ui.outline(this,"Chụp ảnh",()->consent(this::takePhoto));
        LinearLayout imageActions=Ui.row(this);imageActions.addView(choose,new LinearLayout.LayoutParams(0,-2,1));imageActions.addView(camera,new LinearLayout.LayoutParams(0,-2,1));body.addView(imageActions);
        progress=new ProgressBar(this);body.addView(progress);
        error=Ui.text(this,"",14,false);error.setTextColor(Ui.color(this,R.color.danger));body.addView(error);
        results=Ui.column(this);body.addView(results);
        save=Ui.button(this,"Xác nhận thêm vào tủ",this::submit);body.addView(save,Ui.match());
        model.<RecognitionEnvelope>slot("scan").data().observe(this,result->{
            if(result.error!=null)showError(result.error);
            if(!result.loading&&result.error==null&&result.data!=null&&model.scanHandled!=result.version){
                model.scanHandled=result.version;
                model.drafts.clear();model.submitted=false;model.importBody=null;
                model.importKey=UUID.randomUUID().toString();
                Recognition recognition=result.data.recognition;
                if(recognition==null||recognition.items==null){showError("Phản hồi AI thiếu danh sách");}
                else for(RecognitionItem item:recognition.items)model.drafts.add(new AiScanModel.Draft(item));
                renderDrafts();
            }
            busy();
        });
        model.<Envelope>slot("import").data().observe(this,result->{
            if(result.error!=null){
                if(result.httpCode==400||result.httpCode==404){
                    model.importBody=null;model.importKey=UUID.randomUUID().toString();
                    showError(result.error+" · Anh có thể sửa các mục rồi gửi lại.");
                }else showError(result.error+" · Nếu mất mạng, giữ nguyên nội dung và gửi lại để không tạo trùng.");
            }
            if(!result.loading&&result.error==null&&result.data!=null&&model.importHandled!=result.version){
                model.importHandled=result.version;model.submitted=true;app.changed();
                showError("Đã thêm các mục đã xác nhận vào tủ lạnh.");
            }
            busy();
        });
        renderDrafts();busy();
        if(getIntent().getBooleanExtra("camera",false)&&!model.cameraStarted&&model.drafts.isEmpty()){
            model.cameraStarted=true;new Handler(Looper.getMainLooper()).post(()->consent(this::takePhoto));
        }
    }
    private void consent(Runnable action){
        if(model.importBody!=null&&!model.submitted){showError("Kết quả lưu trước chưa rõ. Hãy xác nhận gửi lại hoặc kiểm tra tủ trước khi scan ảnh khác.");return;}
        new MaterialAlertDialogBuilder(this).setTitle("Gửi ảnh để phân tích?")
            .setMessage("Ảnh sẽ được xử lý bởi dịch vụ AI Gemini. Kết quả chỉ là đề xuất, chưa ghi vào tủ.")
            .setNegativeButton("Hủy",null).setPositiveButton("Tiếp tục",(d,w)->action.run()).show();
    }
    private void takePhoto(){
        try{
            File dir=new File(getCacheDir(),"ai-camera");if(!dir.exists()&&!dir.mkdirs())throw new java.io.IOException();
            File photo=File.createTempFile("scan-",".jpg",dir);
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",photo);
            model.cameraUri=uri.toString();capture.launch(uri);
        }catch(Exception failure){showError("Không mở được Camera. Anh có thể chụp bằng ứng dụng máy ảnh rồi chọn ảnh.");}
    }
    private void upload(Uri uri){
        model.reading=true;error.setText("");busy();
        Context app=getApplicationContext();AiScanModel target=model;
        // Provider stream and decoding stay off the UI thread, with bounded input and dimensions.
        new Thread(()->{
            try(InputStream stream=app.getContentResolver().openInputStream(uri);
                ByteArrayOutputStream input=new ByteArrayOutputStream()){
                if(stream==null)throw new IllegalArgumentException("Không đọc được ảnh");
                byte[] buffer=new byte[8192];int count,total=0;
                while((count=stream.read(buffer))!=-1){total+=count;if(total>20*1024*1024)throw new IllegalArgumentException("Ảnh nguồn tối đa 20 MB");input.write(buffer,0,count);}
                byte[] bytes=input.toByteArray();BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
                if(bounds.outWidth<1||bounds.outHeight<1||(long)bounds.outWidth*bounds.outHeight>64000000)throw new IllegalArgumentException("Ảnh không hợp lệ hoặc quá lớn");
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;
                while(Math.max(bounds.outWidth,bounds.outHeight)/options.inSampleSize>1600)options.inSampleSize*=2;
                Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
                if(bitmap==null)throw new IllegalArgumentException("Không giải mã được ảnh");
                // Apply camera EXIF before re-encoding strips location/orientation metadata.
                try{
                    android.media.ExifInterface exif=new android.media.ExifInterface(new java.io.ByteArrayInputStream(bytes));
                    android.graphics.Matrix matrix=new android.graphics.Matrix();
                    int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
                    switch(orientation){
                        case 2:matrix.setScale(-1,1);break;
                        case 3:matrix.setRotate(180);break;
                        case 4:matrix.setScale(1,-1);break;
                        case 5:matrix.setRotate(90);matrix.postScale(-1,1);break;
                        case 6:matrix.setRotate(90);break;
                        case 7:matrix.setRotate(-90);matrix.postScale(-1,1);break;
                        case 8:matrix.setRotate(-90);break;
                        default:break;
                    }
                    if(!matrix.isIdentity()){
                        Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
                        if(rotated!=bitmap){bitmap.recycle();bitmap=rotated;}
                    }
                }catch(java.io.IOException ignored){ /* Images without EXIF remain usable. */ }
                ByteArrayOutputStream compressed=new ByteArrayOutputStream();
                try{bitmap.compress(Bitmap.CompressFormat.JPEG,88,compressed);}finally{bitmap.recycle();}
                byte[] payload=compressed.toByteArray();
                MultipartBody.Part part=MultipartBody.Part.createFormData("image","scan.jpg",RequestBody.create(payload,MediaType.get("image/jpeg")));
                new Handler(Looper.getMainLooper()).post(()->{
                    target.reading=false;
                    target.run("scan",receiptMode()?client.api().scanReceipt(part):client.api().recognizeIngredients(part));
                });
            }catch(Exception failure){
                new Handler(Looper.getMainLooper()).post(()->{target.reading=false;if(!isDestroyed()){showError(failure.getMessage());busy();}});
            }finally{
                if("content".equals(uri.getScheme())&&uri.getAuthority()!=null&&uri.getAuthority().equals(app.getPackageName()+".files"))
                    try{app.getContentResolver().delete(uri,null,null);}catch(RuntimeException ignored){}
            }
        },"ai-image-reader").start();
    }
    private void renderDrafts(){
        results.removeAllViews();
        if(model.drafts.isEmpty()){results.addView(Ui.text(this,"Chưa có ảnh. Chụp rõ, đủ sáng để Bếp nhận đúng hơn.",14,false));return;}
        TextView count=Ui.text(this,"",16,true);results.addView(count);
        Runnable selection=()->count.setText("Chọn để thêm · "+model.drafts.stream().filter(d->d.selected).count()+"/"+model.drafts.size());selection.run();
        int index=0;
        for(AiScanModel.Draft draft:model.drafts){
            RecognitionItem item=draft.item;
            final int rowIndex=index;
            LinearLayout row=Ui.row(this);
            CheckBox selected=new CheckBox(this);
            selected.setTag("ai-select:"+index);
            String name=item.ingredientName!=null?item.ingredientName:item.detectedName==null?"Nguyên liệu":item.detectedName;
            selected.setText(name+": "+(draft.quantity.isEmpty()?"chưa rõ lượng":draft.quantity+" "+draft.effectiveUnit())+(item.ingredientId==null?" · cần chọn tên":""));
            selected.setTextSize(14);selected.setChecked(draft.selected);selected.setOnCheckedChangeListener((b,value)->{draft.selected=value;selection.run();});
            row.addView(selected,new LinearLayout.LayoutParams(0,-2,1));
            MaterialButton edit=Ui.outline(this,"✎",()->editDraft(draft,rowIndex));edit.setContentDescription("Sửa "+name);edit.setTag("ai-edit:"+index);
            edit.setPadding(Ui.dp(this,8),0,Ui.dp(this,8),0);edit.setTextSize(13);edit.setSingleLine(true);edit.setMinWidth(0);
            row.addView(edit,new LinearLayout.LayoutParams(Ui.dp(this,48),Ui.dp(this,48)));results.addView(row,Ui.match());
            View divider=new View(this);divider.setBackgroundColor(Ui.color(this,R.color.line));results.addView(divider,new LinearLayout.LayoutParams(-1,Ui.dp(this,1)));
            index++;
        }
        results.addView(Ui.text(this,"Chỉ thêm những dòng anh tích chọn. Chạm ✎ để sửa lượng.",12,false));
    }
    private void editDraft(AiScanModel.Draft draft,int index){
        LinearLayout body=Ui.column(this);body.setPadding(Ui.dp(this,22),Ui.dp(this,12),Ui.dp(this,22),0);
        MaterialButton match=Ui.outline(this,draft.item.ingredientName==null?"Chọn nguyên liệu":draft.item.ingredientName,()->{});
        match.setOnClickListener(v->Pickers.show(this,"Chọn nguyên liệu",q->client.api().ingredients(q),i->i.name,i->{
            draft.item.ingredientId=i.id;draft.item.ingredientName=i.name;draft.item.defaultUnit=i.defaultUnit;draft.item.selectionTip=i.selectionTip;draft.selected=true;match.setText(i.name);
        }));body.addView(match,Ui.match());
        Ui.Field quantity=Ui.field(body,"Số lượng",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL).value(draft.quantity);
        quantity.edit.setTag("ai-quantity:"+index);bind(quantity,value->draft.quantity=value);
        Ui.Field unit=Ui.field(body,"Đơn vị (để trống dùng "+draft.effectiveUnit()+")",InputType.TYPE_CLASS_TEXT).value(draft.unit);
        unit.edit.setTag("ai-unit:"+index);bind(unit,value->draft.unit=value);
        Ui.Field expiry=Ui.field(body,"Hạn dùng (không bắt buộc)",InputType.TYPE_CLASS_TEXT).value(draft.expiry);
        expiry.edit.setTag("ai-expiry:"+index);bind(expiry,value->draft.expiry=value);Ui.expiry(body,expiry,draft.expiry);
        if(draft.item.selectionTip!=null)body.addView(Ui.outline(this,"Mẹo chọn khi mua",()->Ui.info(this,"Mẹo chọn",draft.item.selectionTip)),Ui.match());
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(body);
        new MaterialAlertDialogBuilder(this).setTitle("Sửa nguyên liệu").setView(scroll).setPositiveButton("Xong",(d,w)->renderDrafts()).setNegativeButton("Đóng",(d,w)->renderDrafts()).setOnCancelListener(d->renderDrafts()).show();
    }
    private void bind(Ui.Field field,java.util.function.Consumer<String> changed){
        field.edit.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){changed.accept(s.toString());}
            public void afterTextChanged(Editable s){}
        });
    }
    private void submit(){
        if(model.submitted||isLoading("import"))return;
        try{
            JsonArray items=new JsonArray();
            for(AiScanModel.Draft draft:model.drafts)if(draft.selected){
                if(draft.item.ingredientId==null)throw new IllegalArgumentException("Chọn nguyên liệu chuẩn cho "+draft.item.detectedName);
                JsonObject item=new JsonObject();item.addProperty("ingredientId",draft.item.ingredientId);
                item.addProperty("quantity",Validation.quantity(draft.quantity,false));item.addProperty("unit",draft.effectiveUnit());
                String expiry=Validation.date(draft.expiry,true);if(expiry==null)item.add("expiresAt",JsonNull.INSTANCE);else item.addProperty("expiresAt",expiry);
                items.add(item);
            }
            if(items.size()==0)throw new IllegalArgumentException("Tích chọn ít nhất một mục đã kiểm tra");
            JsonObject body=new JsonObject();body.add("items",items);
            if(model.importBody!=null&&!model.importBody.equals(body.toString()))
                throw new IllegalArgumentException("Nội dung đã thay đổi sau lần gửi. Kiểm tra tủ trước; không gửi lại nội dung khác khi chưa rõ kết quả.");
            model.importBody=body.toString();error.setText("");
            model.run("import",client.api().importIngredients(model.importKey,body));
        }catch(IllegalArgumentException failure){showError(failure.getMessage());}
    }
    private boolean isLoading(String key){RequestModel.State<?> state=model.slot(key).value();return state!=null&&state.loading;}
    private void busy(){
        boolean active=model.reading||isLoading("scan")||isLoading("import");
        progress.setVisibility(active?View.VISIBLE:View.GONE);choose.setEnabled(!active);camera.setEnabled(!active);
        save.setEnabled(!active&&!model.submitted&&!model.drafts.isEmpty());
        save.setText(model.submitted?"Đã lưu vào tủ":"Xác nhận thêm vào tủ");
        enable(results,!active&&model.importBody==null);
    }
    private void enable(android.view.ViewGroup parent,boolean enabled){for(int i=0;i<parent.getChildCount();i++){View child=parent.getChildAt(i);child.setEnabled(enabled);if(child instanceof android.view.ViewGroup)enable((android.view.ViewGroup)child,enabled);}}
    private void showError(String value){error.setText(value==null?"Không xử lý được yêu cầu":value);}
    @Override protected void onSaveInstanceState(Bundle state){
        if(model!=null){
            state.putString("cameraUri",model.cameraUri);
            state.putString("drafts",new com.google.gson.Gson().toJson(model.drafts));
            state.putString("importKey",model.importKey);state.putString("importBody",model.importBody);
            state.putBoolean("submitted",model.submitted);
        }
        super.onSaveInstanceState(state);
    }
}
