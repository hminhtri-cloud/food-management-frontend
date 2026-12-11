package vn.foodmanagement.app;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.MutableLiveData;
import vn.foodmanagement.app.RetrofitClient;
import vn.foodmanagement.app.Notifications;

public final class FoodApp extends Application {
    private RetrofitClient client;
    public final MutableLiveData<Long> changes=new MutableLiveData<>(0L);
    private long revision;
    @Override public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(getSharedPreferences("appearance",MODE_PRIVATE).getInt("theme",AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        client=new RetrofitClient(this); Notifications.channels(this);
    }
    public RetrofitClient client() { return client; }
    public void changed() { changes.setValue(++revision); }
}
