package vn.foodmanagement.app.core.network;

import vn.foodmanagement.app.core.model.Models;
import vn.foodmanagement.app.core.session.Credentials;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.Locale;
import okhttp3.Authenticator;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.Route;

public final class RefreshAuthenticator implements Authenticator {
    public static class AuthTag { public final String refresh; public AuthTag(String value) { refresh=value; } }
    private final Credentials credentials;
    private final Api refreshApi;
    public RefreshAuthenticator(Credentials credentials,Api refreshApi) { this.credentials=credentials; this.refreshApi=refreshApi; }
    public static boolean publicPath(String path) {
        return path.endsWith("/auth/login") || path.endsWith("/auth/register") || path.endsWith("/auth/refresh")
                || path.endsWith("/auth/forgot-password") || path.endsWith("/auth/reset-password");
    }
    @Override public synchronized Request authenticate(Route route,Response response) throws IOException {
        if(publicPath(response.request().url().encodedPath())) return null;
        AuthTag tag=response.request().tag(AuthTag.class);
        if(tag==null || tag.refresh==null || !tag.refresh.equals(credentials.refresh())) return null;
        // A 401 for an incorrect confirmation password is not an expired JWT.
        try {
            Models.ApiError error=new Gson().fromJson(response.peekBody(16384).string(),Models.ApiError.class);
            String message=error==null || error.message==null?"":error.message.toLowerCase(Locale.ROOT);
            if(message.contains("mật khẩu") || message.contains("password")) return null;
        } catch(RuntimeException ignored) { /* malformed error is handled by the repository */ }
        int attempts=0; for(Response prior=response;prior!=null;prior=prior.priorResponse()) attempts++;
        if(attempts>1) { credentials.expireIf(tag.refresh); return null; }
        String current=credentials.access();
        if(current!=null && !("Bearer "+current).equals(response.request().header("Authorization"))) return response.request().newBuilder().header("Authorization","Bearer "+current).build();
        JsonObject body=new JsonObject(); body.addProperty("refreshToken",tag.refresh);
        try {
            retrofit2.Response<Models.Auth> refreshed=refreshApi.refresh(body).execute();
            if(refreshed.isSuccessful() && refreshed.body()!=null && refreshed.body().accessToken!=null) {
                if(credentials.replaceAccess(tag.refresh,refreshed.body().accessToken)) return response.request().newBuilder().header("Authorization","Bearer "+refreshed.body().accessToken).build();
            } else if(refreshed.code()==401 || refreshed.code()==403) credentials.expireIf(tag.refresh);
        } catch(IOException ignored) { /* Offline is not logout. Preserve tokens for a later retry. */ }
        return null;
    }
}
