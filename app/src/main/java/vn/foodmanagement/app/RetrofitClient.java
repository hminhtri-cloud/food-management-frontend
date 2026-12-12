package vn.foodmanagement.app;

import vn.foodmanagement.app.SessionStore;

import android.content.Context;
import com.google.gson.Gson;
import java.net.URI;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.foodmanagement.app.BuildConfig;

public final class RetrofitClient {
    public final SessionStore session;
    private final ApiService userPublic,adminPublic;
    private ApiService active;
    private String activeOwner;
    private boolean activeAdmin;
    private final Gson gson=json();
    public static Gson json(){return new com.google.gson.GsonBuilder().serializeNulls().create();}
    public RetrofitClient(Context context) {
        session=new SessionStore(context.getApplicationContext());
        userPublic=create(BuildConfig.USER_URL,plain()); adminPublic=create(BuildConfig.ADMIN_URL,plain());
    }
    private OkHttpClient.Builder builder() {
        OkHttpClient.Builder builder=new OkHttpClient.Builder().connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS)
                .writeTimeout(30,TimeUnit.SECONDS).callTimeout(45,TimeUnit.SECONDS).retryOnConnectionFailure(false)
                // Do not reuse an idle socket past Node's short keep-alive window.
                .connectionPool(new okhttp3.ConnectionPool(5,2,TimeUnit.SECONDS));
        if(BuildConfig.DEBUG) {
            HttpLoggingInterceptor log=new HttpLoggingInterceptor(); log.setLevel(HttpLoggingInterceptor.Level.BASIC);
            log.redactHeader("Authorization"); log.redactHeader("Cookie"); builder.addInterceptor(log);
        }
        return builder;
    }
    private OkHttpClient plain() { return builder().build(); }
    private OkHttpClient authorized(ApiService refresh,String owner) {
        return builder().addInterceptor(chain->{
            okhttp3.Request request=chain.request();
            if(!RefreshAuthenticator.publicPath(request.url().encodedPath())) {
                String access=session.accessFor(owner);
                if(access==null)throw new java.io.IOException("Phiên tạo yêu cầu đã thay đổi");
                request=request.newBuilder().header("Authorization","Bearer "+access).tag(RefreshAuthenticator.AuthTag.class,new RefreshAuthenticator.AuthTag(owner)).build();
            }
            return chain.proceed(request);
        }).authenticator(new RefreshAuthenticator(session,refresh)).build();
    }
    private ApiService create(String url,OkHttpClient client) { return new Retrofit.Builder().baseUrl(url).client(client).addConverterFactory(GsonConverterFactory.create(gson)).build().create(ApiService.class); }
    public synchronized ApiService api() {String owner=session.refresh();boolean portal=session.admin();if(active==null||!java.util.Objects.equals(owner,activeOwner)||portal!=activeAdmin){activeOwner=owner;activeAdmin=portal;active=create(portal?BuildConfig.ADMIN_URL:BuildConfig.USER_URL,authorized(portal?adminPublic:userPublic,owner));}return active;}
    public ApiService publicApi(boolean adminPortal) { return adminPortal?adminPublic:userPublic; }
    public String imageUrl(String value) {
        if(value==null || value.isEmpty()) return null;
        try { URI uri=URI.create(session.admin()?BuildConfig.ADMIN_URL:BuildConfig.USER_URL).resolve(value); return "https".equals(uri.getScheme()) || "http".equals(uri.getScheme())?uri.toString():null; }
        catch(IllegalArgumentException error) { return null; }
    }
    public static String message(retrofit2.Response<?> response) {
        try { ApiError error=new Gson().fromJson(response.errorBody()==null?"{}":response.errorBody().string(),ApiError.class);
             if(error!=null && error.message!=null) {
                 if(response.code()==404 && error.message.contains("API không tồn tại"))
                     return "Backend trên server chưa hỗ trợ API này. Cần triển khai phiên bản backend tương thích; dữ liệu chưa được lưu.";
                 return error.message + (response.code()==429 && response.headers().get("Retry-After")!=null?" · Thử lại sau "+response.headers().get("Retry-After")+" giây":"");
             }
        } catch(Exception ignored) { }
        return "Không thể xử lý yêu cầu (HTTP "+response.code()+")";
    }
    public static String failure(Throwable error) {
        if(error instanceof com.google.gson.JsonParseException||error instanceof IllegalStateException)return "Phản hồi dữ liệu không hợp lệ. Kiểm tra phiên bản backend và hợp đồng API.";
        if(error instanceof java.net.SocketTimeoutException||error instanceof java.io.InterruptedIOException)return "Yêu cầu quá thời gian. Kiểm tra dữ liệu trước khi gửi lại thao tác thêm mới.";
        return "Kết nối gián đoạn. Kiểm tra dữ liệu trước khi gửi lại thao tác thêm mới.";
    }
}
