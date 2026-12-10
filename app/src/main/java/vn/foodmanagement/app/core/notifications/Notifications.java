package vn.foodmanagement.app.core.notifications;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.gson.JsonObject;
import java.util.concurrent.atomic.AtomicBoolean;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.foodmanagement.app.FoodApp;
import vn.foodmanagement.app.R;
import vn.foodmanagement.app.core.model.Models.Envelope;
import vn.foodmanagement.app.features.auth.AuthActivity;

public final class Notifications {
    private static final AtomicBoolean registering=new AtomicBoolean(false);
    private Notifications() {}
    public static void channels(Context context) {
        if(Build.VERSION.SDK_INT<26)return;
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        if(manager==null)return;
        manager.createNotificationChannel(new NotificationChannel("expiry_reminders","Nhắc hạn dùng",NotificationManager.IMPORTANCE_DEFAULT));
        NotificationChannel timer=new NotificationChannel("cooking_timer","Hẹn giờ nấu ăn",NotificationManager.IMPORTANCE_HIGH);
        timer.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());manager.createNotificationChannel(timer);
    }
    public static boolean allowed(Context context) { return (Build.VERSION.SDK_INT<33||ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled(); }
    public static boolean configured(Context context) { return !FirebaseApp.getApps(context).isEmpty(); }
    public static String status(FoodApp app) {
        if(!configured(app))return"Ứng dụng chưa được cấu hình Firebase. Các chức năng khác vẫn hoạt động; thêm google-services.json để bật nhận push.";
        if(!allowed(app))return"Android chưa cấp quyền thông báo cho ứng dụng.";
        return app.client().session.deviceId()>0?"Thiết bị đã đăng ký nhận push với backend.":"Thiết bị chưa đăng ký thành công. Kiểm tra mạng rồi đăng ký lại.";
    }
    public static void register(FoodApp app) {
        if(!app.client().session.loggedIn()||app.client().session.admin()||!configured(app)||!allowed(app))return;
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token->{app.client().session.setPush(token);registerToken(app,token);});
    }
    public static void registerToken(FoodApp app,String token) {
        if(!app.client().session.loggedIn()||app.client().session.admin()||!registering.compareAndSet(false,true))return;
        String refresh=app.client().session.refresh();long previous=app.client().session.deviceId();JsonObject body=new JsonObject();body.addProperty("fcmToken",token);body.addProperty("platform","ANDROID");
        app.client().api().device(body).enqueue(new Callback<Envelope>(){
            @Override public void onResponse(Call<Envelope> call,Response<Envelope> response){registering.set(false);
                if(!refresh.equals(app.client().session.refresh())){register(app);return;}
                if(response.isSuccessful()&&response.body()!=null&&response.body().device!=null){long id=response.body().device.id;boolean changed=app.client().session.deviceId()!=id;app.client().session.setDevice(id);if(changed)app.changed();if(previous>0&&previous!=id)app.client().api().deleteDevice(previous).enqueue(ignore());}
                String latest=app.client().session.pushToken();if(latest!=null&&!latest.equals(token))registerToken(app,latest);
            }
            @Override public void onFailure(Call<Envelope> call,Throwable error){registering.set(false);if(!refresh.equals(app.client().session.refresh()))register(app);}
        });
    }
    public static void logout(FoodApp app) {
        String refresh=app.client().session.refresh();long id=app.client().session.deviceId();
        Runnable logout=()->{JsonObject body=new JsonObject();body.addProperty("refreshToken",refresh);app.client().api().logout(body).enqueue(new Callback<Envelope>(){
            public void onResponse(Call<Envelope> call,Response<Envelope> response){app.client().session.expireIf(refresh);}
            public void onFailure(Call<Envelope> call,Throwable error){app.client().session.expireIf(refresh);}
        });};
        if(configured(app))FirebaseMessaging.getInstance().deleteToken();
        if(id>0&&!app.client().session.admin())app.client().api().deleteDevice(id).enqueue(new Callback<Envelope>(){public void onResponse(Call<Envelope> c,Response<Envelope> r){logout.run();}public void onFailure(Call<Envelope> c,Throwable t){logout.run();}});else logout.run();
    }
    private static Callback<Envelope> ignore(){return new Callback<Envelope>(){public void onResponse(Call<Envelope> c,Response<Envelope> r){}public void onFailure(Call<Envelope> c,Throwable t){}};}
    public static void show(Context context,String channel,String title,String message,int id) {
        if(!allowed(context))return;channels(context);
        Intent open=new Intent(context,AuthActivity.class).putExtra("openScreen",channel.equals("expiry_reminders")?"fridge":"home").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent intent=PendingIntent.getActivity(context,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder=new NotificationCompat.Builder(context,channel).setSmallIcon(R.drawable.ic_meal).setContentTitle(title).setContentText(message).setStyle(new NotificationCompat.BigTextStyle().bigText(message)).setAutoCancel(true).setContentIntent(intent);
        if(channel.equals("cooking_timer"))builder.setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH);
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);if(manager!=null)manager.notify(id,builder.build());
    }
    public static void timer(Activity activity,int minutes) {
        AlarmManager manager=(AlarmManager)activity.getSystemService(Context.ALARM_SERVICE);if(manager==null)return;
        if(Build.VERSION.SDK_INT>=31&&!manager.canScheduleExactAlarms()){
            new MaterialAlertDialogBuilder(activity).setTitle("Nhắc đúng giờ?").setMessage("Android cần quyền Báo thức và lời nhắc để nhắc chính xác. Nhắc gần đúng có thể bị trễ khi máy tiết kiệm pin.")
                .setNegativeButton("Hủy",null).setNeutralButton("Cấp quyền",(d,w)->{try{activity.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+activity.getPackageName())));Toast.makeText(activity,"Cho phép rồi quay lại đặt hẹn giờ.",Toast.LENGTH_LONG).show();}catch(Exception error){Toast.makeText(activity,"Không mở được cài đặt báo thức.",Toast.LENGTH_LONG).show();}})
                .setPositiveButton("Nhắc gần đúng",(d,w)->schedule(activity,manager,minutes,false)).show();
        }else schedule(activity,manager,minutes,true);
    }
    private static PendingIntent timerIntent(Context context){return PendingIntent.getBroadcast(context,501,new Intent(context,TimerReceiver.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private static void schedule(Context context,AlarmManager manager,int minutes,boolean exact){long at=System.currentTimeMillis()+minutes*60000L;PendingIntent intent=timerIntent(context);
        try{if(exact)manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,intent);else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,intent);
            context.getSharedPreferences("cooking_timer",0).edit().putLong("due",at).apply();Toast.makeText(context,"Đã đặt hẹn giờ "+minutes+" phút"+(exact?"":" (gần đúng)"),Toast.LENGTH_LONG).show();
        }catch(SecurityException error){Toast.makeText(context,"Chưa có quyền đặt hẹn giờ chính xác.",Toast.LENGTH_LONG).show();}}
    public static void cancelTimer(Context context){AlarmManager manager=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);if(manager!=null)manager.cancel(timerIntent(context));context.getSharedPreferences("cooking_timer",0).edit().remove("due").apply();}
    public static void openSettings(Activity activity){Intent intent;if(Build.VERSION.SDK_INT>=26)intent=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,activity.getPackageName());else intent=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+activity.getPackageName()));try{activity.startActivity(intent);}catch(Exception error){Toast.makeText(activity,"Mở cài đặt Android để bật thông báo cho Bếp Nhà.",Toast.LENGTH_LONG).show();}}
}
