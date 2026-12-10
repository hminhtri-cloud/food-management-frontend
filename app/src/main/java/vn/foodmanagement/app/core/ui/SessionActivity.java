package vn.foodmanagement.app.core.ui;

import vn.foodmanagement.app.features.auth.AuthActivity;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import vn.foodmanagement.app.FoodApp;
import vn.foodmanagement.app.core.network.ApiClient;

public abstract class SessionActivity extends AppCompatActivity {
    protected FoodApp app;
    protected ApiClient client;
    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state); app=(FoodApp)getApplication(); client=app.client();
        client.session.signedIn().observe(this,signed->{ if(!signed) { startActivity(new Intent(this,AuthActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish(); } });
    }
}
