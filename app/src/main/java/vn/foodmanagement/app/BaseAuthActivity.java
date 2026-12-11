package vn.foodmanagement.app;

import vn.foodmanagement.app.FormModel;
import vn.foodmanagement.app.Ui;
import vn.foodmanagement.app.MainActivity;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import com.google.gson.JsonObject;
import vn.foodmanagement.app.FoodApp;
import vn.foodmanagement.app.R;
import vn.foodmanagement.app.RetrofitClient;
import vn.foodmanagement.app.Validation;
import vn.foodmanagement.app.Notifications;

/** Shared authentication behavior. Open Login/Register/ForgotPassword/ResetPasswordActivity. */
public abstract class BaseAuthActivity extends AppCompatActivity {
    protected abstract String authMode();
    protected abstract int layoutResource();
    private FormModel model;
    private RetrofitClient client;
    private LinearLayout root,body;
    private TextView error;
    private ProgressBar progress;
    private MaterialButton submit,resend;
    private CountDownTimer cooldown;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); client=((FoodApp)getApplication()).client();
        if(client.session.loggedIn()) { enter();return; }
        model=new ViewModelProvider(this).get(FormModel.class);
        if(!model.initialized) {
            model.initialized=true;
            model.mode=authMode();
            String identifier=getIntent().getStringExtra("identifier");
            if(identifier!=null)model.fields.put("identifier",identifier);
            model.cooldownUntil=getIntent().getLongExtra("cooldownUntil",0);
        }
        render();
        model.<Auth>slot("login").data().observe(this,result->{
            busy(result.loading); showError(result.error);
            if(!result.loading && result.error==null && result.data!=null && model.handledLogin!=result.version) {
                model.handledLogin=result.version;
                try { client.session.login(result.data,model.loginPortal); model.fields.remove("password"); Notifications.register((FoodApp)getApplication()); enter(); }
                catch(RuntimeException failure) { showError(failure.getMessage()); }
            }
        });
        model.<Envelope>slot("operation").data().observe(this,result->{
            busy(result.loading); showError(result.error);
            if(!result.loading && result.error==null && result.data!=null && model.handled!=result.version) {
                model.handled=result.version;
                if("forgot".equals(model.mode)) { model.cooldownUntil=System.currentTimeMillis()+60000;changeMode("reset"); }
                else if("register".equals(model.mode)||"reset".equals(model.mode)) { Toast.makeText(this,result.data.message,Toast.LENGTH_LONG).show();changeMode("login"); }
                else startCooldown();
            }
        });
    }
    private void enter() { String screen=getIntent().getStringExtra("openScreen");if(screen==null&&"EXPIRY_REMINDER".equals(getIntent().getStringExtra("type")))screen="fridge";startActivity(new Intent(this,MainActivity.class).putExtra("openScreen",screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish(); }
    private void render() {
        if(cooldown!=null)cooldown.cancel();
        root=Ui.screen(this,layoutResource());
        body=Ui.form(this,root);
        Ui.space(body,24); body.addView(Ui.text(this,"Bếp Nhà",36,true));
        TextView intro=Ui.text(this,"Bếp gọn mỗi ngày. Dùng hết nguyên liệu, nấu món bạn thích.",17,false); intro.setTextColor(Ui.color(this,R.color.muted));body.addView(intro);Ui.space(body,24);
        if("login".equals(model.mode)) {
            LinearLayout roles=Ui.row(this);
            roles.addView(Ui.outline(this,model.admin?"Người dùng":"✓ Người dùng",()->switchPortal(false)),new LinearLayout.LayoutParams(0,-2,1));
            roles.addView(Ui.outline(this,model.admin?"✓ Quản trị":"Quản trị",()->switchPortal(true)),new LinearLayout.LayoutParams(0,-2,1));body.addView(roles);Ui.space(body,16);
        }
        String heading="register".equals(model.mode)?"Tạo tài khoản":"forgot".equals(model.mode)?"Quên mật khẩu":"reset".equals(model.mode)?"Đặt lại mật khẩu":model.admin?"Đăng nhập quản trị":"Chào mừng trở lại";
        body.addView(Ui.text(this,heading,24,true));Ui.space(body,18);
        if("register".equals(model.mode)) {
            field("name","Họ và tên",InputType.TYPE_CLASS_TEXT);
            field("email","Email (có thể bỏ trống nếu dùng SĐT)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            field("phone","Số điện thoại",InputType.TYPE_CLASS_PHONE);
        } else if(!"reset".equals(model.mode)) field("identifier","Email hoặc số điện thoại",InputType.TYPE_CLASS_TEXT).edit.setId(R.id.auth_identifier);
        if("reset".equals(model.mode)) {
            body.addView(Ui.text(this,"Mã xác nhận cho "+model.fields.getOrDefault("identifier","")+". Nếu tài khoản hợp lệ, mã có hiệu lực 5 phút.",14,false));Ui.space(body,12);
            field("otp","Mã OTP 6 chữ số",InputType.TYPE_CLASS_NUMBER);
        }
        if(!"forgot".equals(model.mode)) {
            field("password","reset".equals(model.mode)?"Mật khẩu mới":"Mật khẩu",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD).edit.setId(R.id.auth_password);
            if(!"login".equals(model.mode)) field("confirm","Nhập lại mật khẩu",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        error=Ui.text(this,"",14,false);error.setTextColor(Ui.color(this,R.color.danger));error.setVisibility(View.GONE);body.addView(error);
        progress=new ProgressBar(this);progress.setVisibility(View.GONE);body.addView(progress);Ui.space(body,8);
        submit=Ui.button(this,"login".equals(model.mode)?"Đăng nhập":"register".equals(model.mode)?"Tạo tài khoản":"forgot".equals(model.mode)?"Gửi mã xác nhận":"Xác nhận và đổi mật khẩu",this::submit);
        submit.setId(R.id.auth_submit);body.addView(submit,Ui.match());
        if("login".equals(model.mode) && !model.admin) {
            body.addView(Ui.outline(this,"Chưa có tài khoản? Đăng ký",()->changeMode("register")),Ui.match());
            body.addView(Ui.outline(this,"Quên mật khẩu",()->changeMode("forgot")),Ui.match());
        } else if(!"login".equals(model.mode)) body.addView(Ui.outline(this,"Quay lại đăng nhập",()->changeMode("login")),Ui.match());
        if("reset".equals(model.mode)) { resend=Ui.outline(this,"Gửi lại mã",this::resend);body.addView(resend,Ui.match());startCooldown(); }
        else resend=null;
        Ui.space(body,16);body.addView(Ui.text(this,model.admin?"Tài khoản quản trị được cấp riêng. Liên hệ người quản lý nếu cần khôi phục quyền truy cập.":"Phiên đăng nhập được mã hóa bằng Android Keystore. Ứng dụng không lưu mật khẩu.",13,false));
        busy(inFlight());
    }
    private Ui.Field field(String key,String label,int type) {
        Ui.Field field=Ui.field(body,label,type).value(model.fields.getOrDefault(key,""));field.edit.setSaveEnabled(false);
        field.edit.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int count,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){model.fields.put(key,s.toString());if(error!=null)error.setVisibility(View.GONE);}public void afterTextChanged(Editable s){}});
        return field;
    }
    private void switchPortal(boolean admin) { if(inFlight()||model.admin==admin)return;model.admin=admin;model.fields.remove("password");render(); }
    private void changeMode(String mode) {
        if(inFlight())return;
        Intent intent=new Intent(this,ScreenNavigator.authentication(mode))
                .putExtra("identifier",value("identifier"))
                .putExtra("cooldownUntil",model.cooldownUntil)
                .putExtra("openScreen",getIntent().getStringExtra("openScreen"))
                .putExtra("type",getIntent().getStringExtra("type"));
        if("login".equals(mode))intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        if(!"login".equals(model.mode))finish();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);setIntent(intent);
        String identifier=intent.getStringExtra("identifier");
        if(identifier!=null)model.fields.put("identifier",identifier);
        model.fields.remove("password");model.fields.remove("confirm");render();
    }
    private String value(String key) { return model.fields.getOrDefault(key,""); }
    private void submit() {
        if(inFlight())return;
        try {
            JsonObject body=new JsonObject();
            switch(model.mode) {
                case "register":
                    body.addProperty("fullName",Validation.required(value("name"),"họ tên"));
                    if(!value("email").trim().isEmpty())body.addProperty("email",Validation.identifier(value("email")));
                    if(!value("phone").trim().isEmpty()) { String phone=Validation.identifier(value("phone"));if(phone.contains("@"))throw new IllegalArgumentException("SĐT không hợp lệ");body.addProperty("phone",phone); }
                    if(!body.has("email")&&!body.has("phone"))throw new IllegalArgumentException("Cần email hoặc số điện thoại");
                    body.addProperty("password",confirmedPassword());
                    model.fields.put("identifier",body.has("email")?body.get("email").getAsString():body.get("phone").getAsString());
                    model.run("operation",client.publicApi(false).register(body));break;
                case "forgot": body=identity();model.run("operation",client.publicApi(false).forgot(body));break;
                case "reset":
                    body=identity();String otp=Validation.required(value("otp"),"OTP");if(!otp.matches("\\d{6}"))throw new IllegalArgumentException("OTP cần đúng 6 chữ số");
                    body.addProperty("otp",otp);body.addProperty("newPassword",confirmedPassword());model.run("operation",client.publicApi(false).reset(body));break;
                default:
                    model.loginPortal=model.admin;
                    body.addProperty("identifier",Validation.required(value("identifier"),"email hoặc SĐT"));
                    if(value("password").isEmpty())throw new IllegalArgumentException("Vui lòng nhập mật khẩu");
                    body.addProperty("password",value("password"));body.addProperty("deviceName",android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL);
                    model.run("login",client.publicApi(model.admin).login(body));
            }
        } catch(IllegalArgumentException failure) { showError(failure.getMessage()); }
    }
    private String confirmedPassword() { String password=Validation.password(value("password"));if(!password.equals(value("confirm")))throw new IllegalArgumentException("Mật khẩu xác nhận không khớp");return password; }
    private JsonObject identity() { String identifier=Validation.identifier(value("identifier"));JsonObject body=new JsonObject();body.addProperty(identifier.contains("@")?"email":"phone",identifier);return body; }
    private void resend() { if(System.currentTimeMillis()<model.cooldownUntil)return;model.cooldownUntil=System.currentTimeMillis()+60000;model.run("operation",client.publicApi(false).forgot(identity()));startCooldown(); }
    private void startCooldown() {
        if(resend==null)return;if(cooldown!=null)cooldown.cancel();long remaining=model.cooldownUntil-System.currentTimeMillis();
        if(remaining<=0){resend.setEnabled(true);resend.setText("Gửi lại mã");return;}
        resend.setEnabled(false);cooldown=new CountDownTimer(remaining,1000){public void onTick(long left){resend.setText("Gửi lại sau "+(left/1000+1)+" giây");}public void onFinish(){resend.setEnabled(true);resend.setText("Gửi lại mã");}}.start();
    }
    private boolean inFlight(){vn.foodmanagement.app.RequestModel.State<Auth> login=model.<Auth>slot("login").value();vn.foodmanagement.app.RequestModel.State<Envelope> operation=model.<Envelope>slot("operation").value();return login!=null&&login.loading||operation!=null&&operation.loading;}
    private void busy(boolean loading) { boolean active=loading||inFlight();if(body!=null)enable(body,!active);if(progress!=null)progress.setVisibility(active?View.VISIBLE:View.GONE);if(resend!=null&&!active)startCooldown(); }
    private void enable(android.view.ViewGroup group,boolean value){for(int i=0;i<group.getChildCount();i++){View child=group.getChildAt(i);child.setEnabled(value);if(child instanceof android.view.ViewGroup)enable((android.view.ViewGroup)child,value);}}
    private void showError(String value) { if(error!=null){error.setText(value);error.setVisibility(value==null?View.GONE:View.VISIBLE);} }
    @Override protected void onDestroy() { if(cooldown!=null)cooldown.cancel();super.onDestroy(); }
}
