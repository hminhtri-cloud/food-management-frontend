package vn.foodmanagement.app.core.state;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.google.gson.JsonObject;

public final class FormModel extends RequestModel {
    public final Map<String,String> fields=new HashMap<>();
    public final Map<String,Long> ids=new HashMap<>();
    public final Map<String,Object> selections=new HashMap<>();
    public String key=UUID.randomUUID().toString(),mode="login";
    public boolean admin,initialized,loginPortal,readingImage;
    public long cooldownUntil,handled=-1,handledLogin=-1;
    public JsonObject frozenCommand;
    public boolean ready=true;
    public long recordId,uploadHandled=-1,seedHandled=-1;
    public int bulkPage=0,bulkPages=1;
    public long bulkHandled=-1;
}
