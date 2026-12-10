package vn.foodmanagement.app.core.state;

import vn.foodmanagement.app.core.model.Models;
import vn.foodmanagement.app.core.network.ApiClient;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Each request slot cancels superseded calls and ignores late/out-of-order responses. */
public class RequestModel extends ViewModel {
    public static class State<T> {
        public final boolean loading;
        public final T data;
        public final String error;
        public final long version;
        public final int httpCode;
        State(boolean loading,T data,String error,long version) { this(loading,data,error,version,0); }
        State(boolean loading,T data,String error,long version,int code) { this.loading=loading; this.data=data; this.error=error; this.version=version;this.httpCode=code; }
    }
    public static class Slot<T> {
        private final MutableLiveData<State<T>> live=new MutableLiveData<>();
        private Call<T> call;
        private long version;
        public LiveData<State<T>> data() { return live; }
        public State<T> value() { return live.getValue(); }
    }
    private final Map<String,Slot<?>> slots=new HashMap<>();
    private boolean closed;
    @SuppressWarnings("unchecked") public <T> Slot<T> slot(String key) { return (Slot<T>) slots.computeIfAbsent(key,ignored->new Slot<>()); }
    public <T> void run(String key,Call<T> call) {
        if(closed){call.cancel();return;}
        Slot<T> slot=slot(key); if(slot.call!=null) slot.call.cancel(); slot.call=call;
        long version=++slot.version; T previous=slot.value()==null?null:slot.value().data;
        slot.live.setValue(new State<>(true,previous,null,version));
        call.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> request,Response<T> response) {
                if(version!=slot.version) return;
                if(response.isSuccessful() && response.body() instanceof Models.Page&&!((Models.Page<?>)response.body()).hasList())slot.live.setValue(new State<>(false,previous,"Phản hồi thiếu danh sách theo hợp đồng API; không thay bằng dữ liệu mẫu.",version,response.code()));
                else if(response.isSuccessful() && response.body()!=null) slot.live.setValue(new State<>(false,response.body(),null,version,response.code()));
                else slot.live.setValue(new State<>(false,previous,ApiClient.message(response),version,response.code()));
            }
            @Override public void onFailure(Call<T> request,Throwable error) {
                if(version!=slot.version || request.isCanceled()) return;
                slot.live.setValue(new State<>(false,previous,ApiClient.failure(error),version));
            }
        });
    }
    @Override protected void onCleared() { closed=true;for(Slot<?> slot:slots.values()) if(slot.call!=null) slot.call.cancel(); }
}
