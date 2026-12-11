package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class Session { public long id; public String deviceName, userAgent, createdAt, lastUsedAt, expiresAt; public boolean current; }
