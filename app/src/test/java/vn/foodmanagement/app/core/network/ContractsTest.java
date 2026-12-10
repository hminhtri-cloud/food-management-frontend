package vn.foodmanagement.app.core.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;
import static vn.foodmanagement.app.core.model.Models.*;

public class ContractsTest {
    private final Gson gson=new Gson();
    @Test public void fridgeMappingUsesBackendNamesAndNullableExpiry(){Page<Ingredient> page=gson.fromJson("{\"ingredients\":[{\"id\":18,\"ingredient_id\":5,\"name\":\"Thịt gà\",\"quantity\":\"0.50\",\"unit\":\"kg\",\"expires_at\":null,\"category_name\":\"Thịt\",\"expiry_status\":\"NO_EXPIRY\"}]}",new TypeToken<Page<Ingredient>>(){}.getType());Ingredient item=page.values().get(0);assertEquals(18,item.id);assertEquals(5,item.ingredientKey());assertEquals(0.5,item.quantity,0);assertNull(item.expiresAt);assertEquals("kg",item.unit);assertEquals("Thịt",item.categoryName);}
    @Test public void emptyListIsDifferentFromMissingContract(){Page<Recipe> empty=gson.fromJson("{\"recipes\":[]}",new TypeToken<Page<Recipe>>(){}.getType());assertTrue(empty.hasList());assertTrue(empty.values().isEmpty());assertFalse(new Page<>().hasList());}
    @Test public void recipeDoesNotFabricateMatchOrAvailability(){Envelope envelope=gson.fromJson("{\"recipe\":{\"id\":71,\"name\":\"Món\",\"matchPercentage\":0,\"canCook\":false,\"ingredients\":[{\"id\":3,\"quantity\":500,\"unit\":\"g\",\"available\":false,\"quantitySufficient\":false}]}}",Envelope.class);assertEquals(71,envelope.recipe.id);assertEquals(0,envelope.recipe.matchPercentage);assertFalse(envelope.recipe.canCook);assertFalse(envelope.recipe.ingredients.get(0).available);}
    @Test public void adminRecipeIngredientIdsAreNotFridgeIds(){Ingredient ingredient=gson.fromJson("{\"ingredientId\":25,\"name\":\"Tôm\",\"quantity\":2,\"unit\":\"g\"}",Ingredient.class);assertEquals(25,ingredient.ingredientKey());}
    @Test public void adminCategoryResourceKeyIsMappedExplicitly(){Page<Named> page=gson.fromJson("{\"ingredient-categories\":[{\"id\":9,\"name\":\"Rau\"}]}",new TypeToken<Page<Named>>(){}.getType());assertTrue(page.hasList());assertEquals(9,page.values().get(0).id);}
    @Test public void requestSendsNumericQuantityCorrectExpiryAndActualId()throws Exception{try(MockWebServer server=new MockWebServer()){server.enqueue(new MockResponse().setBody("{\"message\":\"ok\"}"));Api api=new Retrofit.Builder().baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create(ApiClient.json())).build().create(Api.class);JsonObject body=new JsonObject();body.addProperty("quantity",0.5);body.addProperty("unit","kg");body.add("expiresAt",com.google.gson.JsonNull.INSTANCE);api.editFridge(42,body).execute();RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);assertNotNull(request);assertEquals("/api/fridge/42",request.getPath());JsonObject json=gson.fromJson(request.getBody().readUtf8(),JsonObject.class);assertTrue(json.get("quantity").getAsJsonPrimitive().isNumber());assertTrue(json.get("expiresAt").isJsonNull());assertFalse(json.has("expiryDate"));}}
    @Test public void cookingKeepsIdempotencyKeyAndRecipeId()throws Exception{try(MockWebServer server=new MockWebServer()){server.enqueue(new MockResponse().setBody("{\"session\":{\"id\":9}}"));Api api=new Retrofit.Builder().baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);JsonObject body=new JsonObject();body.addProperty("recipeId",71);body.addProperty("servings",2);api.cook("same-key-for-retry",body).execute();RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);assertEquals("same-key-for-retry",request.getHeader("Idempotency-Key"));assertEquals(71,gson.fromJson(request.getBody().readUtf8(),JsonObject.class).get("recipeId").getAsInt());}}
    @Test public void regionIdsAndCanCookAreRealQueryValues()throws Exception{try(MockWebServer server=new MockWebServer()){server.enqueue(new MockResponse().setBody("{\"recipes\":[]}"));Api api=new Retrofit.Builder().baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create()).build().create(Api.class);api.recommendations("gà","4,19",3,true,2,20).execute();RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);assertEquals("4,19",request.getRequestUrl().queryParameter("regionIds"));assertEquals("3",request.getRequestUrl().queryParameter("servings"));assertEquals("true",request.getRequestUrl().queryParameter("canCook"));assertEquals("2",request.getRequestUrl().queryParameter("page"));}}
}
