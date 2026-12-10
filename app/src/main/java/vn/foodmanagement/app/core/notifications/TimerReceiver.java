package vn.foodmanagement.app.core.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class TimerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){context.getSharedPreferences("cooking_timer",0).edit().remove("due").apply();Notifications.show(context,"cooking_timer","Đã hết giờ nấu!","Kiểm tra món ăn của bạn nhé.",200);}
}
