package vn.foodmanagement.app;

import android.content.Context;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.foodmanagement.app.SessionStore;
import vn.foodmanagement.app.LoginActivity;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SessionAndLoginTest {
    private FoodApp app;
    @Before public void setup(){app=ApplicationProvider.getApplicationContext();app.client().session.clear();}
    @Test public void vaultIsEncryptedAndCanBeReopened(){Auth auth=new Auth();auth.accessToken="secret-access-marker";auth.refreshToken="secret-refresh-marker";auth.user=new User();auth.user.fullName="Test";app.client().session.login(auth,false);
        String sealed=app.getSharedPreferences("session_vault",Context.MODE_PRIVATE).getString("sealed","");assertFalse(sealed.contains(auth.accessToken));assertFalse(sealed.contains(auth.refreshToken));assertEquals(auth.accessToken,new SessionStore(app).access());app.client().session.clear();}
    @Test public void emptyLoginShowsValidationWithoutCallingServer(){try(ActivityScenario<LoginActivity> scenario=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.auth_submit)).perform(scrollTo(),click());onView(withText(containsString("Vui lòng nhập"))).check(matches(isDisplayed()));}}
    @Test public void identifierSurvivesRecreationWithoutSavingPasswordToPreferences(){try(ActivityScenario<LoginActivity> scenario=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.auth_identifier)).perform(typeText("test@example.com"),closeSoftKeyboard());scenario.recreate();onView(withId(R.id.auth_identifier)).check(matches(withText("test@example.com")));assertFalse(app.getSharedPreferences("session_vault",0).contains("saved_password"));}}
    @Test public void registerOpensItsOwnActivityAndBackReturnsToLogin(){
        android.app.Instrumentation instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.app.Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(RegisterActivity.class.getName(),null,false);
        try(ActivityScenario<LoginActivity> scenario=ActivityScenario.launch(LoginActivity.class)){
            onView(withText("Chưa có tài khoản? Đăng ký")).perform(scrollTo(),click());
            assertNotNull(monitor.waitForActivityWithTimeout(5000));
            onView(withHint("Họ và tên")).check(matches(isDisplayed()));
            androidx.test.espresso.Espresso.pressBack();
            onView(withId(R.id.auth_identifier)).check(matches(isDisplayed()));
        }finally{instrumentation.removeMonitor(monitor);}
    }
    @Test public void forgotPasswordOpensItsOwnActivityAndKeepsIdentifier(){
        android.app.Instrumentation instrumentation=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        android.app.Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(ForgotPasswordActivity.class.getName(),null,false);
        try(ActivityScenario<LoginActivity> scenario=ActivityScenario.launch(LoginActivity.class)){
            onView(withId(R.id.auth_identifier)).perform(typeText("test@example.com"),closeSoftKeyboard());
            onView(withText("Quên mật khẩu")).perform(scrollTo(),click());
            assertNotNull(monitor.waitForActivityWithTimeout(5000));
            onView(withId(R.id.auth_identifier)).check(matches(withText("test@example.com")));
            androidx.test.espresso.Espresso.pressBack();
            onView(withId(R.id.auth_identifier)).check(matches(withText("test@example.com")));
        }finally{instrumentation.removeMonitor(monitor);}
    }
}
