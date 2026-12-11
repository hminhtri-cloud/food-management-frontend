package vn.foodmanagement.app;

import com.google.gson.annotations.SerializedName;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** API data contract; field names remain compatible with the backend. */
public class User {
    public long id;
    public String email, phone, role, status;
    @SerializedName(value="fullName", alternate={"full_name"}) public String fullName;
    @SerializedName(value="avatarUrl", alternate={"avatar_url"}) public String avatarUrl;
    @SerializedName("email_verified_at") public String emailVerifiedAt;
    @SerializedName("phone_verified_at") public String phoneVerifiedAt;
}
