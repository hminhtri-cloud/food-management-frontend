package vn.foodmanagement.app;

import vn.foodmanagement.app.Credentials;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class RefreshAuthenticatorTest {
    static class Memory implements Credentials {
        String access="old",refresh="opaque";
        public synchronized String access(){return access;}
        public synchronized String refresh(){return refresh;}
        public synchronized boolean replaceAccess(String expected,String value){if(!expected.equals(refresh))return false;access=value;return true;}
        public synchronized void expireIf(String expected){if(expected.equals(refresh)){access=null;refresh=null;}}
    }
    private ApiService service(MockWebServer server,OkHttpClient client){return new Retrofit.Builder().baseUrl(server.url("/")).client(client).addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);}
    private ApiService secured(MockWebServer server,Memory memory){ApiService plain=service(server,new OkHttpClient());OkHttpClient client=new OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor(chain->chain.proceed(chain.request().newBuilder().header("Authorization","Bearer "+memory.access()).tag(RefreshAuthenticator.AuthTag.class,new RefreshAuthenticator.AuthTag(memory.refresh())).build())).authenticator(new RefreshAuthenticator(memory,plain)).build();return service(server,client);}
    @Test public void concurrentExpiredRequestsRefreshOnlyOnce()throws Exception{try(MockWebServer server=new MockWebServer()){Memory memory=new Memory();AtomicInteger refreshes=new AtomicInteger();server.setDispatcher(new Dispatcher(){@Override public MockResponse dispatch(RecordedRequest request){if(request.getPath().contains("/refresh")){refreshes.incrementAndGet();return new MockResponse().setBody("{\"accessToken\":\"fresh\"}");}return"Bearer fresh".equals(request.getHeader("Authorization"))?new MockResponse().setBody("{\"ingredients\":[]}"):new MockResponse().setResponseCode(401).setBody("{\"message\":\"Token đã hết hạn\"}");}});ApiService api=secured(server,memory);ExecutorService executor=Executors.newFixedThreadPool(2);try{Future<Integer>a=executor.submit(()->api.fridge(null,null).execute().code());Future<Integer>b=executor.submit(()->api.fridge(null,null).execute().code());assertEquals(200,(int)a.get(5,TimeUnit.SECONDS));assertEquals(200,(int)b.get(5,TimeUnit.SECONDS));assertEquals(1,refreshes.get());assertEquals("fresh",memory.access());}finally{executor.shutdownNow();}}}
    @Test public void wrongConfirmationPasswordDoesNotRefreshOrLogout()throws Exception{try(MockWebServer server=new MockWebServer()){Memory memory=new Memory();server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"message\":\"Mật khẩu hiện tại không đúng\"}"));assertEquals(401,secured(server,memory).profile().execute().code());assertEquals(1,server.getRequestCount());assertEquals("opaque",memory.refresh());}}
    @Test public void revokedRefreshClearsOnlyItsSession()throws Exception{try(MockWebServer server=new MockWebServer()){Memory memory=new Memory();server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"message\":\"Phiên hết hạn\"}"));server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"message\":\"Phiên đã thu hồi\"}"));assertEquals(401,secured(server,memory).profile().execute().code());assertNull(memory.refresh());assertEquals(2,server.getRequestCount());}}
    @Test public void cannotReplayAnOldAccountRequestUnderANewAccount()throws Exception{try(MockWebServer server=new MockWebServer()){Memory memory=new Memory();server.setDispatcher(new Dispatcher(){@Override public MockResponse dispatch(RecordedRequest request){if(request.getPath().contains("/refresh")){synchronized(memory){memory.refresh="other-user";memory.access="other-access";}return new MockResponse().setBody("{\"accessToken\":\"old-user-fresh\"}");}return new MockResponse().setResponseCode(401).setBody("{\"message\":\"Token hết hạn\"}");}});assertEquals(401,secured(server,memory).profile().execute().code());assertEquals("other-user",memory.refresh());assertEquals("other-access",memory.access());assertEquals(2,server.getRequestCount());}}
    @Test public void neverLoopsWhenRefreshedTokenIsAlsoRejected()throws Exception{try(MockWebServer server=new MockWebServer()){Memory memory=new Memory();server.enqueue(new MockResponse().setResponseCode(401).setBody("{}"));server.enqueue(new MockResponse().setBody("{\"accessToken\":\"fresh\"}"));server.enqueue(new MockResponse().setResponseCode(401).setBody("{}"));assertEquals(401,secured(server,memory).profile().execute().code());assertNull(memory.refresh());assertEquals(3,server.getRequestCount());}}
}
