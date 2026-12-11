package vn.foodmanagement.app;

import vn.foodmanagement.app.LoginActivity;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import vn.foodmanagement.app.FoodApp;
import vn.foodmanagement.app.RetrofitClient;

public abstract class SessionActivity extends AppCompatActivity {
    protected FoodApp app;
    protected RetrofitClient client;
    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state); app=(FoodApp)getApplication(); client=app.client();
        client.session.signedIn().observe(this,signed->{ if(!signed) { startActivity(new Intent(this,LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish(); } });
    }
}
