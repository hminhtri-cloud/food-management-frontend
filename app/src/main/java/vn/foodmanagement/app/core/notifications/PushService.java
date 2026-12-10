package vn.foodmanagement.app.core.notifications;

import androidx.annotation.NonNull;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import vn.foodmanagement.app.FoodApp;

public final class PushService extends FirebaseMessagingService {
    @Override public void onNewToken(@NonNull String token){FoodApp app=(FoodApp)getApplication();app.client().session.setPush(token);Notifications.registerToken(app,token);}
    @Override public void onMessageReceived(@NonNull RemoteMessage message){FoodApp app=(FoodApp)getApplication();if(!app.client().session.loggedIn())return;
        String title=message.getNotification()==null?"Bếp Nhà":message.getNotification().getTitle();
        String text=message.getNotification()==null?"Mở tủ lạnh để kiểm tra nguyên liệu sắp hết hạn.":message.getNotification().getBody();
        Notifications.show(this,"expiry_reminders",title==null?"Bếp Nhà":title,text==null?"Kiểm tra tủ lạnh của bạn":text,100);
    }
}
