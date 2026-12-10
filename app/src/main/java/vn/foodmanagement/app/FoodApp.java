package vn.foodmanagement.app;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.MutableLiveData;
import vn.foodmanagement.app.core.network.ApiClient;
import vn.foodmanagement.app.core.notifications.Notifications;

public final class FoodApp extends Application {
    private ApiClient client;
    public final MutableLiveData<Long> changes=new MutableLiveData<>(0L);
    private long revision;
    @Override public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(getSharedPreferences("appearance",MODE_PRIVATE).getInt("theme",AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        client=new ApiClient(this); Notifications.channels(this);
    }
    public ApiClient client() { return client; }
    public void changed() { changes.setValue(++revision); }
}
