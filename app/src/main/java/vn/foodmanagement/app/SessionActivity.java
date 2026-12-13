package vn.foodmanagement.app;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public abstract class SessionActivity extends AppCompatActivity {
  protected FoodApp app;
  protected RetrofitClient client;

  @Override
  protected void onCreate(@Nullable Bundle state) {
    super.onCreate(state);
    app = (FoodApp) getApplication();
    client = app.client();
    client
        .session
        .signedIn()
        .observe(
            this,
            signed -> {
              if (!signed) {
                startActivity(
                    new Intent(this, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                finish();
              }
            });
  }
  @Override protected void onPostCreate(@Nullable Bundle state){
    super.onPostCreate(state);
    if(client.session.loggedIn())AiPet.attach(this);
  }
}
