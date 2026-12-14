package vn.foodmanagement.app;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.util.List;
import org.hamcrest.Matcher;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestName;
import org.junit.runner.RunWith;
import retrofit2.Call;
import retrofit2.Response;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SimpleExperienceTest {
    @Rule public TestName name=new TestName();
    private FoodApp app;private ApiService api;private Bundle args;private Instrumentation instrumentation;
    private JsonObject body(Object...pairs){JsonObject value=new JsonObject();for(int i=0;i<pairs.length;i+=2){Object item=pairs[i+1];if(item instanceof Number)value.addProperty((String)pairs[i],(Number)item);else value.addProperty((String)pairs[i],String.valueOf(item));}return value;}
    private <T>T ok(Call<T> call)throws Exception{Response<T> response=call.execute();assertTrue(RetrofitClient.message(response),response.isSuccessful());assertNotNull(response.body());return response.body();}
    @Before public void setup()throws Exception{
        args=InstrumentationRegistry.getArguments();Assume.assumeTrue("1".equals(args.getString("e2e")));
        instrumentation=InstrumentationRegistry.getInstrumentation();app=ApplicationProvider.getApplicationContext();
        Auth auth=ok(app.client().publicApi(false).login(body("identifier",args.getString("namespace")+"-simple-"+name.getMethodName()+"@example.com","password",args.getString("password"))));
        instrumentation.runOnMainSync(()->app.client().session.login(auth,false));api=app.client().api();
    }
    @Test public void compactFridgeHasFortyRowsCategoriesAndOneRemoval()throws Exception{
        List<Ingredient> all=ok(api.ingredients(null)).values(),catalog=new java.util.ArrayList<>();
        all.stream().filter(i->"FRUIT".equals(i.displayGroup)).limit(12).forEach(catalog::add);
        all.stream().filter(i->"VEGETABLE".equals(i.displayGroup)).limit(28).forEach(catalog::add);
        assertEquals(40,catalog.size());
        for(Ingredient item:catalog)ok(api.addFridge(body("ingredientId",item.id,"quantity",1)));
        try(ActivityScenario<FridgeActivity> scenario=ActivityScenario.launch(FridgeActivity.class)){
            waitAdapterCount(scenario,40);
            final int[] count={0},height={0};scenario.onActivity(activity->{androidx.recyclerview.widget.RecyclerView list=activity.findViewById(R.id.rvItems);count[0]=list.getAdapter().getItemCount();height[0]=list.getChildAt(0).getHeight();});
            assertEquals(40,count[0]);assertTrue("Compact rows, not tall information cards",height[0]<=Ui.dp(app,110));
            onView(withContentDescription("Hỏi Bếp — trợ lý AI")).check(matches(isDisplayed()));screenshot("simple-fridge-40");
            onView(withText("Trái cây")).perform(click());
            waitAdapterCount(scenario,12);
            final String[] firstFruit={null};scenario.onActivity(activity->{View list=activity.findViewById(R.id.rvItems);for(Ingredient item:catalog){if("FRUIT".equals(item.displayGroup)&&find(list,withText(item.name))!=null){firstFruit[0]=item.name;break;}}});assertNotNull("A fruit row is visible",firstFruit[0]);
            String fruit=firstFruit[0];
            onView(isRoot()).perform(waitFor(withText(fruit)));onView(withText(fruit)).perform(click());
            onView(withText("Không còn trong tủ")).perform(click());onView(withText("Đã dùng")).perform(click());
            waitAdapterCount(scenario,11);
            assertEquals(39,ok(api.fridge(null,null)).values().size());
            scenario.recreate();waitAdapterCount(scenario,11);screenshot("simple-fridge-fruit");
        }
    }
    @Test public void petOpensChatAndCameraIsTheDefaultAddAction()throws Exception{
        try(ActivityScenario<FridgeActivity> scenario=ActivityScenario.launch(FridgeActivity.class)){
            onView(withContentDescription("Hỏi Bếp — trợ lý AI")).perform(click());
            onView(withHint("Hỏi về món ăn, nguyên liệu, bảo quản…")).check(matches(isDisplayed()));
            androidx.test.espresso.Espresso.pressBack();
            onView(withContentDescription("Thêm")).perform(click());
            onView(withText("Gửi ảnh để phân tích?")).check(matches(isDisplayed()));
            Instrumentation.ActivityMonitor camera=new Instrumentation.ActivityMonitor(){
                @Override public Instrumentation.ActivityResult onStartActivity(Intent intent){
                    if("android.media.action.IMAGE_CAPTURE".equals(intent.getAction()))return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);
                    return null;
                }
            };instrumentation.addMonitor(camera);
            try{onView(withText("Tiếp tục")).perform(click());instrumentation.waitForIdleSync();assertTrue("Camera intent was launched from add",camera.getHits()>0);}
            finally{instrumentation.removeMonitor(camera);}
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void randomWeekShowsShoppingAfterConfirmation()throws Exception{
        try(ActivityScenario<RandomPlanActivity> scenario=ActivityScenario.launch(RandomPlanActivity.class)){
            onView(withText("Gợi ý thực đơn")).perform(scrollTo(),click());
            onView(isRoot()).perform(waitFor(withText("Thực đơn gợi ý")));
            assertTrue(ok(api.plans(LocalDate.now().toString(),LocalDate.now().plusDays(6).toString(),1,100)).values().isEmpty());
            scenario.recreate();onView(withText("Thực đơn gợi ý")).perform(scrollTo()).check(matches(isDisplayed()));screenshot("simple-random-preview");
            onView(withText("Dùng thực đơn này & xem đồ cần mua")).perform(scrollTo(),click());
            assertTrue("Shopping opens after successful confirmation",androidx.test.uiautomator.UiDevice.getInstance(instrumentation).wait(androidx.test.uiautomator.Until.hasObject(androidx.test.uiautomator.By.text("Danh sách mua sắm")),20000));
            onView(withText("Danh sách mua sắm")).check(matches(isDisplayed()));
            assertTrue(ok(api.plans(LocalDate.now().toString(),LocalDate.now().plusDays(6).toString(),1,100)).values().size()>=14);
            onView(withText("Đã mua đủ — thêm vào tủ")).check(matches(isDisplayed()));screenshot("simple-week-shopping");
        }
    }
    @Test public void boughtEverythingMovesTheSnapshotOnlyOnce()throws Exception{
        long ingredient=Long.parseLong(args.getString("ingredientId"));
        ok(api.addShopping(body("ingredientId",ingredient,"quantity",0.75,"unit","kg")));
        try(ActivityScenario<ShoppingListActivity> scenario=ActivityScenario.launch(ShoppingListActivity.class)){
            onView(withText("Đã mua đủ — thêm vào tủ")).perform(click());
            onView(isRoot()).perform(waitFor(withText("Thêm 1 mục vào tủ?")));
            assertTrue(ok(api.fridge(null,null)).values().isEmpty());
            onView(withText("Đã mua đủ")).perform(click());
            onView(isRoot()).perform(waitFor(withText("Danh sách mua sắm")));
            boolean moved=false;for(int i=0;i<50&&!moved;i++){moved=ok(api.fridge(null,null)).values().size()==1;if(!moved)SystemClock.sleep(100);}
            assertTrue(moved);assertEquals(0.75,ok(api.fridge(null,null)).values().get(0).quantity,0);
            onView(withText("Đã mua đủ — thêm vào tủ")).perform(click());
            onView(isRoot()).perform(waitFor(withText("Đã đủ đồ")));
            assertEquals(1,ok(api.fridge(null,null)).values().size());screenshot("simple-bought-all");
        }
    }
    @Test public void vietnameseNameSurvivesRegistrationRecreation()throws Exception{
        instrumentation.runOnMainSync(()->app.client().session.clear());
        try(ActivityScenario<RegisterActivity> scenario=ActivityScenario.launch(RegisterActivity.class)){
            onView(withId(R.id.auth_name)).perform(replaceText("Huỳnh Minh Trí"),closeSoftKeyboard());
            scenario.recreate();onView(withId(R.id.auth_name)).check(matches(withText("Huỳnh Minh Trí")));
            scenario.onActivity(activity->{android.widget.EditText field=activity.findViewById(R.id.auth_name);assertEquals(android.text.InputType.TYPE_TEXT_VARIATION_PERSON_NAME,field.getInputType()&android.text.InputType.TYPE_MASK_VARIATION);});
            screenshot("simple-register-vietnamese");
        }
    }
    @Test public void chatHistorySurvivesCloseAndIsAccountScoped()throws Exception{
        long user=app.client().session.userId();ChatHistoryStore store=new ChatHistoryStore(app,user);
        store.save(java.util.Arrays.asList(new AiChatModel.Message("user","Nấu canh gì tối nay?"),new AiChatModel.Message("assistant","Anh thử canh bí nhé.")));
        assertFalse(app.getSharedPreferences("chat_history_v1",0).getAll().toString().contains("Nấu canh gì"));
        assertTrue(new ChatHistoryStore(app,user+100000).load().isEmpty());
        for(int i=0;i<2;i++)try(ActivityScenario<AiChatActivity> scenario=ActivityScenario.launch(AiChatActivity.class)){
            onView(withTagValue(is("chat-bubble:user"))).check(matches(withText("Anh\nNấu canh gì tối nay?")));
            onView(withTagValue(is("chat-bubble:assistant"))).check(matches(withText("Bếp\nAnh thử canh bí nhé.")));
            scenario.onActivity(activity->{
                android.view.View userBubble=activity.getWindow().getDecorView().findViewWithTag("chat-bubble:user");
                android.view.View aiBubble=activity.getWindow().getDecorView().findViewWithTag("chat-bubble:assistant");
                android.graphics.Rect userBounds=new android.graphics.Rect(),aiBounds=new android.graphics.Rect();
                assertTrue(userBubble.getGlobalVisibleRect(userBounds));
                assertTrue(aiBubble.getGlobalVisibleRect(aiBounds));
                assertTrue("User bubble must be to the right of AI bubble",userBounds.left>aiBounds.left&&userBounds.right>aiBounds.right);
                assertTrue("Reply must appear below the user message",aiBounds.top>=userBounds.bottom);
            });
            screenshot("chat-persistent-bubbles");
        }
        store.clear();assertTrue(store.load().isEmpty());
    }
    @Test public void shoppingCheckboxPersistsWithoutMovingStock()throws Exception{
        long ingredient=Long.parseLong(args.getString("ingredientId"));
        ok(api.addShopping(body("ingredientId",ingredient,"quantity",0.5,"unit","kg")));
        try(ActivityScenario<ShoppingListActivity> scenario=ActivityScenario.launch(ShoppingListActivity.class)){
            onView(isRoot()).perform(waitFor(withContentDescription("Đã lấy "+args.getString("ingredientName"))));
            onView(withContentDescription("Đã lấy "+args.getString("ingredientName"))).perform(click());
            onView(isRoot()).perform(waitFor(withText("0.5 kg · Đã mua")));
            scenario.recreate();onView(isRoot()).perform(waitFor(withText("0.5 kg · Đã mua")));
            onView(withContentDescription("Đã lấy "+args.getString("ingredientName"))).check(matches(isChecked()));
            screenshot("shopping-checkbox");
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void homeHasNoBackAndPlannerHeaderScrolls()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(activity->assertNull(((com.google.android.material.appbar.MaterialToolbar)activity.findViewById(R.id.toolbar)).getNavigationIcon()));
        }
        try(ActivityScenario<DayPlanActivity> scenario=ActivityScenario.launch(DayPlanActivity.class)){
            onView(isRoot()).perform(waitFor(withTagValue(is("save-day"))));
            SystemClock.sleep(700);
            scenario.onActivity(activity->{androidx.recyclerview.widget.RecyclerView list=(androidx.recyclerview.widget.RecyclerView)find(activity.findViewById(android.R.id.content),new org.hamcrest.TypeSafeMatcher<View>(){
                protected boolean matchesSafely(View view){return view instanceof androidx.recyclerview.widget.RecyclerView;}public void describeTo(org.hamcrest.Description d){d.appendText("planner list");}
            });assertNotNull(list);list.scrollBy(0,Ui.dp(app,900));});
            instrumentation.waitForIdleSync();screenshot("planner-filters-scrolled-away");
            onView(allOf(withHint("Tìm món để chọn nhiều món"),isDisplayed())).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
        }
    }
    @Test public void expiryStepperUsesDaysAndSavesDate()throws Exception{
        try(ActivityScenario<AddIngredientActivity> scenario=ActivityScenario.launch(AddIngredientActivity.class)){
            onView(isRoot()).perform(waitFor(withText("Chọn nguyên liệu từ danh mục")));
            onView(withText("Chọn nguyên liệu từ danh mục")).perform(scrollTo(),click());
            onView(withHint("Gõ tên để tìm")).perform(replaceText(args.getString("ingredientName")),closeSoftKeyboard());
            onView(isRoot()).perform(waitFor(withText(args.getString("ingredientName")+" · g")));onView(withText(args.getString("ingredientName")+" · g")).perform(click());
            onView(withId(R.id.form_quantity)).perform(scrollTo(),replaceText("100"),closeSoftKeyboard());
            onView(withContentDescription("Tăng hạn dùng một ngày")).perform(scrollTo(),click(),click());
            onView(withContentDescription("Giảm hạn dùng một ngày")).perform(scrollTo(),click());
            onView(withText("Còn 1 ngày")).check(matches(isDisplayed()));screenshot("expiry-day-stepper");
            onView(withText("Lưu thay đổi")).perform(scrollTo(),click());
            SystemClock.sleep(500);
        }
        List<Ingredient> stock=ok(api.fridge(null,null)).values();assertEquals(1,stock.size());assertEquals(java.time.LocalDate.now().plusDays(1).toString(),stock.get(0).expiresAt);
    }
    @Test public void cookingWithoutStockStillRecordsSession()throws Exception{
        Recipe recipe=ok(api.recipe(Long.parseLong(args.getString("recipeId")),1)).recipe;
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
        try(ActivityScenario<RecordCookingActivity> scenario=ActivityScenario.launch(new Intent(app,RecordCookingActivity.class).putExtra("value",new com.google.gson.Gson().toJson(recipe)))){
            onView(isRoot()).perform(waitFor(withHint("Số phần cơ sở")));screenshot("cook-with-missing-stock");
            onView(withText("Xác nhận đã nấu")).perform(scrollTo(),click());
            int count=0;for(int index=0;index<40&&count==0;index++){count=ok(api.history(null,1,100)).values().size();if(count==0)SystemClock.sleep(100);}
            assertEquals(1,count);
        }
        assertTrue(ok(api.fridge(null,null)).values().isEmpty());
    }
    @Test public void compactMealsAndWeekCalendar()throws Exception{
        try(ActivityScenario<MealsActivity> scenario=ActivityScenario.launch(MealsActivity.class)){
            onView(isRoot()).perform(waitFor(withTagValue(is("all"))));
            onView(withContentDescription("Chọn kiểu món")).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withContentDescription("Tìm kiếm")).check(matches(isDisplayed()));
            onView(allOf(withHint("Tìm theo tên"),isDisplayed())).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(allOf(withText("Tải thêm"),isDisplayed())).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withTagValue(is("all"))).check(matches(isAssignableFrom(com.google.android.material.checkbox.MaterialCheckBox.class)));
            screenshot("meals-compact-icon-search");
        }
        long recipeId=Long.parseLong(args.getString("recipeId"));LocalDate today=LocalDate.now(),other=today.with(java.time.DayOfWeek.MONDAY);if(other.equals(today))other=other.plusDays(1);
        ok(api.addPlan(body("recipeId",recipeId,"plannedDate",today.toString(),"meal","LUNCH","servings",2)));
        ok(api.addPlan(body("recipeId",recipeId,"plannedDate",other.toString(),"meal","DINNER","servings",1)));
        try(ActivityScenario<PlanweekActivity> scenario=ActivityScenario.launch(PlanweekActivity.class)){
            onView(isRoot()).perform(waitFor(withText("2 phần")));
            onView(withContentDescription("Chọn ngày "+other)).perform(click());
            onView(withText("1 phần")).check(matches(isDisplayed()));
            onView(allOf(withText("2 phần"),isDisplayed())).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withContentDescription("Tuần sau")).perform(click());
            onView(isRoot()).perform(waitFor(withContentDescription("Chọn ngày "+today.with(java.time.DayOfWeek.MONDAY).plusDays(7))));
            onView(withContentDescription("Tuần trước")).perform(click());
            onView(isRoot()).perform(waitFor(withText("1 phần")));
            screenshot("week-calendar-selected-day");
        }
    }
    @Test public void clearCurrentGroupPreservesMeatAndRequiresConfirmation()throws Exception{
        List<Ingredient> catalog=ok(api.ingredients(null)).values();
        Ingredient fruit=catalog.stream().filter(i->"FRUIT".equals(i.displayGroup)).findFirst().get(),meat=catalog.stream().filter(i->"MEAT".equals(i.displayGroup)).findFirst().get();
        ok(api.addFridge(body("ingredientId",fruit.id,"quantity",2)));ok(api.addFridge(body("ingredientId",meat.id,"quantity",3)));
        try(ActivityScenario<FridgeActivity> scenario=ActivityScenario.launch(FridgeActivity.class)){
            waitAdapterCount(scenario,2);onView(withText("Trái cây")).perform(click());waitAdapterCount(scenario,1);
            onView(withText("Dọn nhóm Trái cây")).perform(click());
            onView(withHint("Gõ XÓA để xác nhận")).perform(replaceText("XÓA"),closeSoftKeyboard());
            screenshot("clear-fruit-confirmation");onView(withText("Xóa các lô này")).perform(click());waitAdapterCount(scenario,0);
            List<Ingredient> left=ok(api.fridge(null,null)).values();assertEquals(1,left.size());assertEquals(meat.id,left.get(0).ingredientKey());assertEquals(3d,left.get(0).quantity,0);
        }
    }
    @Test public void recipeBackReturnsToMealsWithoutLocaleSelectors()throws Exception{
        Recipe r=ok(api.recipe(Long.parseLong(args.getString("recipeId")),1)).recipe;
        try(ActivityScenario<MealsActivity> scenario=ActivityScenario.launch(MealsActivity.class)){
            onView(withContentDescription("Tìm kiếm")).perform(click());
            onView(withId(androidx.appcompat.R.id.search_src_text)).perform(replaceText(r.name),closeSoftKeyboard());
            // The search is debounced; an old row can still be visible while
            // its adapter rejects taps during the incoming refresh.
            onView(isRoot()).perform(new androidx.test.espresso.ViewAction(){
                public Matcher<View> getConstraints(){return isRoot();}
                public String getDescription(){return "Allow search debounce to dispatch";}
                public void perform(androidx.test.espresso.UiController c,View root){c.loopMainThreadForAtLeast(600);}
            });
            Matcher<View> row=allOf(withText(r.name),isDescendantOfA(withId(R.id.rvItems)),isDisplayed());
            onView(isRoot()).perform(waitFor(row));onView(row).perform(click());
            onView(isRoot()).perform(waitFor(withText("Nguyên liệu")));onView(withContentDescription("Quay lại")).check(matches(isDisplayed()));screenshot("recipe-back");
            onView(withContentDescription("Quay lại")).perform(click());onView(isRoot()).perform(waitFor(row));
            onView(withContentDescription("Chọn kiểu món")).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
        }
    }
    private void waitAdapterCount(ActivityScenario<FridgeActivity> scenario,int count){
        int[] value={-1};for(int i=0;i<60&&value[0]!=count;i++){instrumentation.waitForIdleSync();scenario.onActivity(activity->value[0]=((androidx.recyclerview.widget.RecyclerView)activity.findViewById(R.id.rvItems)).getAdapter().getItemCount());if(value[0]!=count)SystemClock.sleep(100);}assertEquals(count,value[0]);
    }
    private static View find(View root,Matcher<View> matcher){if(matcher.matches(root))return root;if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++){View found=find(((ViewGroup)root).getChildAt(i),matcher);if(found!=null)return found;}return null;}
    private static androidx.test.espresso.ViewAction waitFor(Matcher<View> matcher){return new androidx.test.espresso.ViewAction(){
        public Matcher<View> getConstraints(){return isRoot();}public String getDescription(){return "Wait for simple experience screen";}
        public void perform(androidx.test.espresso.UiController controller,View root){long end=SystemClock.uptimeMillis()+20000;do{if(find(root,matcher)!=null)return;controller.loopMainThreadForAtLeast(50);}while(SystemClock.uptimeMillis()<end);throw new AssertionError("Screen state not reached: "+matcher);}
    };}
    private void screenshot(String name)throws Exception{instrumentation.waitForIdleSync();SystemClock.sleep(350);instrumentation.waitForIdleSync();Bitmap bitmap=instrumentation.getUiAutomation().takeScreenshot();assertNotNull(bitmap);File directory=app.getExternalFilesDir("screenshots");assertNotNull(directory);directory.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(directory,name+".png"))){bitmap.compress(Bitmap.CompressFormat.PNG,100,out); }finally{bitmap.recycle();}}
}
