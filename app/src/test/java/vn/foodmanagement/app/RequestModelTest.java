package vn.foodmanagement.app;


import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import org.junit.Rule;
import org.junit.Test;
import okhttp3.Request;
import okio.Timeout;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import static org.junit.Assert.*;

public class RequestModelTest {
    @Rule public InstantTaskExecutorRule tasks=new InstantTaskExecutorRule();
    static class Pending<T> implements Call<T>{Callback<T> callback;boolean cancelled;public Response<T> execute(){throw new UnsupportedOperationException();}public void enqueue(Callback<T> value){callback=value;}public boolean isExecuted(){return callback!=null;}public void cancel(){cancelled=true;}public boolean isCanceled(){return cancelled;}public Call<T> clone(){return new Pending<>();}public Request request(){return new Request.Builder().url("http://localhost/").build();}public Timeout timeout(){return new Timeout();}void complete(T value){callback.onResponse(this,Response.success(value));}}
    @Test public void newerSearchCancelsAndIgnoresOlderResults(){RequestModel model=new RequestModel();Pending<String> first=new Pending<>(),second=new Pending<>();model.run("search",first);model.run("search",second);assertTrue(first.cancelled);second.complete("new");first.complete("stale");assertEquals("new",model.<String>slot("search").value().data);}
    @Test public void failureRetainsLastRealDataAndExposesError(){RequestModel model=new RequestModel();Pending<String> first=new Pending<>(),second=new Pending<>();model.run("list",first);first.complete("real");model.run("list",second);second.callback.onFailure(second,new java.io.IOException("offline"));assertEquals("real",model.<String>slot("list").value().data);assertNotNull(model.<String>slot("list").value().error);assertFalse(model.<String>slot("list").value().loading);}
    @Test public void malformedPageDoesNotPretendToBeEmpty(){RequestModel model=new RequestModel();Pending<Page<Recipe>> call=new Pending<>();model.run("list",call);call.complete(new Page<>());assertNotNull(model.<Page<Recipe>>slot("list").value().error);assertNull(model.<Page<Recipe>>slot("list").value().data);}
}
