package vn.foodmanagement.app;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.Gson;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class AiContractsTest {
    @Test public void matchedDraftDefaultsUnitWithoutInventingQuantity(){
        RecognitionItem item=new Gson().fromJson("{\"ingredientId\":1,\"defaultUnit\":\"kg\",\"quantity\":null}",RecognitionItem.class);
        AiScanModel.Draft draft=new AiScanModel.Draft(item);
        assertFalse(draft.selected);assertEquals("",draft.quantity);assertEquals("kg",draft.effectiveUnit());
        draft.unit="  ";assertEquals("kg",draft.effectiveUnit());
        draft.unit=" g ";assertEquals("g",draft.effectiveUnit());
    }
    @Test public void unmatchedDraftStaysUnselectedAndMissingCatalogUnitFallsBackToGrams(){
        RecognitionItem item=new Gson().fromJson("{\"ingredientId\":null,\"quantity\":3,\"unit\":\"quả\"}",RecognitionItem.class);
        AiScanModel.Draft draft=new AiScanModel.Draft(item);
        assertFalse(draft.selected);assertEquals("3",draft.quantity);assertEquals("quả",draft.effectiveUnit());
        draft.unit="";assertEquals("g",draft.effectiveUnit());assertEquals("3",draft.quantity);
    }
    private ApiService api(MockWebServer server){
        return new Retrofit.Builder().baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);
    }
    @Test public void receiptUploadUsesCorrectUserRouteAndMultipartField()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.enqueue(new MockResponse().setBody("{\"recognition\":{\"items\":[],\"requiresConfirmation\":true}}"));
            RecognitionEnvelope result=api(server).scanReceipt(MultipartBody.Part.createFormData("image","receipt.jpg",
                RequestBody.create(new byte[]{1,2,3},MediaType.get("image/jpeg")))).execute().body();
            RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);
            assertEquals("/api/ai/scan-receipt",request.getPath());assertEquals("POST",request.getMethod());
            assertTrue(request.getBody().readUtf8().contains("name=\"image\""));assertTrue(result.recognition.requiresConfirmation);
        }
    }
    @Test public void chatSendsBoundedHistoryAndReadsAdvisoryReply()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.enqueue(new MockResponse().setBody("{\"chat\":{\"reply\":\"Kiểm tra dị ứng\",\"advisoryOnly\":true}}"));
            JsonObject body=new JsonObject();body.addProperty("message","Nấu gì?");body.add("history",new JsonArray());
            ChatEnvelope result=api(server).chat(body).execute().body();
            RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);
            assertEquals("/api/ai/chat",request.getPath());assertEquals("Kiểm tra dị ứng",result.chat.reply);assertTrue(result.chat.advisoryOnly);
        }
    }
    @Test public void importCarriesSameKeyAndKeepsNullableAmountsAsUnconfirmed()throws Exception{
        RecognitionEnvelope scan=new Gson().fromJson("{\"recognition\":{\"items\":[{\"detectedName\":\"Rau\",\"ingredientId\":null,\"quantity\":null}]}}",RecognitionEnvelope.class);
        assertNull(scan.recognition.items.get(0).ingredientId);assertNull(scan.recognition.items.get(0).quantity);
        try(MockWebServer server=new MockWebServer()){
            server.enqueue(new MockResponse().setBody("{\"message\":\"ok\"}"));
            JsonObject body=new JsonObject();body.add("items",new JsonArray());api(server).importIngredients("retry-key",body).execute();
            RecordedRequest request=server.takeRequest(2,TimeUnit.SECONDS);
            assertEquals("/api/ai/import",request.getPath());assertEquals("retry-key",request.getHeader("Idempotency-Key"));
        }
    }
    @Test public void missingRouteExplainsBackendMismatchButMissingRecordDoesNot(){
        retrofit2.Response<Object> missingRoute=retrofit2.Response.error(404,
            okhttp3.ResponseBody.create("{\"message\":\"API không tồn tại trên cổng user\"}",MediaType.get("application/json")));
        assertTrue(RetrofitClient.message(missingRoute).contains("triển khai"));
        retrofit2.Response<Object> missingRecord=retrofit2.Response.error(404,
            okhttp3.ResponseBody.create("{\"message\":\"Không tìm thấy món\"}",MediaType.get("application/json")));
        assertEquals("Không tìm thấy món",RetrofitClient.message(missingRecord));
    }
}
