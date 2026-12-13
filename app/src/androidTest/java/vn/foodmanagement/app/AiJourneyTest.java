package vn.foodmanagement.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileOutputStream;
import java.util.UUID;
import java.util.List;
import org.hamcrest.Matcher;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import retrofit2.Call;
import retrofit2.Response;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

/** Real emulator, HTTP backend and PostgreSQL; provider transport alone is stubbed. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion=26)
public class AiJourneyTest {
    @org.junit.Rule public org.junit.rules.TestName testName=new org.junit.rules.TestName();
    private FoodApp app;
    private ApiService api;
    private Instrumentation instrumentation;
    private Bundle args;
    private static final String REPLY="Bếp\nGợi ý kiểm thử: hãy kiểm tra dị ứng. Tôi chỉ tư vấn, chưa thay đổi tủ lạnh.";
    private JsonObject body(String... pairs){
        JsonObject result=new JsonObject();
        for(int i=0;i<pairs.length;i+=2)result.addProperty(pairs[i],pairs[i+1]);
        return result;
    }
    private <T>T ok(Call<T> call)throws Exception{
        Response<T> response=call.execute();
        assertTrue(RetrofitClient.message(response),response.isSuccessful());
        assertNotNull(response.body());return response.body();
    }
    @Before public void setup()throws Exception{
        instrumentation=InstrumentationRegistry.getInstrumentation();args=InstrumentationRegistry.getArguments();
        Assume.assumeTrue("Run tools/integration.py against the disposable local backend","1".equals(args.getString("e2e")));
        app=ApplicationProvider.getApplicationContext();
        String email=args.getString("namespace")+"-ai-"+testName.getMethodName()+"@example.com",password=args.getString("password");
        Auth auth=ok(app.client().publicApi(false).login(body("identifier",email,"password",password)));
        instrumentation.runOnMainSync(()->app.client().session.login(auth,false));
        api=app.client().api();assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void directoryHasVisibleEntryPointsForAllThreeAiFeatures()throws Exception{
        try(ActivityScenario<FeatureDirectoryActivity> scenario=ActivityScenario.launch(FeatureDirectoryActivity.class)){
            for(String text:new String[]{"Mở Scan nguyên liệu","Mở Scan hóa đơn","Mở Chat với AI"}){
                onView(isRoot()).perform(reveal(text));onView(withText(text)).check(matches(isDisplayed()));
            }
            onView(withText("Mở Chat với AI")).perform(click());
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).check(matches(isDisplayed()));
        }
    }
    @Test public void chatConsentRotationAndClearDoNotWriteStock()throws Exception{
        try(ActivityScenario<AiChatActivity> scenario=ActivityScenario.launch(AiChatActivity.class)){
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).perform(replaceText("Gợi ý bữa tối"),closeSoftKeyboard());
            onView(withText("Gửi")).perform(click());
            onView(withText("Gửi nội dung tới Gemini?")).check(matches(isDisplayed()));
            onView(withText("Hủy")).perform(click());
            scenario.onActivity(activity->assertTrue(new ViewModelProvider(activity).get(AiChatModel.class).history.isEmpty()));
            onView(withText("Gửi")).perform(click());onView(withText("Đồng ý")).perform(click());
            scenario.recreate();
            onView(isRoot()).perform(waitForText(REPLY));
            onView(withText(REPLY)).perform(scrollTo()).check(matches(isDisplayed()));
            scenario.recreate();
            scenario.onActivity(activity->assertEquals(2,new ViewModelProvider(activity).get(AiChatModel.class).history.size()));
            screenshot("ai-chat");
            onView(withContentDescription("More options")).perform(click());onView(withText("Xóa hội thoại")).perform(click());onView(withText("Xác nhận")).perform(click());
            scenario.recreate();
            scenario.onActivity(activity->assertTrue(new ViewModelProvider(activity).get(AiChatModel.class).history.isEmpty()));
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void receiptPickerRequiresReviewAndImportsOnlyOnceAcrossRecreation()throws Exception{
        File file=new File(app.getCacheDir(),"ai-camera/ui-receipt.png");assertTrue(file.getParentFile().isDirectory()||file.getParentFile().mkdirs());
        Bitmap image=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);image.eraseColor(android.graphics.Color.WHITE);
        try(FileOutputStream out=new FileOutputStream(file)){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}
        Uri uri=FileProvider.getUriForFile(app,app.getPackageName()+".files",file);
        Instrumentation.ActivityMonitor monitor=new Instrumentation.ActivityMonitor(){
            @Override public Instrumentation.ActivityResult onStartActivity(Intent intent){
                if(Intent.ACTION_OPEN_DOCUMENT.equals(intent.getAction())){
                    assertArrayEquals(new String[]{"image/jpeg","image/png","image/webp"},intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES));
                    return new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                }
                return null;
            }
        };
        instrumentation.addMonitor(monitor);
        try(ActivityScenario<ReceiptScanActivity> scenario=ActivityScenario.launch(ReceiptScanActivity.class)){
            onView(withText("Chọn ảnh")).perform(scrollTo(),click());onView(withText("Tiếp tục")).perform(click());
            onView(isRoot()).perform(waitForTag("ai-select:0"));
            onView(withTagValue(is("ai-select:0"))).perform(scrollTo()).check(matches(not(isChecked()))).perform(click());
            onView(withTagValue(is("ai-select:1"))).perform(scrollTo()).check(matches(not(isChecked())));
            onView(withTagValue(is("ai-select:1"))).check(matches(withText(containsString("cần chọn tên"))));
            assertTrue(ok(api.fridge(null,null)).values().isEmpty());
            onView(withTagValue(is("ai-edit:0"))).perform(scrollTo(),click());
            onView(withTagValue(is("ai-quantity:0"))).perform(replaceText("0.75"),closeSoftKeyboard());
            onView(withTagValue(is("ai-unit:0"))).perform(scrollTo(),replaceText("kg"),closeSoftKeyboard());
            onView(withContentDescription("Tăng hạn dùng một ngày")).perform(scrollTo(),click());
            onView(withText("Xong")).perform(click());
            scenario.recreate();
            onView(withTagValue(is("ai-select:0"))).perform(scrollTo()).check(matches(withText(containsString("0.75 kg"))));
            onView(withTagValue(is("ai-select:0"))).perform(scrollTo()).check(matches(isChecked()));
            screenshot("ai-receipt-review");
            onView(withText("Xác nhận thêm vào tủ")).perform(scrollTo(),click());
            onView(isRoot()).perform(waitForText("Đã lưu vào tủ"));
            onView(withText("Đã lưu vào tủ")).perform(scrollTo()).check(matches(not(isEnabled())));
            scenario.recreate();
            onView(withText("Đã lưu vào tủ")).perform(scrollTo()).check(matches(not(isEnabled())));
        }finally{instrumentation.removeMonitor(monitor);file.delete();}
        Page<Ingredient> fridge=ok(api.fridge(null,null));assertEquals(1,fridge.values().size());
        assertEquals(0.75,fridge.values().get(0).quantity,0);assertEquals("kg",fridge.values().get(0).unit);
    }
    @Test public void receiptFiveRowsImportsOnlyTheTwoSelected()throws Exception{
        File file=new File(app.getCacheDir(),"ai-camera/ui-select-two.png");file.getParentFile().mkdirs();
        Bitmap image=Bitmap.createBitmap(80,80,Bitmap.Config.ARGB_8888);
        try(FileOutputStream out=new FileOutputStream(file)){image.compress(Bitmap.CompressFormat.PNG,100,out);}finally{image.recycle();}
        Uri uri=FileProvider.getUriForFile(app,app.getPackageName()+".files",file);
        Instrumentation.ActivityMonitor monitor=new Instrumentation.ActivityMonitor(){@Override public Instrumentation.ActivityResult onStartActivity(Intent intent){
            return Intent.ACTION_OPEN_DOCUMENT.equals(intent.getAction())?new Instrumentation.ActivityResult(Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)):null;
        }};instrumentation.addMonitor(monitor);
        try(ActivityScenario<ReceiptScanActivity> scenario=ActivityScenario.launch(ReceiptScanActivity.class)){
            onView(withText("Chọn ảnh")).perform(scrollTo(),click());onView(withText("Tiếp tục")).perform(click());onView(isRoot()).perform(waitForTag("ai-select:4"));
            for(int index=0;index<5;index++)onView(withTagValue(is("ai-select:"+index))).perform(scrollTo()).check(matches(not(isChecked())));
            onView(withTagValue(is("ai-select:0"))).perform(scrollTo(),click());onView(withTagValue(is("ai-select:2"))).perform(scrollTo(),click());
            scenario.recreate();onView(isRoot()).perform(waitForText("Chọn để thêm · 2/5"));screenshot("receipt-only-two-of-five");
            onView(withText("Xác nhận thêm vào tủ")).perform(scrollTo(),click());onView(isRoot()).perform(waitForText("Đã lưu vào tủ"));
            List<Ingredient> stock=ok(api.fridge(null,null)).values();assertEquals(2,stock.size());assertTrue(stock.stream().anyMatch(i->"Cam".equals(i.name)));assertFalse(stock.stream().anyMatch(i->"Chuối".equals(i.name)||"Dứa".equals(i.name)));
        }finally{instrumentation.removeMonitor(monitor);file.delete();}
    }
    @Test public void realSystemCameraReturnsPhotoForReviewAndDoesNotAutoImport()throws Exception{
        try(ActivityScenario<IngredientRecognitionActivity> scenario=ActivityScenario.launch(IngredientRecognitionActivity.class)){
            onView(withText("Chụp ảnh")).perform(scrollTo(),click());onView(withText("Tiếp tục")).perform(click());
            UiDevice device=UiDevice.getInstance(instrumentation);
            UiObject2 shutter=null;
            long until=SystemClock.uptimeMillis()+20000;
            while(SystemClock.uptimeMillis()<until&&shutter==null){
                for(String id:new String[]{"permission_allow_foreground_only_button","permission_allow_one_time_button","permission_allow_button"}){
                    UiObject2 allow=device.findObject(By.res("com.android.permissioncontroller",id));if(allow!=null)allow.click();
                }
                shutter=device.findObject(By.res("com.android.camera2","shutter_button"));
                if(shutter==null)shutter=device.findObject(By.desc("Shutter"));
                if(shutter==null)SystemClock.sleep(250);
            }
            if(shutter==null){dumpCamera(device);fail("System Camera shutter was not reachable");}
            shutter.click();
            UiObject2 done=null;until=SystemClock.uptimeMillis()+15000;
            while(SystemClock.uptimeMillis()<until&&done==null){
                for(String id:new String[]{"done_button","btn_done","review_done","photo_review_done"}){
                    done=device.findObject(By.res("com.android.camera2",id));if(done!=null)break;
                }
                if(done==null)done=device.findObject(By.desc("Done"));
                if(done==null)done=device.findObject(By.text("Done"));
                if(done==null)SystemClock.sleep(250);
            }
            if(done==null){dumpCamera(device);fail("System Camera result confirmation was not reachable");}
            done.click();
            onView(isRoot()).perform(waitForTag("ai-select:0"));
            onView(withTagValue(is("ai-select:0"))).perform(scrollTo()).check(matches(withText(containsString("chưa rõ lượng"))));
            onView(withTagValue(is("ai-select:0"))).perform(click());
            onView(withText("Xác nhận thêm vào tủ")).perform(scrollTo(),click());
            onView(isRoot()).perform(waitForText("Vui lòng nhập số lượng"));
            onView(withText("Vui lòng nhập số lượng")).perform(scrollTo()).check(matches(isDisplayed()));
            screenshot("ai-camera-review");
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void providerErrorKeepsDraftAndCanBeRetriedWithoutStockChanges()throws Exception{
        try(ActivityScenario<AiChatActivity> scenario=ActivityScenario.launch(AiChatActivity.class)){
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).perform(replaceText("E2E_PROVIDER_ERROR"),closeSoftKeyboard());
            onView(withText("Gửi")).perform(click());onView(withText("Đồng ý")).perform(click());
            onView(isRoot()).perform(waitForText("Dịch vụ AI không sẵn sàng"));
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).check(matches(withText("E2E_PROVIDER_ERROR")));
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).perform(replaceText("Thử lại câu hỏi"),closeSoftKeyboard());
            onView(withText("Gửi")).perform(click());
            onView(isRoot()).perform(waitForText(REPLY));
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    private static View find(View view,java.util.function.Predicate<View> match){
        if(match.test(view))return view;
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++){
            View found=find(((ViewGroup)view).getChildAt(i),match);if(found!=null)return found;
        }
        return null;
    }
    private static androidx.test.espresso.ViewAction waitForText(String text){return waitFor(view->view instanceof android.widget.TextView&&text.equals(((android.widget.TextView)view).getText().toString()));}
    private static androidx.test.espresso.ViewAction waitForTag(String tag){return waitFor(view->tag.equals(view.getTag()));}
    private static androidx.test.espresso.ViewAction waitFor(java.util.function.Predicate<View> match){
        return new androidx.test.espresso.ViewAction(){
            public Matcher<View> getConstraints(){return isRoot();}
            public String getDescription(){return "Wait for the AI screen state";}
            public void perform(androidx.test.espresso.UiController controller,View root){
                long until=SystemClock.uptimeMillis()+15000;
                do{if(find(root,match)!=null)return;controller.loopMainThreadForAtLeast(50);}while(SystemClock.uptimeMillis()<until);
                throw new AssertionError("AI screen did not reach the expected state");
            }
        };
    }
    private static androidx.test.espresso.ViewAction reveal(String text){
        return new androidx.test.espresso.ViewAction(){
            public Matcher<View> getConstraints(){return isRoot();}
            public String getDescription(){return "Reveal AI directory entry";}
            public void perform(androidx.test.espresso.UiController controller,View root){
                for(int i=0;i<40;i++){
                    View found=find(root,view->view instanceof android.widget.TextView&&text.equals(((android.widget.TextView)view).getText().toString())&&isCompletelyDisplayed().matches(view));
                    if(found!=null)return;
                    View list=find(root,view->view instanceof androidx.recyclerview.widget.RecyclerView);
                    assertNotNull(list);((androidx.recyclerview.widget.RecyclerView)list).scrollBy(0,240);controller.loopMainThreadForAtLeast(100);
                }
                throw new AssertionError("AI directory entry is unreachable: "+text);
            }
        };
    }
    private void dumpCamera(UiDevice device)throws Exception{
        File dir=app.getExternalFilesDir("screenshots");assertNotNull(dir);dir.mkdirs();
        device.dumpWindowHierarchy(new File(dir,"ai-camera-window.xml"));screenshot("ai-camera-failure");
    }
    private void screenshot(String name)throws Exception{
        instrumentation.waitForIdleSync();
        Bitmap image=instrumentation.getUiAutomation().takeScreenshot();assertNotNull(image);
        File dir=app.getExternalFilesDir("screenshots");assertNotNull(dir);dir.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}
        finally{image.recycle();}
    }
}
